import { useEffect, useRef } from 'react'
import { Menu, Sparkles, Info, Bookmark, Share2 } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import Sidebar from '../components/layout/Sidebar'
import BottomNav from '../components/layout/BottomNav'
import ChatHistory from '../components/chat/ChatHistory'
import ChatInput from '../components/chat/ChatInput'
import { ChatBubble, SmartActionChips } from '../components/chat/ChatBubble'
import { useChatStore } from '../store/useChatStore'
import { useUIStore } from '../store/useUIStore'
import { useItineraryStore } from '../store/useItineraryStore'
import { useSavedTripsStore } from '../store/useSavedTripsStore'
import { SMART_CHIPS, QUICK_PROMPTS } from '../data/mockChat'
import { fmt } from '../utils/formatCurrency'

const chipsFor = (message) =>
  message.type === 'itinerary_card'
    ? SMART_CHIPS
    : (message.suggestions ?? []).map((s) => ({ id: s, label: s, prompt: s }))

export default function ChatPlannerPage() {
  const navigate = useNavigate()
  const bottomRef = useRef()
  const { messages, streaming, sendMessage, retry, restore } = useChatStore()
  const { itinerary, preferences } = useItineraryStore()
  const { saveTrip } = useSavedTripsStore()
  const { showToast, setSidebar } = useUIStore()

  const days = itinerary?.days.length ?? 0
  const interests = preferences?.interests ?? []

  useEffect(() => {
    restore()
  }, [restore])

  // Scroll to bottom on new message
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages])

  const handleSaveTrip = () => {
    if (!itinerary) {
      showToast({ message: 'Plan a trip first, then you can save it.', type: 'error' })
      return
    }
    saveTrip({
      title: itinerary.title,
      city: 'jaipur',
      days,
      budget: preferences?.budget ?? itinerary.totalCost,
      travelStyle: preferences?.travelStyle ?? 'comfort',
      interests,
      emoji: '🏰',
      bg: 'from-amber-100 to-orange-200',
      summary: itinerary.summary,
      stops: itinerary.days.reduce((a, d) => a + d.periods.reduce((b, p) => b + p.items.length, 0), 0),
    })
    showToast({ message: '🔖 Trip saved!', type: 'success' })
  }

  const handleShare = async () => {
    const lastReply = [...messages].reverse().find((m) => m.role === 'ai' && m.type !== 'typing' && m.type !== 'error')
    try {
      await navigator.clipboard.writeText(lastReply.text.replace(/\*\*|^#+ /gm, ''))
      showToast({ message: '📋 Last reply copied to clipboard!', type: 'success' })
    } catch {
      showToast({ message: "Couldn't copy to the clipboard.", type: 'error' })
    }
  }

  return (
    <div className="chat-workspace flex overflow-hidden bg-sand">
      {/* Sidebar — hidden on mobile, shown via toggle */}
      <div className="shrink-0">
        <Sidebar />
      </div>

      {/* ── MAIN CHAT AREA ── */}
      <div className="flex flex-col flex-1 min-w-0 overflow-hidden">
        {/* Chat header */}
        <div className="bg-white border-b border-border px-4 h-14 flex items-center gap-3 shrink-0">
          <button aria-label="Open planner navigation" className="lg:hidden p-2 -ml-2 hover:bg-sand rounded-lg" onClick={() => setSidebar(true)}>
            <Menu size={18} />
          </button>
          <div className="w-8 h-8 rounded-full bg-gradient-to-br from-primary to-secondary flex items-center justify-center shrink-0">
            <Sparkles size={14} className="text-white" />
          </div>
          <div className="flex-1 min-w-0">
            <p className="text-sm font-bold text-ink">Your Jaipur planning studio</p>
            <p className="text-[11px] text-accent font-medium flex items-center gap-1">
              <span className="w-1.5 h-1.5 rounded-full bg-accent inline-block" /> Ideas, routes & itineraries
            </p>
          </div>
          <div className="flex items-center gap-1.5">
            {itinerary && (
              <button onClick={() => navigate('/itinerary')}
                className="btn-ghost text-xs gap-1.5 hidden sm:flex">
                <Info size={13} /> View Itinerary
              </button>
            )}
            <ChatHistory />
            <button onClick={handleSaveTrip}
              className="p-2 rounded-lg hover:bg-sand text-ink-muted hover:text-primary transition-colors" title="Save trip">
              <Bookmark size={16} />
            </button>
            <button onClick={handleShare}
              className="p-2 rounded-lg hover:bg-sand text-ink-muted hover:text-primary transition-colors" title="Copy last reply">
              <Share2 size={16} />
            </button>
          </div>
        </div>

        {/* Messages */}
        <div aria-live="polite" className="chat-messages flex-1 overflow-y-auto px-4 py-8 space-y-6">
          {messages.map((msg, i) => {
            const chips = i === messages.length - 1 ? chipsFor(msg) : []
            return (
              <div key={msg.id}>
                <ChatBubble message={msg} onRetry={retry} />
                {chips.length > 0 && <SmartActionChips chips={chips} onSelect={sendMessage} />}
              </div>
            )
          })}
          <div ref={bottomRef} />
        </div>

        {/* Input area */}
        <div className="chat-composer bg-white border-t border-border px-4 pt-4 pb-5 shrink-0">
          {/* Quick prompt chips */}
          <div className="flex gap-2 overflow-x-auto pb-2.5 mb-2.5 scrollbar-none">
            {QUICK_PROMPTS.map(p => (
              <button key={p} onClick={() => sendMessage(p)} disabled={streaming}
                className="shrink-0 chip text-xs py-1.5 whitespace-nowrap disabled:opacity-50">{p}</button>
            ))}
          </div>
          <ChatInput onSend={sendMessage} disabled={streaming} />
        </div>
      </div>

      {/* ── RIGHT PANEL — trip summary (desktop only) ── */}
      {itinerary && (
        <div className="hidden xl:flex flex-col w-72 bg-white border-l border-border overflow-y-auto shrink-0">
          <div className="px-5 h-14 flex items-center border-b border-border">
            <p className="font-bold text-ink text-sm">Trip Details</p>
          </div>
          <div className="p-5 space-y-4">
            {/* City + days + budget */}
            <div className="space-y-2.5">
              {[
                { k:'📍 City',    v:'Jaipur, Rajasthan' },
                { k:'📅 Days',    v:`${days} ${days===1?'Day':'Days'}` },
                { k:'💰 Budget',  v:preferences?.budget ? fmt(preferences.budget) : 'Not set' },
                { k:'👥 Style',   v:preferences?.travelStyle ?? 'Any' },
                { k:'✅ Est. Total', v:fmt(itinerary.totalCost) },
              ].map(r => (
                <div key={r.k} className="flex justify-between items-center">
                  <p className="text-xs text-ink-muted">{r.k}</p>
                  <p className="text-xs font-semibold text-ink">{r.v}</p>
                </div>
              ))}
            </div>

            <div className="border-t border-border pt-4 space-y-2">
              <button onClick={() => navigate('/itinerary')}
                className="btn-primary w-full justify-center py-2.5 text-sm">
                View Full Itinerary
              </button>
              <button onClick={handleSaveTrip}
                className="btn-secondary w-full justify-center py-2.5 text-sm">
                Save Trip
              </button>
              <button onClick={() => navigate('/plan/setup')}
                className="btn-ghost w-full justify-center py-2 text-sm">
                Edit Preferences
              </button>
            </div>

            {/* Interests */}
            {interests.length > 0 && (
              <div>
                <p className="section-label mb-2">Your Interests</p>
                <div className="flex flex-wrap gap-1.5">
                  {interests.map(i => (
                    <span key={i} className="text-[11px] px-2 py-0.5 rounded-full bg-primary-lighter text-primary font-medium">{i}</span>
                  ))}
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      <BottomNav />
    </div>
  )
}
