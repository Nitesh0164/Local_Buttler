import { Link, useNavigate } from 'react-router-dom'
import { useState } from 'react'
import { ArrowUpRight, ArrowRight, MapPin, Compass, Sparkles, Route, Wallet, Clock } from 'lucide-react'
import Navbar, { Brand } from '../components/layout/Navbar'
import BottomNav from '../components/layout/BottomNav'
import { useChatStore } from '../store/useChatStore'
import { useItineraryStore } from '../store/useItineraryStore'
import { MOCK_ITINERARY } from '../data/mockItinerary'
const destinations = [
  { name: 'Amber Fort', category: 'HERITAGE & HISTORY', image: 'Amer-Fort-Jaipur.jpg', text: 'A little grandeur. A whole lot of history.' },
  { name: 'Panna Meena Ka Kund', category: 'BEYOND THE OBVIOUS', image: 'panna-meena-ka-kund.jpg', text: 'Find beauty in a different direction.' },
  { name: 'City Palace', category: 'THE OLD CITY', image: 'city-palace-jaipur-rajasthan-1.jpg', text: 'Step inside the stories of the Pink City.' },
]
export default function LandingPage() {
  const navigate = useNavigate()
  const [prompt, setPrompt] = useState('')
  const { addMessage } = useChatStore()
  const { setItinerary } = useItineraryStore()
  function submit(event) {
    event.preventDefault()
    if (!prompt.trim()) return navigate('/plan/setup')
    addMessage({ role: 'user', type: 'text', text: prompt.trim(), ts: new Date().toISOString() })
    navigate('/plan/chat')
  }
  return <div className="min-h-screen bg-sand"><Navbar /><main>
    <section className="home-hero page-width"><div className="hero-copy">
      <p className="eyebrow"><span className="tiny-dot" /> A CITY OF STORIES. A TRIP THAT'S YOURS.</p>
      <h1>Less ordinary.<br />More <em>Jaipur.</em></h1>
      <p className="hero-description">Wander through royal courtyards, find your favourite little café, and take the scenic way home. Your city companion takes care of the planning.</p>
      <div className="flex flex-wrap gap-3 mt-7"><Link className="btn-primary" to="/plan/setup">Make Jaipur yours <ArrowUpRight size={17} /></Link><Link className="btn-ghost" to="/explore">Explore the city <ArrowRight size={16} /></Link></div>
      <div className="hero-footnote"><Compass size={20} strokeWidth={1.3} /><span>Thoughtful itineraries.<br /><strong>Your pace. Your budget. Your Jaipur.</strong></span></div>
    </div><div className="hero-visual"><img src="/images/places/Hawamahal.jpg" alt="The pink sandstone facade of Hawa Mahal in Jaipur" fetchpriority="high" /><div className="hero-photo-shade" /><span className="photo-index">01 / THE PINK CITY</span><div className="hero-photo-caption"><span><MapPin size={14} /> JAIPUR, RAJASTHAN</span><h2>A little pink.<br />A lot to discover.</h2></div><span className="hero-stamp">TAKE THE<br /><Compass size={28} strokeWidth={1} />SCENIC ROUTE</span></div></section>
    <section className="page-width"><form onSubmit={submit} className="journey-search"><div className="search-symbol"><Sparkles size={24} strokeWidth={1.4} /></div><div className="flex-1 min-w-0"><label htmlFor="trip-idea" className="section-label">EVERY GOOD TRIP STARTS WITH AN IDEA</label><input id="trip-idea" value={prompt} onChange={e => setPrompt(e.target.value)} placeholder="Two days in Jaipur, great food, under ₹3,000…" /></div><button className="btn-primary" type="submit">Let's plan it <ArrowRight size={17} /></button></form></section>
    <section className="page-width home-section"><div className="section-heading"><div><p className="eyebrow">THE CITY, CURATED</p><h2>Start with a little <em>wonder.</em></h2></div><Link to="/explore" className="text-link">All places <ArrowUpRight size={17} /></Link></div><div className="destination-grid">{destinations.map((place, index) => <Link to={`/explore?q=${encodeURIComponent(place.name)}`} className="destination-card" key={place.name}><div className="destination-image"><img src={`/images/places/${place.image}`} alt={place.name} loading="lazy" /><span className="destination-number">0{index + 1}</span><span className="destination-arrow"><ArrowUpRight size={20} /></span></div><p className="eyebrow mt-5">{place.category}</p><h3>{place.name}</h3><p className="text-sm text-ink-muted mt-2">{place.text}</p></Link>)}</div></section>
    <section className="planning-band"><div className="page-width planning-grid"><div><p className="eyebrow">A LITTLE LESS PLANNING</p><h2>More moments.<br /><em>Fewer tabs open.</em></h2><p className="mt-5 text-sm leading-7 text-white/70 max-w-sm">From the first stop to the last cup of chai, keep your whole Jaipur journey in one place.</p><button className="text-link mt-7" onClick={() => { setItinerary(MOCK_ITINERARY); navigate('/itinerary') }}>See a sample itinerary <ArrowUpRight size={18} /></button></div><div className="planning-tools">{[
      { icon: Sparkles, title: 'A plan that feels like you', text: 'Set your interests, pace, and time. Build a day worth looking forward to.', to: '/plan/setup' },
      { icon: Wallet, title: 'Room for one more experience', text: 'Know where your money goes, before your journey begins.', to: '/budget' },
      { icon: Route, title: 'Find your way, the local way', text: 'Explore bus routes and connections across the city.', to: '/route-planner' },
    ].map(({ icon: Icon, ...item }) => <Link to={item.to} className="planning-tool" key={item.to}><Icon size={25} strokeWidth={1.3} /><div><h3>{item.title}</h3><p>{item.text}</p></div><ArrowUpRight size={20} /></Link>)}</div></div></section>
    <section className="page-width home-section slow-section"><img src="/images/places/nahargarh-fort.jpg" alt="Nahargarh Fort overlooking Jaipur" loading="lazy" /><div><p className="eyebrow"><Clock size={14} /> GO AT YOUR OWN PACE</p><h2>The best part?<br /><em>The in-between.</em></h2><p className="text-ink-muted text-sm leading-7 mt-5">Leave room for a winding lane, an unexpected view, or a conversation over chai. Create a trip with enough structure to feel easy, and enough freedom to feel like yours.</p><Link to="/plan/setup" className="btn-primary mt-7">Find your kind of Jaipur <ArrowUpRight size={16} /></Link></div></section>
  </main><footer className="site-footer page-width"><Brand /><p>Made for curious people. Inspired by Jaipur.</p><Link to="/explore" className="text-link">Keep exploring <ArrowUpRight size={16} /></Link></footer><BottomNav /></div>
}
