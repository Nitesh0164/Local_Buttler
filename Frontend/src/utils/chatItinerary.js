// Converts between the backend planner's format and the shapes the itinerary pages use.

const EARLIEST_HOUR = { morning: 8.5, 'late morning': 11, afternoon: 13, evening: 17, night: 19.5 }
const HOURS_PER_STOP = 2
const PERIOD_ICONS = { Morning: '☀️', Afternoon: '🌤️', Evening: '🌇' }
const DAY_EMOJIS = ['🏰', '🍴', '🛍️', '💎', '📸']

const formatTime = (hour) => {
  const h = Math.floor(hour)
  const minutes = hour % 1 ? '30' : '00'
  return `${h % 12 || 12}:${minutes} ${h >= 12 ? 'PM' : 'AM'}`
}

const periodFor = (hour) => (hour < 12 ? 'Morning' : hour < 17 ? 'Afternoon' : 'Evening')

function toPeriods(stops, dayNumber) {
  const periods = []
  let clock = 0

  stops.forEach((stop, index) => {
    const start = Math.max(clock, EARLIEST_HOUR[stop.suggestedTimeOfDay?.toLowerCase()] ?? 13)
    clock = start + HOURS_PER_STOP

    const name = periodFor(start)
    let period = periods.find((p) => p.period === name)
    if (!period) {
      period = { period: name, icon: PERIOD_ICONS[name], items: [] }
      periods.push(period)
    }
    period.items.push({
      id: `d${dayNumber}-${index}`,
      time: formatTime(start),
      place: stop.placeName,
      placeId: stop.slug,
      category: stop.category,
      cost: Number(stop.estimatedSpend ?? 0),
      duration: stop.duration,
      note: stop.tip,
      highlight: index === 0,
    })
  })
  return periods
}

export function toItinerary(plan) {
  const cost = plan.estimatedBudget
  return {
    tripId: `trip_${Date.now()}`,
    city: plan.city.toLowerCase(),
    title: `${plan.days}-Day Jaipur Itinerary`,
    summary: plan.summary,
    generatedAt: new Date().toISOString(),
    days: plan.dayPlans.map((day) => ({
      dayNumber: day.dayNumber,
      label: `Day ${day.dayNumber}`,
      theme: day.theme,
      emoji: DAY_EMOJIS[(day.dayNumber - 1) % DAY_EMOJIS.length],
      periods: toPeriods(day.stops, day.dayNumber),
    })),
    budget: {
      food: Number(cost.foodSpend),
      travel: Number(cost.transportSpend),
      tickets: Number(cost.placesSpend),
      misc: Number(cost.miscSpend),
    },
    totalCost: Number(cost.totalEstimatedCost),
    tips: ['This estimate is per person and does not include your hotel.', ...(plan.notes ?? [])],
  }
}

/** Everything the itinerary store needs, including the context used for follow-up changes. */
export function toGeneratedTrip(plan, context) {
  const itinerary = toItinerary(plan)
  const totalBudget = Number(context.budget ?? itinerary.totalCost)
  return {
    itinerary,
    budgetBreakdown: {
      totalBudget,
      estimatedTotal: itinerary.totalCost,
      remaining: Math.max(totalBudget - itinerary.totalCost, 0),
    },
    preferences: {
      days: context.days,
      budget: totalBudget,
      interests: context.interests,
      travelStyle: context.groupType ?? context.travelStyle,
      chatContext: context,
    },
  }
}

/** Turns saved preferences (from chat or the planner form) into the fields the chat API expects. */
export function toChatContext(preferences) {
  if (!preferences) return {}
  if (preferences.chatContext) return preferences.chatContext

  const traveller = String(preferences.travelStyle ?? '').toLowerCase()
  const group = ['solo', 'couple', 'family', 'friends'].find((g) => traveller.startsWith(g)) ?? null
  const pace = String(preferences.pace ?? '').toLowerCase()
  let style = null
  if (pace.startsWith('relaxed')) style = 'relaxed'
  else if (pace.startsWith('fast')) style = 'fast-paced'
  else if (group === 'family') style = 'family-friendly'

  return {
    days: preferences.days,
    budget: preferences.budget || null,
    interests: preferences.interests ?? [],
    travelStyle: style,
    groupType: group,
  }
}
