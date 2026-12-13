import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Compass, Menu, X, ArrowUpRight, LogOut, Shield } from 'lucide-react'
import { useState, useEffect } from 'react'
import { useAuthStore } from '../../store/useAuthStore'
const links = [['/', 'Discover'], ['/explore', 'Places'], ['/buses', 'Getting around'], ['/budget', 'Budget'], ['/saved', 'My trips']]
export function Brand({ light = false }) {
  return <Link to="/" className={`brand ${light ? 'brand-light' : ''}`} aria-label="Local Buttler home"><span className="brand-mark"><Compass size={24} strokeWidth={1.4} /></span><span>local buttler<span className="brand-dot">.</span><small>YOUR JAIPUR COMPANION</small></span></Link>
}
export default function Navbar() {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const { isAuthenticated, user, logout } = useAuthStore()
  useEffect(() => { setOpen(false) }, [pathname])
  useEffect(() => { const close = e => { if (e.key === 'Escape') setOpen(false) }; window.addEventListener('keydown', close); return () => window.removeEventListener('keydown', close) }, [])
  const signOut = () => { logout(); navigate('/login', { replace: true }) }
  return <header className="site-nav"><div className="nav-inner"><Brand />
    <nav className="desktop-nav" aria-label="Main navigation">{links.map(([to, label]) => <Link key={to} to={to} aria-current={pathname === to ? 'page' : undefined} className={pathname === to ? 'active' : ''}>{label}</Link>)}</nav>
    <div className="nav-actions">{isAuthenticated ? <>
      {user?.role === 'ADMIN' && <Link to="/admin" className="nav-icon" aria-label="Admin dashboard"><Shield size={18} /></Link>}
      <Link to="/plan/setup" className="btn-primary hidden sm:inline-flex">Plan a trip <ArrowUpRight size={15} /></Link>
      <button className="nav-icon hidden sm:flex" onClick={signOut} aria-label="Sign out" title="Sign out"><LogOut size={17} /></button>
    </> : <Link className="btn-secondary" to={pathname === '/signup' ? '/login' : '/signup'}>{pathname === '/signup' ? 'Sign in' : 'Create account'} <ArrowUpRight size={15} /></Link>}
    <button className="nav-icon lg:hidden" aria-label={open ? 'Close menu' : 'Open menu'} aria-expanded={open} aria-controls="mobile-menu" onClick={() => setOpen(!open)}>{open ? <X size={22} /> : <Menu size={22} />}</button></div></div>
    {open && <nav id="mobile-menu" className="mobile-menu lg:hidden" aria-label="Mobile navigation">{links.map(([to, label]) => <Link key={to} to={to} aria-current={pathname === to ? 'page' : undefined}>{label}<ArrowUpRight size={16} /></Link>)}<Link to="/route-planner">Find a bus route <ArrowUpRight size={16} /></Link><Link to="/plan/setup">Plan a trip <ArrowUpRight size={16} /></Link>{isAuthenticated && <button onClick={signOut}>Sign out <LogOut size={16} /></button>}</nav>}
  </header>
}
