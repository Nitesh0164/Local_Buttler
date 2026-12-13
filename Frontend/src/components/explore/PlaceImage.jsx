import { useState } from 'react'
import { MapPin } from 'lucide-react'
const localImages = { 'amber-fort': 'Amer-Fort-Jaipur.jpg', 'city-palace': 'city-palace-jaipur-rajasthan-1.jpg', 'hawa-mahal': 'Hawamahal.jpg', 'nahargarh-fort': 'nahargarh-fort.jpg', 'panna-meena': 'panna-meena-ka-kund.jpg', 'panna-meena-ka-kund': 'panna-meena-ka-kund.jpg' }
export default function PlaceImage({ place, className = '' }) {
  const src = localImages[place.id] ? '/images/places/' + localImages[place.id] : place.image
  const [failedSrc, setFailedSrc] = useState(null)
  return src && failedSrc !== src ? <img src={src} alt={place.name} loading="lazy" className={className} onError={() => setFailedSrc(src)} /> : <div className={`flex flex-col items-center justify-center gap-3 bg-primary-light text-primary ${className}`} role="img" aria-label={`Photo unavailable for ${place.name}`}><MapPin size={32} strokeWidth={1} /><span className="text-xs">{place.name}</span></div>
}
