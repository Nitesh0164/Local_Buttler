export const INITIAL_MESSAGES = [
  {
    id: 'msg-welcome',
    role: 'ai',
    type: 'text',
    text: 'नमस्ते! 🙏 I\'m your AI trip planner for Jaipur. Tell me your budget, number of days, and travel style — I\'ll craft a personalised day-wise itinerary with food, heritage, and hidden gems.',
    ts: new Date(Date.now() - 120000).toISOString(),
  },
]

// Shown under an itinerary. Each prompt changes the current plan.
export const SMART_CHIPS = [
  { id:'cheaper',  label:'💸 Make it cheaper',        prompt:'Make this itinerary cheaper' },
  { id:'cafes',    label:'☕ Add more cafes',          prompt:'Add more cafes to this itinerary' },
  { id:'family',   label:'👨‍👩‍👧 More family-friendly',  prompt:'Make this itinerary family-friendly' },
  { id:'travel',   label:'🚗 Reduce travel time',      prompt:'Reduce the travel time in this itinerary' },
  { id:'hidden',   label:'💎 More hidden gems',        prompt:'Add more hidden gems to this itinerary' },
  { id:'budget',   label:'📊 Show budget breakdown',   prompt:'Show the cost breakdown for this itinerary' },
]

export const QUICK_PROMPTS = [
  'Plan a 2-day trip under ₹3,000',
  'Best street food near Hawa Mahal?',
  'Suggest a rooftop restaurant for dinner',
  'How to get from Amber Fort to City Palace?',
  'What\'s the best time to visit in the year?',
]
