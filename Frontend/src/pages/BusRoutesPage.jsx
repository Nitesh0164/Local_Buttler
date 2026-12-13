import { useState, useMemo } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, ArrowLeft, Search, BusFront } from 'lucide-react'
import Navbar from '../components/layout/Navbar'
import BottomNav from '../components/layout/BottomNav'
import PageHeading from '../components/layout/PageHeading'
import RouteCard from '../components/bus/RouteCard'
import { useBusStore } from '../store/useBusStore'
const FILTERS = ['All', 'Urban', 'Sub-Urban', 'AC', 'Circular']
export default function BusRoutesPage() {
  const [selectedRoute, setSelectedRoute] = useState(null)
  const [activeFilter, setActiveFilter] = useState('All')
  const [query, setQuery] = useState('')
  const routes = useBusStore(state => state.routes) || []
  const networkInfo = useBusStore(state => state.networkInfo) || {}
  const filtered = useMemo(() => routes.filter(route => (activeFilter === 'All' || route.category === activeFilter) && [route.routeNo, route.from, route.to, ...(route.pathPreview || [])].join(' ').toLowerCase().includes(query.trim().toLowerCase())), [routes, activeFilter, query])
  return <div className="min-h-screen bg-sand flex flex-col"><Navbar /><main className="page-width py-8 pb-24">
    <PageHeading eyebrow="GETTING AROUND / JAIPUR" title="The city, connected." description="Find your bus, follow the stops, and see Jaipur from a local's point of view."><Link to="/route-planner" className="btn-primary">Plan a journey <ArrowUpRight size={16} /></Link></PageHeading>
    <div className="transit-summary"><BusFront size={35} strokeWidth={1.2} className="self-center" /><div><strong>{routes.length}</strong><span>City routes</span></div><div><strong>{networkInfo.totalBuses ?? '—'}</strong><span>Buses in network</span></div><div><strong className="!text-lg">{networkInfo.hours ?? 'Not available'}</strong><span>Network hours</span></div></div>
    {selectedRoute ? <section className="card p-6 md:p-9 max-w-3xl mx-auto">
      <button onClick={() => setSelectedRoute(null)} className="text-link mb-7"><ArrowLeft size={15} /> All bus routes</button>
      <div className="flex items-center gap-4"><span className="route-number">{selectedRoute.routeNo}</span><div><h2 className="text-xl font-semibold">Route {selectedRoute.routeNo}</h2><p className="text-sm text-ink-muted">{selectedRoute.category} service</p></div></div>
      <p className="mt-5 text-sm">{selectedRoute.from} → {selectedRoute.to}</p>
      <div className="route-timeline">{(selectedRoute.pathPreview || []).map((stop, i) => <div key={i}>{stop}</div>)}</div>
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 border-t border-border pt-5">{[['Stops', selectedRoute.stopsCount], ['Distance', `${selectedRoute.distanceKm} km`], ['Fare', `₹${selectedRoute.fareMin}–₹${selectedRoute.fareMax}`], ['Frequency', `${selectedRoute.headwayMinutes} min`]].map(([label, value]) => <div key={label}><p className="section-label !text-[9px] mb-2">{label}</p><p className="font-semibold">{value}</p></div>)}</div>
    </section> : <>
      <div className="explore-toolbar mb-6"><div className="relative mb-4"><Search size={17} className="absolute left-4 top-4 text-ink-muted" /><input className="input !pl-11" aria-label="Search bus routes" placeholder="Search route number, destination, or stop…" value={query} onChange={e => setQuery(e.target.value)} /></div><div className="flex flex-wrap gap-2">{FILTERS.map(filter => <button key={filter} aria-pressed={activeFilter === filter} onClick={() => setActiveFilter(filter)} className={`chip ${activeFilter === filter ? 'chip-active' : ''}`}>{filter}</button>)}</div></div>
      <p className="section-label !text-[10px] mb-5">{filtered.length} ROUTES TO EXPLORE</p>
      <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-5">{filtered.map(route => <RouteCard key={route.id} route={route} onClick={() => setSelectedRoute(route)} />)}</div>
      {filtered.length === 0 && <div className="card text-center p-12"><h2 className="text-xl mb-3">No routes found</h2><p className="text-sm text-ink-muted mb-5">Try a different stop or route number.</p><button className="btn-secondary" onClick={() => { setQuery(''); setActiveFilter('All') }}>Clear filters</button></div>}
    </>}
  </main><BottomNav /></div>
}
