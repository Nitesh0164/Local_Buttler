import { MapPin, Clock, Star, Plus, ArrowUpRight, Search } from 'lucide-react'
import { fmt } from '../../utils/formatCurrency'
import PlaceImage from './PlaceImage'
export function PlaceCard({ place, onView, onAdd }) {
  return <article className="card overflow-hidden group h-full flex flex-col hover:shadow-lift transition-shadow">
    <button type="button" onClick={onView} className="relative h-56 overflow-hidden bg-sand-dark w-full text-left" aria-label={`Explore ${place.name}`}>
      <PlaceImage place={place} className="h-full w-full object-cover group-hover:scale-105 transition-transform duration-500" />
      <span className="absolute left-3 top-3 bg-white/95 px-3 py-1.5 rounded text-[10px] font-semibold">{place.category}</span>
      <span className="absolute bottom-3 right-3 flex items-center gap-1 bg-white/95 px-2 py-1 rounded text-xs"><Star size={11} className="text-accent fill-accent" />{place.rating ?? '—'}</span>
    </button>
    <div className="p-5 flex flex-col flex-1"><p className="flex items-center gap-1.5 text-[10px] text-ink-muted mb-2"><MapPin size={11} />{place.area}</p><h3 className="font-display text-2xl font-semibold">{place.name}</h3><p className="text-xs text-ink-muted leading-6 line-clamp-2 mt-2 mb-4">{place.shortDesc}</p>
      <div className="flex items-center gap-3 text-[11px] mb-5 mt-auto"><span className="flex items-center gap-1 text-ink-muted"><Clock size={12} />{place.duration || 'Take your time'}</span><span className="text-primary font-semibold ml-auto">{place.entryFee === 0 ? 'Free entry' : fmt(place.entryFee)}</span></div>
      <div className="flex gap-2 border-t border-border pt-4"><button onClick={onView} className="text-link flex-1 justify-between">Take a closer look <ArrowUpRight size={17} /></button><button onClick={onAdd} className="nav-icon !flex border border-border ml-3" aria-label={`Add ${place.name} to trip`}><Plus size={17} /></button></div>
    </div>
  </article>
}
export function FilterBar({ filters, active, onChange }) {
  return <div className="flex gap-2 flex-wrap">{filters.map(f => <button key={f} onClick={() => onChange(f)} aria-pressed={active === f} className={`chip ${active === f ? 'chip-active' : ''}`}>{f}</button>)}</div>
}
export function SearchBar({ value, onChange, placeholder = 'Search…' }) {
  return <div className="relative"><Search size={17} className="absolute left-4 top-4 text-ink-muted" /><input value={value} onChange={e => onChange(e.target.value)} placeholder={placeholder} aria-label={placeholder} className="input !pl-11" /></div>
}
