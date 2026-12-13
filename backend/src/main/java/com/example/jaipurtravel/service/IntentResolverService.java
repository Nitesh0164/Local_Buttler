package com.example.jaipurtravel.service;

import com.example.jaipurtravel.entity.MessageType;
import org.springframework.stereotype.Service;

import static com.example.jaipurtravel.service.TripRequestParser.has;

/**
 * Detects what a chat message is asking for. Rules run from most to least specific and
 * match whole words, so "hot" never matches "hotel" and "eat" never matches "weather".
 */
@Service
public class IntentResolverService {

    private static final String ITINERARY =
            "itinerary|day plan|plan (?:a|an|my|me|our|the|for)?\\s*.*(?:trip|days?|weekend|visit|tour|holiday|vacation)|make it|one more day|extra day|fewer days";
    private static final String ROUTE =
            "bus|buses|route|routes|reach|commute|directions?|how (?:do|can|to|should)\\b.*\\b(?:go|get|travel)|get to|go to|from .+ to .+|between .+ and .+";
    private static final String WEATHER =
            "weather|temperature|rain|raining|rainy|hot|cold|humid|humidity|forecast|climate|sunny|monsoon|winter|summer|season";
    private static final String HOTEL =
            "hotels?|stay|staying|accommodation|hostels?|resorts?|lodges?|guest ?houses?|homestays?|rooms?";
    private static final String FOOD =
            "food|caf[eé]s?|coffee|chai|tea|restaurants?|eat|eating|drinks?|lassi|breakfast|lunch|dinner|snacks?|bars?|pubs?|nightlife|rooftop|dine|dining|thali|kachori|hungry";
    private static final String PLACES =
            "places?|things to do|what to see|sightsee(?:ing)?|attractions?|forts?|palaces?|temples?|museums?|monuments?|must[- ]see|hidden gems?|shopping|markets?|bazaars?|bazars?|heritage|explore";

    public MessageType resolveIntent(String message, boolean mentionsPlace) {
        String text = message.toLowerCase().trim();

        if (has(text, "my trips|saved trips?|trip history")) return MessageType.TRIP_INFO;

        boolean namesTripLength = TripRequestParser.days(text) != null;
        if (has(text, ITINERARY) || (namesTripLength && !has(text, "bus|buses|hotels?|weather|forecast"))) {
            return MessageType.ITINERARY_INFO;
        }
        if (has(text, HOTEL)) return MessageType.HOTEL_INFO;
        if (has(text, ROUTE) || isBareRoute(text, mentionsPlace)) return MessageType.ROUTE_INFO;
        if (has(text, FOOD)) return MessageType.FOOD_INFO;
        if (has(text, WEATHER) && !mentionsPlace || has(text, "weather|forecast|temperature")) return MessageType.WEATHER_INFO;
        if (mentionsPlace) return MessageType.PLACE_INFO;
        if (has(text, "trip|tour|budget|cheap|cheaper|cost breakdown")) return MessageType.ITINERARY_INFO;
        if (has(text, PLACES)) return MessageType.PLACE_INFO;
        return MessageType.GENERAL_CHAT;
    }

    /** "Ajmeri Gate to Amber Fort", but not "I want to visit Amber Fort". */
    private boolean isBareRoute(String text, boolean mentionsPlace) {
        return mentionsPlace
                && text.matches("^.{3,40}\\sto\\s.{3,40}$")
                && !text.matches(".*\\b(?:want|like|love|need|time|going|way|place|places|things|have|safe|good|when|what|where)\\sto\\s.*");
    }
}
