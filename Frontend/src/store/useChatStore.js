import { create } from 'zustand'
import { INITIAL_MESSAGES } from '../data/mockChat'
import { deleteChat, getChat, listChats, sendChatMessage } from '../services/chatApi'
import { toChatContext, toGeneratedTrip } from '../utils/chatItinerary'
import { useAuthStore } from './useAuthStore'
import { useItineraryStore } from './useItineraryStore'

const HISTORY_LENGTH = 8

let nextId = 1
const createMessage = (message) => ({ ts: new Date().toISOString(), ...message, id: `msg_${nextId++}` })

const toHistory = (messages) =>
  messages
    .filter((m) => m.type !== 'typing' && m.type !== 'error' && m.id !== INITIAL_MESSAGES[0].id)
    .slice(-HISTORY_LENGTH)
    .map((m) => ({ role: m.role === 'user' ? 'user' : 'assistant', content: m.text.slice(0, 4000) }))

const getToken = () => useAuthStore.getState().getToken()

// A new object each time, so replies that arrive after switching chats can be spotted and dropped
const emptyChat = () => ({ messages: INITIAL_MESSAGES, streaming: false, sessionId: null, conversation: {} })

export const useChatStore = create((set, get) => ({
  ...emptyChat(),
  chats: [],        // saved chats, newest first
  restored: false,  // whether the last chat was already reopened after signing in

  /** Sends a message and adds the reply. Pass preferences to plan from the trip form. */
  sendMessage: async (text, preferences) => {
    if (get().streaming) return
    const { conversation } = get()
    const history = toHistory(get().messages)
    const context = toChatContext(preferences ?? useItineraryStore.getState().preferences)

    set((s) => ({
      streaming: true,
      messages: [
        ...s.messages.filter((m) => m.type !== 'error'),
        createMessage({ role: 'user', type: 'text', text }),
        createMessage({ role: 'ai', type: 'typing', text: '' }),
      ],
    }))

    let reply
    let sessionId = get().sessionId
    try {
      const token = await getToken()
      const send = () => sendChatMessage({ ...context, message: text, history, sessionId }, token)
      const data = await send().catch((error) => {
        // The saved chat was deleted somewhere else, so carry on in a new one
        if (error.status !== 404 || !sessionId) throw error
        sessionId = null
        return send()
      })
      if (get().conversation !== conversation) return

      sessionId = data.sessionId
      reply = { role: 'ai', type: 'text', text: data.reply, suggestions: data.suggestions ?? [] }

      const plan = data.relatedData?.plannerResponse
      if (plan) {
        const trip = toGeneratedTrip(plan, data.relatedData.context)
        useItineraryStore.getState().setGeneratedTrip(trip)
        reply = { ...reply, type: 'itinerary_card', trip }
      }
    } catch (error) {
      if (get().conversation !== conversation) return
      reply = { role: 'ai', type: 'error', text: error.message, failedText: text, preferences }
    }

    const isNewChat = sessionId && sessionId !== get().sessionId
    set((s) => ({
      streaming: false,
      sessionId,
      messages: [...s.messages.filter((m) => m.type !== 'typing'), createMessage(reply)],
    }))
    if (isNewChat) get().loadChats()
  },

  /** Removes the failed question and its error, then asks again. */
  retry: (errorMessage) => {
    set((s) => {
      const index = s.messages.findIndex((m) => m.id === errorMessage.id)
      return { messages: s.messages.filter((_, i) => i !== index && i !== index - 1) }
    })
    return get().sendMessage(errorMessage.failedText, errorMessage.preferences)
  },

  loadChats: async () => {
    const userId = useAuthStore.getState().user?.id
    try {
      const token = await getToken()
      if (!token) return
      const chats = await listChats(token)
      if (useAuthStore.getState().user?.id === userId) set({ chats })
    } catch {
      // The chat still works without the list of earlier chats
    }
  },

  /** Loads saved chats and, the first time after signing in, reopens the latest one. */
  restore: async () => {
    const { conversation, restored } = get()
    set({ restored: true })
    await get().loadChats()
    const latest = get().chats[0]
    const untouched = get().conversation === conversation && get().messages === INITIAL_MESSAGES
    if (!restored && latest && untouched) await get().openChat(latest.id).catch(() => {})
  },

  openChat: async (id) => {
    const { conversation, messages } = get()
    const chat = await getChat(id, await getToken())
    // Don't replace anything the user did while this was loading
    if (get().conversation !== conversation || get().messages !== messages) return
    set({
      ...emptyChat(),
      sessionId: chat.id,
      messages: [
        ...INITIAL_MESSAGES,
        ...chat.messages.map((m) =>
          createMessage({ role: m.role === 'user' ? 'user' : 'ai', type: 'text', text: m.content, ts: m.createdAt })),
      ],
    })
  },

  removeChat: async (id) => {
    await deleteChat(id, await getToken())
    set((s) => ({ chats: s.chats.filter((c) => c.id !== id), ...(s.sessionId === id && emptyChat()) }))
  },

  newChat: () => set(emptyChat()),
}))

// One person's chat and plan must never be visible to the next person who signs in
useAuthStore.subscribe((state, previous) => {
  if (state.user?.id === previous.user?.id) return
  useChatStore.setState({ ...emptyChat(), chats: [], restored: false })
  useItineraryStore.getState().clear()
})
