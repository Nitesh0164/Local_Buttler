package com.example.jaipurtravel.service.impl;

import com.example.jaipurtravel.dto.request.ChatMessageRequest;
import com.example.jaipurtravel.dto.request.GeneratePlannerRequest;
import com.example.jaipurtravel.dto.request.HotelSearchRequest;
import com.example.jaipurtravel.dto.response.*;
import com.example.jaipurtravel.dto.response.PlannerResponse.*;
import com.example.jaipurtravel.entity.*;
import com.example.jaipurtravel.exception.ResourceNotFoundException;
import com.example.jaipurtravel.integration.HuggingFaceClient;
import com.example.jaipurtravel.repository.*;
import com.example.jaipurtravel.service.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.example.jaipurtravel.service.TripRequestParser.has;

/**
 * Chat assistant. Facts always come from the database; when an AI key is configured the
 * model answers in its own words using those facts, otherwise the facts are the answer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final String CITY = "Jaipur";
    private static final int MAX_DAYS = 14;
    private static final List<String> STARTERS = List.of(
            "Plan a 2-day trip under ₹3,000", "Tell me about Hawa Mahal",
            "How do I get from Ajmeri Gate to Amber Fort?", "Best cafes in Jaipur");

    private final ChatSessionRepository sessionRepo;
    private final ChatMessageRepository messageRepo;
    private final UserRepository userRepo;
    private final PlaceRepository placeRepo;
    private final BusRouteRepository busRouteRepo;
    private final TripRepository tripRepo;
    private final IntentResolverService intentResolver;
    private final PlaceMatcher placeMatcher;
    private final ChatRouteFinder routeFinder;
    private final WeatherService weatherService;
    private final HuggingFaceClient aiClient;
    private final HotelService hotelService;
    private final PlannerService plannerService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public ChatReplyResponse processMessage(ChatMessageRequest req, String email) {
        String message = req.getMessage().trim();
        // Guests (no email) can chat, but nothing is stored for them
        User user = email != null ? findUser(email) : null;
        ChatSession session = user != null ? resolveSession(req.getSessionId(), user, message) : null;
        saveMessage(session, "user", message, MessageType.GENERAL_CHAT);

        List<Place> places = placeRepo.findAll();
        MessageType intent = MessageType.GENERAL_CHAT;
        ChatResult result = smallTalk(message.toLowerCase());

        if (result == null) {
            Place mentioned = placeMatcher.find(message, places).orElse(null);
            intent = intentResolver.resolveIntent(message, mentioned != null);
            Place place = mentioned != null ? mentioned : placeFromHistory(message, req.getHistory(), places);
            if (intent == MessageType.GENERAL_CHAT && place != null) intent = MessageType.PLACE_INFO;
            log.info("Chat intent: {}", intent);

            result = switch (intent) {
                case PLACE_INFO -> handlePlaceQuery(message, place, places);
                case ROUTE_INFO -> handleRouteQuery(message, place, places);
                case WEATHER_INFO -> handleWeatherQuery(message);
                case ITINERARY_INFO -> handleItineraryQuery(req, message);
                case TRIP_INFO -> handleTripQuery(user);
                case FOOD_INFO -> handleFoodQuery(message, place, places);
                case HOTEL_INFO -> handleHotelQuery(message, place);
                case GENERAL_CHAT -> handleGeneralChat(message);
            };

            // Routes, itineraries and saved trips are exact data, so the AI never rewrites those
            boolean exact = intent == MessageType.ROUTE_INFO || intent == MessageType.ITINERARY_INFO
                    || intent == MessageType.TRIP_INFO;
            if (!exact) result = withAi(result, message, req.getHistory(), places);
        }

        saveMessage(session, "assistant", result.reply, intent);
        return ChatReplyResponse.builder()
                .sessionId(session != null ? session.getId() : null)
                .messageType(intent.name())
                .reply(result.reply)
                .sourceType(result.sourceType)
                .suggestions(result.suggestions)
                .relatedData(result.relatedData)
                .build();
    }

    // ── Small talk ──────────────────────────────────────────────────

    private ChatResult smallTalk(String lower) {
        String clean = lower.replaceAll("[^a-z ]", "").trim();
        if (clean.matches("(?:hi+|hello+|hey+|namaste|namaskar|good (?:morning|afternoon|evening))(?: there| ji)?")) {
            return db("Hi! I'm your Jaipur travel assistant. I can plan trips, find bus routes, and tell you about "
                    + "places, food, hotels and the weather. What would you like to explore?", STARTERS);
        }
        if (clean.matches("(?:ok(?:ay)? )?(?:thanks?|thank you|thankyou|thx|dhanyavaad|shukriya)(?: so much| a lot)?")) {
            return db("You're welcome! Anything else you'd like to know about Jaipur?", STARTERS);
        }
        if (clean.matches("bye|goodbye|good night|see you")) {
            return db("Have a wonderful time in Jaipur! 👋", List.of());
        }
        return null;
    }

    // ── Places ──────────────────────────────────────────────────────

    private ChatResult handlePlaceQuery(String message, Place place, List<Place> places) {
        String lower = message.toLowerCase();
        if (place != null) return describePlace(place, lower);

        // A sight we only know as a neighbour of other places, e.g. Jaigarh Fort
        ChatResult neighbour = describeNeighbour(lower, places);
        if (neighbour != null) return neighbour;

        List<Place> matches;
        String title;
        if (has(lower, "hidden gems?|offbeat|off-beat|lesser[- ]known")) {
            matches = byCategory(places, "Hidden Gems");
            title = "💎 **Hidden gems in Jaipur**";
        } else if (has(lower, "shopping|shop|markets?|bazaars?|bazars?")) {
            matches = byCategory(places, "Shopping");
            title = "🛍️ **Where to shop in Jaipur**";
        } else if (has(lower, "forts?|palaces?|museums?|monuments?|heritage|histor(?:y|ic|ical)")) {
            matches = byCategory(places, "Heritage");
            List<Place> specific = matches.stream().filter(p -> {
                String name = p.getName().toLowerCase();
                return has(lower, "forts?") && has(name, "fort")
                        || has(lower, "museums?") && hasTag(p, "museum")
                        || has(lower, "palaces?") && has(name, "palace|mahal");
            }).toList();
            if (!specific.isEmpty()) matches = specific;
            title = "🏰 **Heritage sights in Jaipur**";
        } else {
            matches = places.stream().filter(p -> Boolean.TRUE.equals(p.getMustSee())).toList();
            title = "📍 **Must-see places in Jaipur**";
        }
        if (matches.isEmpty()) return db("I don't have any places listed for that yet.", STARTERS);

        List<Place> top = byRating(matches).limit(6).toList();
        String reply = title + "\n\n" + top.stream().map(this::placeLine).collect(Collectors.joining("\n"));
        return db(reply, List.of("Tell me about " + top.get(0).getName(), "Plan a 2-day trip", "Best cafes in Jaipur"));
    }

    private ChatResult describePlace(Place p, String lower) {
        StringBuilder sb = new StringBuilder();
        String name = "**" + p.getName() + "**";
        // Answer the specific question first when there is one
        if (has(lower, "fees?|tickets?|price|cost|entry|how much")) {
            sb.append("🎟️ Entry to ").append(name).append(" is **").append(fee(p)).append("**.");
            if (p.getTip() != null) sb.append("\n\n💡 ").append(p.getTip());
        } else if (has(lower, "best time|when (?:to|should)")) {
            sb.append("⏰ The best time to visit ").append(name).append(" is **").append(orUnknown(p.getBestTime()))
                    .append("**.\n\nHours: ").append(orUnknown(p.getOpenHours())).append(".");
        } else if (has(lower, "open|close|closed|closing|opening|timings?|hours")) {
            sb.append("🕐 ").append(name).append(" hours: **").append(orUnknown(p.getOpenHours())).append("**.");
            if (p.getBestTime() != null) sb.append("\n\nBest time to go: ").append(p.getBestTime()).append(".");
        } else if (has(lower, "how long|duration|time needed")) {
            sb.append("⏱️ Plan about **").append(orUnknown(p.getDuration())).append("** for ").append(name).append(".");
        } else if (has(lower, "near|nearby|around|close to|similar")) {
            List<String> nearby = list(p.getNearbyJson());
            sb.append("📍 **Near ").append(p.getName()).append(":** ")
                    .append(nearby.isEmpty() ? "nothing listed yet." : String.join(", ", nearby) + ".");
            List<String> food = list(p.getNearbyFoodJson());
            if (!food.isEmpty()) sb.append("\n\n🍽️ **Food nearby:** ").append(String.join(", ", food)).append(".");
        } else {
            sb.append("### ").append(p.getName()).append("\n");
            sb.append(p.getOverview() != null ? p.getOverview() : orUnknown(p.getShortDesc())).append("\n\n");
            sb.append("- 📍 **Area:** ").append(orUnknown(p.getArea())).append("\n");
            sb.append("- 🎟️ **Entry:** ").append(fee(p)).append("\n");
            sb.append("- 🕐 **Hours:** ").append(orUnknown(p.getOpenHours())).append("\n");
            sb.append("- ⏰ **Best time:** ").append(orUnknown(p.getBestTime())).append("\n");
            if (p.getRating() != null) sb.append("- ⭐ **Rating:** ").append(p.getRating()).append("/5\n");
            if (p.getTip() != null) sb.append("\n💡 ").append(p.getTip());
        }
        return new ChatResult(sb.toString(), "DB",
                List.of("Food near " + p.getName(), "How do I reach " + p.getName() + "?", "What is near " + p.getName() + "?"),
                Map.of("placeId", p.getId(), "slug", p.getSlug()));
    }

    private ChatResult describeNeighbour(String lower, List<Place> places) {
        for (Place place : places) {
            for (String name : list(place.getNearbyJson())) {
                boolean known = places.stream().anyMatch(p -> p.getName().equalsIgnoreCase(name));
                if (known || !lower.contains(name.toLowerCase())) continue;
                String near = places.stream()
                        .filter(p -> list(p.getNearbyJson()).contains(name))
                        .map(p -> "**" + p.getName() + "**").limit(3).collect(Collectors.joining(", "));
                return db("I don't have timings or ticket details for **" + name + "**, but it's close to " + near
                                + ", so you can combine them in one half-day.",
                        List.of("Tell me about " + place.getName(), "How do I reach " + place.getName() + "?"));
            }
        }
        return null;
    }

    // ── Bus routes ──────────────────────────────────────────────────

    private static final List<Pattern> FROM_TO = List.of(
            Pattern.compile("\\bfrom (.+?) (?:to|till|until) (.+)"),
            Pattern.compile("\\bbetween (.+?) and (.+)"),
            Pattern.compile("\\b(?:i am|i'm|im) (?:at|in|near) (.+?)[,.]? (?:and|how|i|want|need) .*?\\b(?:go to|get to|reach|visit|to) (.+)"));
    private static final Pattern TO_FROM = Pattern.compile("\\b(?:reach|get to|go to|to|for) (.+?) from (.+)");
    private static final Pattern ONLY_TO = Pattern.compile(
            "\\b(?:reach|get to|go to|bus(?:es)? (?:to|for)|route to|directions? to|travel to) (.+)");
    private static final Pattern BARE_TO = Pattern.compile("^(.+?) to (.+)$");

    private ChatResult handleRouteQuery(String message, Place place, List<Place> places) {
        String text = message.toLowerCase().replaceAll("\\s+", " ").trim();
        String from = null;
        String to = null;

        for (Pattern p : FROM_TO) {
            Matcher m = p.matcher(text);
            if (m.find()) {
                from = m.group(1);
                to = m.group(2);
                break;
            }
        }
        if (to == null) {
            Matcher toFrom = TO_FROM.matcher(text);
            Matcher onlyTo = ONLY_TO.matcher(text);
            Matcher bareTo = BARE_TO.matcher(text);
            if (toFrom.find()) {
                to = toFrom.group(1);
                from = toFrom.group(2);
            } else if (onlyTo.find()) {
                to = onlyTo.group(1);
            } else if (bareTo.find()) {
                from = bareTo.group(1);
                to = bareTo.group(2);
            } else if (place != null) {
                to = place.getName();
            }
        }
        if (to == null) {
            return db("🚌 I can find city buses for you. Where are you starting from, and where do you want to go?",
                    List.of("Ajmeri Gate to Amber Fort", "Amber Fort to City Palace", "Airport to Hawa Mahal"));
        }

        List<BusRoute> routes = busRouteRepo.findAll();
        ChatRouteFinder.Endpoint end = endpoint(to, place, places, routes);
        if (from == null) return describeHowToReach(end, routes);
        ChatRouteFinder.Endpoint start = endpoint(from, place, places, routes);

        for (ChatRouteFinder.Endpoint e : List.of(start, end)) {
            if (e.stop() != null) continue;
            if (e.place() == null) {
                return db("I couldn't find a bus stop called **" + e.label() + "**. Try a nearby landmark or main stop, "
                                + "such as Ajmeri Gate, Chandpole, Badi Chopar, Sanganer or Railway Station.",
                        List.of("Ajmeri Gate to Amber Fort", "Railway Station to Hawa Mahal"));
            }
            return db("🚕 I don't have a bus stop for **" + e.label() + "** (" + e.place().getArea() + "), so an auto or cab is the "
                            + "easiest way between **" + start.label() + "** and **" + end.label() + "**. Agree the fare before you start.",
                    List.of("Tell me about " + e.label(), "What is near " + e.label() + "?"));
        }

        if (ChatRouteFinder.sameStop(start.stop(), end.stop())) {
            return db("🚶 **" + start.label() + "** and **" + end.label() + "** share the same bus stop (" + end.stop()
                            + "), so it's easiest to walk or take a short rickshaw ride.",
                    List.of("Tell me about " + end.label(), "Food near " + end.label()));
        }

        List<ChatRouteFinder.Journey> journeys = routeFinder.find(start.stop(), end.stop(), routes);
        if (journeys.isEmpty()) {
            return db("I couldn't find a bus from **" + start.label() + "** to **" + end.label()
                            + "**, even with one change. An auto or cab is your best option.",
                    List.of("How do I reach " + end.label() + "?", "Plan a 2-day trip"));
        }

        boolean direct = journeys.get(0).legs().size() == 1;
        StringBuilder sb = new StringBuilder("🚌 **").append(start.label()).append(" → ").append(end.label()).append("**\n\n");
        if (!direct) sb.append("There's no direct bus, but you can do it with one change:\n\n");
        for (ChatRouteFinder.Journey journey : journeys) {
            sb.append("- ").append(journey.legs().stream().map(this::legText).collect(Collectors.joining(", then "))).append("\n");
        }
        String closest = Stream.of(start, end)
                .filter(e -> e.place() != null && !e.label().equalsIgnoreCase(e.stop()))
                .map(e -> e.stop() + " is the closest stop for " + e.label())
                .collect(Collectors.joining("; "));
        if (!closest.isEmpty()) sb.append("\n📍 ").append(closest).append(".");
        sb.append("\n💡 Check the direction with the conductor before you board.");
        return db(sb.toString(), List.of("Tell me about " + end.label(), "How do I reach " + end.label() + "?"));
    }

    private ChatRouteFinder.Endpoint endpoint(String raw, Place current, List<Place> places, List<BusRoute> routes) {
        String text = cleanStop(raw);
        boolean pronoun = text.matches("it|there|here|that place|this place");
        return routeFinder.resolve(pronoun && current != null ? current.getName() : text, places, routes);
    }

    private ChatResult describeHowToReach(ChatRouteFinder.Endpoint end, List<BusRoute> routes) {
        if (end.stop() == null) {
            if (end.place() == null) {
                return db("I don't know a stop called **" + end.label() + "**. Where are you starting from, and which landmark is it near?",
                        List.of("Ajmeri Gate to Amber Fort", "Airport to Hawa Mahal"));
            }
            return db("🚕 **" + end.label() + "** (" + end.place().getArea() + ") isn't on a bus route I know, so take an auto or cab."
                            + (end.place().getTip() != null ? "\n\n💡 " + end.place().getTip() : ""),
                    List.of("Tell me about " + end.label(), "What is near " + end.label() + "?"));
        }
        String buses = routeFinder.serving(end.stop(), routes).stream().limit(6)
                .map(r -> "- **Bus " + r.getRouteNo() + "** (" + r.getFromStop() + " ↔ " + r.getToStop() + ")")
                .collect(Collectors.joining("\n"));
        return db("🚌 The stop for **" + end.label() + "** is **" + end.stop() + "**. These buses go there:\n\n" + buses
                        + "\n\nTell me where you're starting from and I'll find the best one.",
                List.of("Ajmeri Gate to " + end.label(), "Railway Station to " + end.label(), "Airport to " + end.label()));
    }

    private String legText(ChatRouteFinder.Leg leg) {
        BusRoute r = leg.route();
        StringBuilder sb = new StringBuilder("**Bus ").append(r.getRouteNo()).append("** from ").append(leg.from())
                .append(" to ").append(leg.to()).append(" (").append(leg.stops()).append(leg.stops() == 1 ? " stop" : " stops");
        if (r.getFareMin() != null && r.getFareMax() != null) {
            sb.append(", fare ₹").append(money(r.getFareMin())).append("–₹").append(money(r.getFareMax()));
        }
        if (r.getHeadwayMinutes() != null) sb.append(", every ").append(r.getHeadwayMinutes()).append(" min");
        return sb.append(")").toString();
    }

    private String cleanStop(String raw) {
        return raw.replaceAll("[?.!,]", " ")
                .replaceAll("\\b(?:by|via|using|in) (?:a |the )?(?:bus|city bus|public transport|auto|cab|metro)\\b", " ")
                .replaceAll("\\b(?:please|now|today|tomorrow|bus|buses|route)\\b", " ")
                .replaceAll("^\\s*(?:(?:reach|get to|go to|get|go|visit|travel|the)\\s+)+", "")
                .replaceAll("\\s+", " ").trim();
    }

    // ── Weather ─────────────────────────────────────────────────────

    private ChatResult handleWeatherQuery(String message) {
        String lower = message.toLowerCase();
        List<String> suggestions = List.of("What should I pack?", "Best time to visit Jaipur", "Plan a 2-day trip");

        Month asked = Arrays.stream(Month.values())
                .filter(m -> has(lower, m == Month.MAY ? "in may|during may"
                        : m.getDisplayName(TextStyle.FULL, Locale.ENGLISH).toLowerCase()))
                .findFirst().orElse(null);
        if (asked != null) return db(seasonText(asked), suggestions);
        if (has(lower, "season|best time|when (?:to|should)")) return db(bestTimeText(), suggestions);

        WeatherResponse weather = weatherService.getCurrentWeather(CITY);
        if (!weather.isLive()) {
            return db("I can't get live weather right now, so here's what's typical for this time of year.\n\n"
                    + seasonText(LocalDate.now().getMonth()), suggestions);
        }
        WeatherTravelAdviceResponse advice = weatherService.getTravelAdvice(CITY);
        StringBuilder sb = new StringBuilder("🌤️ **").append(weatherService.getWeatherSummary(CITY)).append("**\n\n")
                .append(advice.getOverallAdvice()).append("\n");
        advice.getRecommendations().forEach(r -> sb.append("\n- ").append(r));
        return db(sb.toString(), suggestions);
    }

    private String seasonText(Month month) {
        String name = "**Jaipur in " + month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + "** ";
        return switch (month) {
            case NOVEMBER, DECEMBER, JANUARY, FEBRUARY -> "❄️ " + name + "is in the cool, dry season: pleasant days "
                    + "(about 22–28°C) and cold nights (about 8–13°C). It's ideal for forts and walking. "
                    + "Carry a jacket for mornings and evenings.";
            case MARCH, OCTOBER -> "🌤️ " + name + "has warm days (about 31–34°C) and mild nights (about 17–20°C). "
                    + "It's a good time to visit, with fewer crowds than peak winter.";
            case APRIL, MAY, JUNE -> "🔥 " + name + "is very hot, often 37–42°C or more. See forts before 10 AM, "
                    + "stay indoors around midday, and drink plenty of water.";
            case JULY, AUGUST, SEPTEMBER -> "🌧️ " + name + "is in the monsoon: about 25–34°C, humid, with heavy showers "
                    + "at times. The hills are green, but fort paths get slippery. Carry an umbrella.";
        };
    }

    private String bestTimeText() {
        return "🗓️ **October to March** is the best time to visit Jaipur, with pleasant days for forts and markets.\n\n"
                + "- **Nov–Feb:** coolest and busiest, with cold nights\n"
                + "- **Mar and Oct:** warm, with fewer crowds\n"
                + "- **Apr–Jun:** very hot, often above 40°C\n"
                + "- **Jul–Sep:** monsoon, green but humid";
    }

    // ── Itineraries ─────────────────────────────────────────────────

    private ChatResult handleItineraryQuery(ChatMessageRequest req, String message) {
        String lower = message.toLowerCase();

        // What the user just typed wins; earlier preferences only fill the gaps
        Integer askedDays = TripRequestParser.days(lower);
        int days = 2;
        if (askedDays != null) {
            days = askedDays;
        } else if (req.getDays() != null && req.getDays() > 0) {
            days = req.getDays();
            if (has(lower, "more day|extra day|another day")) days++;
            if (has(lower, "fewer days|less day|shorter")) days--;
        }
        boolean tooLong = days > MAX_DAYS;
        days = Math.max(1, Math.min(MAX_DAYS, days));

        BigDecimal budget = TripRequestParser.budget(lower, days);
        if (budget == null && req.getBudget() != null && req.getBudget().signum() > 0) budget = req.getBudget();

        Set<String> priority = new LinkedHashSet<>(TripRequestParser.interests(lower));
        if (req.getPriorityInterests() != null) priority.addAll(req.getPriorityInterests());
        Set<String> interests = new LinkedHashSet<>(priority);
        if (req.getInterests() != null) interests.addAll(req.getInterests());
        if (interests.isEmpty()) interests.addAll(List.of("Heritage", "Food"));

        String group = TripRequestParser.group(lower);
        if (group == null) group = req.getGroupType();
        String style = TripRequestParser.style(lower);
        if (style == null) style = req.getTravelStyle();
        if (style == null || style.isBlank()) style = "family".equals(group) ? "family-friendly" : "comfort";

        PlannerResponse plan = generatePlan(days, budget, interests, priority, style, group);
        boolean trimmed = false;
        if (budget != null && total(plan).compareTo(budget) > 0 && !"budget".equals(style)) {
            PlannerResponse cheaper = generatePlan(days, budget, interests, priority, "budget", group);
            if (total(cheaper).compareTo(total(plan)) < 0) {
                plan = cheaper;
                trimmed = true;
            }
        }

        // Sent back with the next message so "make it cheaper" changes this plan
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("days", days);
        context.put("budget", budget);
        context.put("interests", interests);
        context.put("priorityInterests", priority);
        context.put("travelStyle", plan.getTravelStyle());
        context.put("groupType", group);

        return new ChatResult(describePlan(plan, budget, trimmed, tooLong, has(lower, "breakdown")), "DB",
                List.of("Make this itinerary cheaper", "Add more cafes to this itinerary",
                        "Make this itinerary more relaxed", "What should I pack?"),
                Map.of("plannerResponse", plan, "context", context));
    }

    private PlannerResponse generatePlan(int days, BigDecimal budget, Set<String> interests, Set<String> priority,
                                         String style, String group) {
        GeneratePlannerRequest request = new GeneratePlannerRequest();
        request.setCity(CITY);
        request.setDays(days);
        request.setBudget(budget);
        request.setInterests(new ArrayList<>(interests));
        request.setPriorityInterests(new ArrayList<>(priority));
        request.setTravelStyle(style);
        request.setGroupType(group);
        return plannerService.generateItinerary(request);
    }

    private String describePlan(PlannerResponse plan, BigDecimal budget, boolean trimmed, boolean tooLong, boolean breakdown) {
        StringBuilder sb = new StringBuilder("🗺️ Here's your **").append(plan.getDays()).append("-day Jaipur itinerary**");
        if (plan.getGroupType() != null) {
            sb.append(" for ").append(switch (plan.getGroupType()) {
                case "family" -> "a family";
                case "couple" -> "a couple";
                case "solo" -> "a solo traveller";
                default -> plan.getGroupType();
            });
        }
        sb.append(".");
        if (tooLong) sb.append(" I can plan up to ").append(MAX_DAYS).append(" days at a time.");
        sb.append("\n\n");
        for (PlannerDay day : plan.getDayPlans()) {
            sb.append("- **Day ").append(day.getDayNumber()).append(":** ")
                    .append(day.getStops().isEmpty() ? "Free day to explore at your own pace"
                            : day.getStops().stream().map(PlannerStop::getPlaceName).collect(Collectors.joining(" → ")))
                    .append("\n");
        }

        BigDecimal total = total(plan);
        sb.append("\n💰 **About ₹").append(money(total)).append("** per person, not including your hotel.");
        if (budget != null) {
            BigDecimal left = budget.subtract(total);
            if (left.signum() >= 0) {
                sb.append(" That leaves ₹").append(money(left)).append(" of your ₹").append(money(budget)).append(" budget.");
            } else {
                sb.append(" That's ₹").append(money(left.negate())).append(" over your ₹").append(money(budget))
                        .append(" budget. Fewer days would bring it down.");
            }
            if (trimmed) sb.append(" I kept food and transport simple to save money.");
        }
        if (breakdown) {
            PlannerBudget cost = plan.getEstimatedBudget();
            sb.append("\n\n**Cost breakdown**\n")
                    .append("- Tickets and activities: ₹").append(money(cost.getPlacesSpend())).append("\n")
                    .append("- Food: ₹").append(money(cost.getFoodSpend())).append("\n")
                    .append("- Local transport: ₹").append(money(cost.getTransportSpend())).append("\n")
                    .append("- Extras: ₹").append(money(cost.getMiscSpend())).append("\n\n")
                    .append("💡 To save more, use city buses and add free places such as Panna Meena Ka Kund.");
        }
        return sb.toString();
    }

    private BigDecimal total(PlannerResponse plan) {
        return plan.getEstimatedBudget().getTotalEstimatedCost();
    }

    private ChatResult handleTripQuery(User user) {
        // The Saved Trips page keeps trips in the browser, so the database may not have them
        List<Trip> trips = user != null ? tripRepo.findByUserOrderByCreatedAtDesc(user) : List.of();
        if (trips.isEmpty()) {
            return db("You'll find your trips on the **Saved Trips** page. To add one from here, ask me to plan a trip, "
                    + "then tap the bookmark icon at the top.", List.of("Plan a 2-day trip", "Plan a weekend trip for a couple"));
        }
        String lines = trips.stream()
                .map(t -> "- **" + t.getTitle() + "**: " + t.getDays() + " days, ₹" + t.getTotalCost())
                .collect(Collectors.joining("\n"));
        return new ChatResult("📁 **Your saved trips**\n\n" + lines, "DB", List.of("Plan a 2-day trip"),
                Map.of("tripCount", trips.size()));
    }

    // ── Hotels ──────────────────────────────────────────────────────

    private ChatResult handleHotelQuery(String message, Place place) {
        String lower = message.toLowerCase();
        BigDecimal budgetMax = TripRequestParser.budget(lower, 1);
        String area = Stream.of("mi road", "bani park", "c-scheme", "vaishali nagar", "malviya nagar", "tonk road",
                        "amer road", "sindhi camp", "mansarovar", "airport", "civil lines", "johari bazaar")
                .filter(lower::contains).findFirst().orElse(null);
        String areaLabel = area;
        if (area == null && place != null && place.getArea() != null) {
            area = place.getArea().split(",")[0];
            // Hotel listings use street names for these areas
            if (area.equalsIgnoreCase("Old City")) area = "johari bazaar";
            else if (area.toLowerCase().contains("amer")) area = "amer";
            areaLabel = place.getName();
        }

        List<HotelResponse> hotels = searchHotels(area, budgetMax);
        boolean noneInArea = hotels.isEmpty() && area != null;
        if (noneInArea) hotels = searchHotels(null, budgetMax);
        List<String> suggestions = List.of("Budget hotels under ₹2,000", "Luxury hotels in Jaipur", "Hotels near Amber Fort");
        if (hotels.isEmpty()) {
            return db("🏨 I couldn't find a hotel matching that. Try a higher price or a different area.", suggestions);
        }

        Comparator<HotelResponse> byPrice = Comparator.comparing(
                h -> h.getPriceMin() != null ? h.getPriceMin() : BigDecimal.ZERO);
        if (has(lower, "cheap|cheapest|budget|hostels?|low[- ]cost")) {
            hotels = hotels.stream().sorted(byPrice).toList();
        } else if (has(lower, "luxury|premium|5[- ]star|royal|best")) {
            hotels = hotels.stream().sorted(byPrice.reversed()).toList();
        }

        StringBuilder sb = new StringBuilder("🏨 **Hotels in Jaipur");
        if (areaLabel != null && !noneInArea) sb.append(" near ").append(areaLabel);
        if (budgetMax != null) sb.append(" under ₹").append(money(budgetMax));
        sb.append("**\n\n");
        if (noneInArea) sb.append("I don't have any listed near ").append(areaLabel).append(", so here are options across the city.\n\n");
        hotels.stream().limit(5).forEach(h -> {
            sb.append("- **").append(h.getName()).append("**");
            if (h.getArea() != null) sb.append(", ").append(h.getArea());
            if (h.getStarRating() != null) sb.append(", ").append(h.getStarRating()).append("-star");
            if (h.getPriceMin() != null) {
                sb.append(", ₹").append(money(h.getPriceMin()));
                if (h.getPriceMax() != null) sb.append("–₹").append(money(h.getPriceMax()));
                sb.append(" a night");
            }
            sb.append("\n");
        });
        sb.append("\nThese are estimated prices, so check with the hotel before you book.");
        return new ChatResult(sb.toString(), "DB", suggestions, Map.of("hotelCount", hotels.size(), "priceType", "ESTIMATED"));
    }

    private List<HotelResponse> searchHotels(String area, BigDecimal budgetMax) {
        HotelSearchRequest search = new HotelSearchRequest();
        search.setCity("jaipur");
        search.setArea(area);
        search.setBudgetMax(budgetMax);
        return hotelService.searchHotels(search);
    }

    // ── Food ────────────────────────────────────────────────────────

    private ChatResult handleFoodQuery(String message, Place place, List<Place> places) {
        String lower = message.toLowerCase();

        if (place != null) {
            // "What should I order at Lassiwala" is about the place itself
            if (List.of("Food", "Cafes", "Bars").contains(place.getCategory())) return describePlace(place, lower);
            List<String> nearby = list(place.getNearbyFoodJson());
            if (!nearby.isEmpty()) {
                return db("🍽️ **Food near " + place.getName() + "**\n\n"
                                + nearby.stream().map(n -> "- " + n).collect(Collectors.joining("\n")),
                        List.of("Tell me about Lassiwala", "Best cafes in Jaipur", "How do I reach " + place.getName() + "?"));
            }
        }

        List<Place> matches;
        String title;
        List<String> others = List.of();
        if (has(lower, "rooftop")) {
            matches = places.stream().filter(p -> hasTag(p, "rooftop")).toList();
            title = "🌇 **Rooftop spots in Jaipur**";
            others = places.stream()
                    .flatMap(p -> list(p.getNearbyFoodJson()).stream()
                            .filter(n -> n.toLowerCase().contains("rooftop")).map(n -> n + " (near " + p.getName() + ")"))
                    .limit(1).toList();
        } else if (has(lower, "bars?|pubs?|nightlife|cocktails?|party")) {
            matches = byCategory(places, "Bars");
            title = "🍸 **Bars and nightlife in Jaipur**";
        } else if (has(lower, "caf[eé]s?|coffee|chai|tea")) {
            matches = byCategory(places, "Cafes");
            title = "☕ **Cafes in Jaipur**";
        } else {
            matches = new ArrayList<>(byCategory(places, "Food"));
            matches.addAll(byCategory(places, "Cafes"));
            if (has(lower, "dinner|restaurants?|dine|dining|romantic")) matches.addAll(byCategory(places, "Bars"));
            title = "🍽️ **Where to eat in Jaipur**";
        }

        StringBuilder sb = new StringBuilder(title).append("\n\n");
        byRating(matches).limit(5).forEach(p -> sb.append(placeLine(p)).append("\n"));
        others.forEach(n -> sb.append("- ").append(n).append("\n"));
        if (TripRequestParser.budget(lower, 1) != null) sb.append("\nI don't have menu prices, so check those before you go.");
        return db(sb.toString().trim(), List.of("Food near Hawa Mahal", "Rooftop restaurants", "Tell me about Lassiwala"));
    }

    // ── General questions ───────────────────────────────────────────

    private ChatResult handleGeneralChat(String message) {
        String lower = message.toLowerCase();
        if (has(lower, "best time|when (?:to|should)|which month")) {
            return db(bestTimeText(), List.of("What should I pack?", "Plan a 2-day trip"));
        }
        if (has(lower, "pack|packing|wear|clothes|carry")) {
            return db("🎒 **What to pack for Jaipur**\n\n- Comfortable walking shoes for forts and stepped paths\n"
                            + "- Sunscreen, sunglasses and a refillable water bottle\n- Clothes that cover shoulders and knees for temples\n"
                            + "- A warm layer from November to February, or light cotton from April to September\n"
                            + "- Some cash for autos, street food and markets",
                    List.of("Best time to visit Jaipur", "Plan a 2-day trip"));
        }
        if (has(lower, "autos?|rickshaws?|cabs?|taxis?|uber|ola|metro|get around|getting around|transport")) {
            return db("🛺 **Getting around Jaipur**\n\n- **Walk or cycle-rickshaw** inside the Old City\n"
                            + "- **Auto-rickshaw** for short trips; agree the fare first\n- **App cabs** (Uber, Ola) for the airport and forts\n"
                            + "- **City bus** is cheapest; AC 1 goes to Amber Fort\n- **Metro** connects Mansarovar and the Old City",
                    List.of("Ajmeri Gate to Amber Fort", "Airport to Hawa Mahal"));
        }
        if (has(lower, "how many days|how long")) {
            return db("🗓️ **Two days** covers the main sights at a steady pace. Take **three** if you'd like time for markets, "
                    + "cafes and a sunset at Nahargarh Fort.", List.of("Plan a 2-day trip", "Plan a 3-day trip"));
        }
        return db("I'm not sure about that one. I can help with Jaipur trip plans, places, food, hotels, buses and weather. "
                + "Try one of these:", STARTERS);
    }

    // ── AI ──────────────────────────────────────────────────────────

    /** Lets the AI answer using our facts. Falls back to the database answer if it's off or fails. */
    private ChatResult withAi(ChatResult facts, String message,
                              List<ChatMessageRequest.HistoryMessage> history, List<Place> places) {
        if (!aiClient.isConfigured()) return facts;

        String placeFacts = places.stream()
                .map(p -> "- " + p.getName() + " (" + p.getCategory() + ", " + p.getArea() + "): " + orUnknown(p.getShortDesc())
                        + " Entry " + fee(p) + "; hours " + orUnknown(p.getOpenHours()) + "; best time " + orUnknown(p.getBestTime()))
                .collect(Collectors.joining("\n"));

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content",
                "You are Local Buttler, a friendly travel assistant for Jaipur, India. Answer the user's question directly in under "
                        + "150 words, in the language they use. Use simple markdown (bold and bullet lists only). "
                        + "Take prices, opening hours, hotels and weather only from the facts below; if a detail isn't there, say you're not sure. "
                        + "You may use general knowledge about Jaipur's history, culture and food. "
                        + "Politely decline questions unrelated to travel in Jaipur.\n\n"
                        + "Today is " + LocalDate.now() + ".\n\nPlaces:\n" + placeFacts
                        + "\n\nLookup result for this question (may not be relevant):\n" + facts.reply));
        if (history != null) {
            history.stream()
                    .skip(Math.max(0, history.size() - 8))
                    .filter(h -> h.getContent() != null && !h.getContent().isBlank())
                    .forEach(h -> messages.add(Map.of(
                            "role", "assistant".equals(h.getRole()) ? "assistant" : "user", "content", h.getContent())));
        }
        messages.add(Map.of("role", "user", "content", message));

        String reply = aiClient.chat(messages);
        return reply.isBlank() ? facts : new ChatResult(reply, "HYBRID", facts.suggestions, facts.relatedData);
    }

    // ── Session management ──────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<ChatSessionResponse> getSessions(String email) {
        User user = findUser(email);
        return sessionRepo.findByUserOrderByCreatedAtDesc(user).stream()
                .map(s -> ChatSessionResponse.builder()
                        .id(s.getId()).title(s.getTitle()).messages(null)
                        .createdAt(s.getCreatedAt() != null ? s.getCreatedAt().toString() : null).build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ChatSessionResponse getSession(Long sessionId, String email) {
        User user = findUser(email);
        ChatSession session = sessionRepo.findByIdAndUser(sessionId, user)
                .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", sessionId));

        List<ChatMessageResponse> msgs = session.getMessages().stream()
                .map(m -> ChatMessageResponse.builder()
                        .id(m.getId()).role(m.getRole()).content(m.getContent())
                        .messageType(m.getMessageType().name())
                        .createdAt(m.getCreatedAt() != null ? m.getCreatedAt().toString() : null).build())
                .collect(Collectors.toList());

        return ChatSessionResponse.builder()
                .id(session.getId()).title(session.getTitle())
                .messages(msgs)
                .createdAt(session.getCreatedAt() != null ? session.getCreatedAt().toString() : null)
                .build();
    }

    @Override
    @Transactional
    public void deleteSession(Long sessionId, String email) {
        User user = findUser(email);
        ChatSession session = sessionRepo.findByIdAndUser(sessionId, user)
                .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", sessionId));
        sessionRepo.delete(session);
        log.info("Chat session deleted: id={} by user {}", sessionId, email);
    }

    private ChatSession resolveSession(Long sessionId, User user, String firstMessage) {
        if (sessionId != null) {
            return sessionRepo.findByIdAndUser(sessionId, user)
                    .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", sessionId));
        }
        // Create new session with auto-generated title
        String title = firstMessage.length() > 50 ? firstMessage.substring(0, 47) + "..." : firstMessage;
        ChatSession session = ChatSession.builder().user(user).title(title).build();
        return sessionRepo.save(session);
    }

    // ── Helpers ──────────────────────────────────────────────────────

    private User findUser(String email) {
        return userRepo.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private void saveMessage(ChatSession session, String role, String content, MessageType type) {
        if (session == null) return;
        messageRepo.save(ChatMessage.builder().session(session).role(role).content(content).messageType(type).build());
    }

    /** Resolves "it" or "there" to the last place the user asked about. */
    private Place placeFromHistory(String message, List<ChatMessageRequest.HistoryMessage> history, List<Place> places) {
        if (history == null || !has(message.toLowerCase(), "it|there|that place|this place|nearby")) return null;
        for (int i = history.size() - 1; i >= 0; i--) {
            ChatMessageRequest.HistoryMessage earlier = history.get(i);
            if (earlier.getContent() == null || !"user".equals(earlier.getRole())) continue;
            Optional<Place> place = placeMatcher.find(earlier.getContent(), places);
            if (place.isPresent()) return place.get();
        }
        return null;
    }

    private List<Place> byCategory(List<Place> places, String category) {
        return places.stream().filter(p -> category.equalsIgnoreCase(p.getCategory())).toList();
    }

    private Stream<Place> byRating(List<Place> places) {
        Comparator<Place> rating = Comparator.comparing(p -> p.getRating() != null ? p.getRating() : BigDecimal.ZERO);
        return places.stream().sorted(rating.reversed());
    }

    private boolean hasTag(Place place, String tag) {
        return place.getTags().stream().anyMatch(t -> tag.equalsIgnoreCase(t.getTag()));
    }

    private String placeLine(Place p) {
        return "- **" + p.getName() + "** (" + orUnknown(p.getArea()) + "): " + orUnknown(p.getTagline())
                + (p.getRating() != null ? " ⭐ " + p.getRating() : "");
    }

    private List<String> list(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private static String fee(Place p) {
        if (p.getEntryFee() == null) return "not listed";
        return p.getEntryFee().signum() == 0 ? "free" : "₹" + money(p.getEntryFee());
    }

    private static String orUnknown(String s) {
        return s == null || s.isBlank() ? "not listed" : s;
    }

    private static String money(BigDecimal n) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(n);
    }

    private static ChatResult db(String reply, List<String> suggestions) {
        return new ChatResult(reply, "DB", suggestions, null);
    }

    private record ChatResult(String reply, String sourceType, List<String> suggestions,
            Map<String, Object> relatedData) {
    }
}
