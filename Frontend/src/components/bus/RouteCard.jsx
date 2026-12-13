import { ArrowUpRight, Clock, MapPin } from 'lucide-react'
export default function RouteCard({ route, onClick }) {
  return <button type="button" onClick={onClick} className="card route-card" aria-label={`View route ${route.routeNo}, ${route.from} to ${route.to}`}>
    <div className="flex items-center justify-between"><div className="flex items-center gap-3"><span className="route-number">{route.routeNo}</span><div><p className="text-xs font-semibold">Jaipur city bus</p><p className="text-[11px] text-ink-muted mt-1">{route.category}</p></div></div><ArrowUpRight size={20} className="text-ink-muted" /></div>
    <div className="route-path"><p>{route.from}</p><p>{route.to}</p></div>
    <div className="route-meta"><span className="font-semibold text-primary">₹{route.fareMin}–₹{route.fareMax}</span><span><MapPin size={12} /> {route.stopsCount} stops</span><span><Clock size={12} /> {route.headwayMinutes} min</span><span className="ml-auto">{route.distanceKm} km</span></div>
  </button>
}
