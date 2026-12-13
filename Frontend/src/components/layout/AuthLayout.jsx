import { Link } from 'react-router-dom'
import { ArrowUpRight, MapPin } from 'lucide-react'
import { Brand } from './Navbar'
export default function AuthLayout({ children, signup = false }) {
  return <div className="auth-shell"><aside className="auth-story"><img src="/images/places/Hawamahal.jpg" alt="Hawa Mahal, Jaipur" /><div className="auth-shade" /><div className="auth-brand"><Brand light /></div><div className="auth-story-copy"><p className="eyebrow">YOUR NEXT CHAPTER STARTS HERE</p><h2>A city to explore.<br /><em>A story to make.</em></h2><p>Beautiful places, thoughtful plans, and a little local know-how. Welcome to your Jaipur.</p><span><MapPin size={14} /> THE PINK CITY · RAJASTHAN</span></div></aside><main className="auth-main"><div className="auth-top"><span className="lg:hidden"><Brand /></span><Link className="text-link ml-auto" to={signup ? '/login' : '/signup'}>{signup ? 'Sign in instead' : 'Create an account'} <ArrowUpRight size={15} /></Link></div><div className="auth-form">{children}</div><p className="auth-bottom">A little local knowledge goes a long way.</p></main></div>
}
