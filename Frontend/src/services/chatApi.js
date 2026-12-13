import { api } from './api'

export const sendChatMessage = (body, token) =>
  api('/api/chat/message', { method: 'POST', body, token, timeout: 45000 })

export const listChats = (token) => api('/api/chat/sessions', { token })

export const getChat = (id, token) => api(`/api/chat/sessions/${id}`, { token })

export const deleteChat = (id, token) => api(`/api/chat/sessions/${id}`, { method: 'DELETE', token })
