import { Link, useLocation } from 'react-router-dom'
import { Compass, Sparkles, MapPin, Bookmark, BusFront } from 'lucide-react'
const items = [['/', Compass, 'Discover'], ['/explore', MapPin, 'Places'], ['/plan/setup', Sparkles, 'Plan'], ['/buses', BusFront, 'Buses'], ['/saved', Bookmark, 'Saved']]
export default function BottomNav() {
  const { pathname } = useLocation()
  if (pathname === '/login' || pathname === '/signup') return null
  return <nav aria-label="Quick navigation" className="fixed bottom-0 left-0 right-0 z-40 bg-sand/95 backdrop-blur-md border-t border-border md:hidden" style={{ paddingBottom: 'env(safe-area-inset-bottom)' }}><div className="flex">{items.map(([to, Icon, label]) => {
    const active = pathname === to || (to === '/plan/setup' && pathname.startsWith('/plan/'))
    return <Link key={to} to={to} aria-current={active ? 'page' : undefined} className={`flex-1 flex flex-col items-center gap-1.5 py-3 ${active ? 'text-primary' : 'text-ink-faint'}`}><Icon size={19} strokeWidth={active ? 2 : 1.5} /><span className="text-[9px] font-semibold">{label}</span></Link>
  })}</div></nav>
}
