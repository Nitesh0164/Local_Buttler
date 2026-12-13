import { useEffect, useRef, useState } from 'react'
import { History, Plus, Trash2 } from 'lucide-react'
import { useAuthStore } from '../../store/useAuthStore'
import { useChatStore } from '../../store/useChatStore'
import { useUIStore } from '../../store/useUIStore'

const formatDate = (iso) => new Date(iso).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })

/** "New chat" button and a menu of the user's saved chats. */
export default function ChatHistory() {
  const { chats, sessionId, streaming, newChat, openChat, removeChat } = useChatStore()
  const isSaved = useAuthStore((s) => Boolean(s.refreshToken))
  const { showToast } = useUIStore()
  const [open, setOpen] = useState(false)
  const ref = useRef()

  useEffect(() => {
    if (!open) return
    const onPointer = (e) => !ref.current?.contains(e.target) && setOpen(false)
    const onKey = (e) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('mousedown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const run = async (action) => {
    try {
      await action()
    } catch (error) {
      showToast({ message: error.message, type: 'error' })
    }
  }

  const iconButton = 'p-2 rounded-lg hover:bg-sand text-ink-muted hover:text-primary transition-colors disabled:opacity-40'

  return (
    <div ref={ref} className="relative flex items-center gap-1.5">
      <button onClick={newChat} disabled={streaming} className={iconButton} title="New chat" aria-label="New chat">
        <Plus size={16} />
      </button>
      {isSaved && (
        <button onClick={() => setOpen(!open)} aria-expanded={open} className={iconButton} title="Saved chats" aria-label="Saved chats">
          <History size={16} />
        </button>
      )}
      {open && (
        <div className="absolute right-0 top-full mt-2 w-72 max-h-80 overflow-y-auto bg-white border border-border rounded-2xl shadow-lift z-30 p-2">
          <p className="section-label px-2 py-2">Saved chats</p>
          {chats.length === 0 && <p className="px-2 pb-2 text-xs text-ink-muted">Your chats will appear here.</p>}
          {chats.map((chat) => (
            <div key={chat.id} className={`flex items-center rounded-xl ${chat.id === sessionId ? 'bg-primary-lighter' : 'hover:bg-sand'}`}>
              <button
                disabled={streaming}
                onClick={() => { setOpen(false); run(() => openChat(chat.id)) }}
                className="flex-1 min-w-0 text-left px-2 py-2"
              >
                <p className="text-xs font-semibold text-ink truncate">{chat.title}</p>
                <p className="text-[11px] text-ink-faint">{formatDate(chat.createdAt)}</p>
              </button>
              <button
                disabled={streaming}
                onClick={() => run(() => removeChat(chat.id))}
                className="p-2 text-ink-faint hover:text-red-600"
                aria-label={`Delete chat: ${chat.title}`}
                title="Delete chat"
              >
                <Trash2 size={14} />
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
