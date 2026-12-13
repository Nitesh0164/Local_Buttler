package com.example.jaipurtravel.service;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pulls trip details (days, budget, interests, style, group) out of free text.
 * Every method returns null / an empty list when the text doesn't mention that detail,
 * so callers can fall back to the user's saved preferences.
 */
public final class TripRequestParser {

    private TripRequestParser() {}

    private static final Map<String, Integer> NUMBER_WORDS = Map.of(
            "one", 1, "two", 2, "three", 3, "four", 4, "five", 5,
            "six", 6, "seven", 7, "eight", 8, "nine", 9, "ten", 10);

    private static final Pattern DAYS = Pattern.compile(
            "\\b(\\d{1,3}|one|two|three|four|five|six|seven|eight|nine|ten)\\s*-?\\s*(?:full\\s+)?(?:days?|nights?)\\b");

    private static final String CURRENCY = "(?:₹|rs\\.?|inr|rupees)";
    private static final Pattern BUDGET_PREFIXED = Pattern.compile(
            "(?:" + CURRENCY + "|\\b(?:under|below|within|less than|up\\s?to|max(?:imum)?|around|budget)\\b(?:\\s+(?:of|is|around|about))?)"
                    + "\\s*" + CURRENCY + "?\\s*(\\d+(?:\\.\\d+)?)\\s*(k\\b|lakhs?\\b)?");
    private static final Pattern BUDGET_SUFFIXED = Pattern.compile(
            "\\b(\\d+(?:\\.\\d+)?)\\s*(k\\b|lakhs?\\b)?\\s*(?:" + CURRENCY + "|budget\\b|/-)");
    private static final Pattern PER_DAY = Pattern.compile("(?:\\bper|/|\\ba|\\beach)\\s*day\\b|\\bdaily\\b");

    private static final Map<String, List<String>> INTERESTS = new LinkedHashMap<>();
    static {
        INTERESTS.put("Heritage", List.of("heritage", "histor(?:y|ic|ical)", "forts?", "palaces?", "museums?", "temples?", "monuments?", "culture"));
        INTERESTS.put("Food", List.of("food", "foodie", "eat", "eating", "restaurants?", "street food"));
        INTERESTS.put("Cafes", List.of("caf[eé]s?", "coffee", "chai"));
        INTERESTS.put("Shopping", List.of("shopping", "shop", "markets?", "baza+rs?", "bazars?"));
        INTERESTS.put("Hidden Gems", List.of("hidden gems?", "offbeat", "off-beat", "lesser[- ]known"));
        INTERESTS.put("Photography", List.of("photo(?:s|graphy)?", "photogenic", "instagram"));
        INTERESTS.put("Nightlife", List.of("nightlife", "bars?", "pubs?", "party", "clubs?"));
    }

    public static boolean has(String text, String regex) {
        return Pattern.compile("\\b(?:" + regex + ")\\b").matcher(text).find();
    }

    public static Integer days(String lower) {
        Matcher m = DAYS.matcher(lower);
        if (m.find()) {
            String n = m.group(1);
            int days = NUMBER_WORDS.containsKey(n) ? NUMBER_WORDS.get(n) : Integer.parseInt(n);
            return days > 0 ? days : null;
        }
        return has(lower, "weekend") ? 2 : null;
    }

    /** Total budget for the trip. A per-day figure is multiplied by {@code days}. */
    public static BigDecimal budget(String lower, int days) {
        String text = lower.replaceAll("(?<=\\d),(?=\\d)", "");
        BigDecimal amount = amount(BUDGET_PREFIXED.matcher(text));
        if (amount == null) amount = amount(BUDGET_SUFFIXED.matcher(text));
        if (amount == null) return null;
        return PER_DAY.matcher(text).find() ? amount.multiply(BigDecimal.valueOf(days)) : amount;
    }

    private static BigDecimal amount(Matcher m) {
        while (m.find()) {
            BigDecimal value = new BigDecimal(m.group(1));
            String unit = m.group(2);
            if (unit != null) {
                value = value.multiply(BigDecimal.valueOf(unit.startsWith("k") ? 1_000 : 100_000));
            }
            // Ignore small numbers such as "within 2 hours"
            if (value.compareTo(BigDecimal.valueOf(100)) >= 0) {
                return new BigDecimal(value.stripTrailingZeros().toPlainString());
            }
        }
        return null;
    }

    public static List<String> interests(String lower) {
        List<String> found = new ArrayList<>();
        INTERESTS.forEach((interest, words) -> {
            if (has(lower, String.join("|", words))) found.add(interest);
        });
        if (found.contains("Food") && !found.contains("Cafes")) found.add("Cafes");
        return found;
    }

    /** Planner style, or null when the message doesn't ask for one. */
    public static String style(String lower) {
        if (has(lower, "cheap|cheaper|cheapest|low[- ]cost|budget[- ]friendly|save money|on a budget|lower budget|backpack(?:er|ing)")) return "budget";
        if (has(lower, "premium|luxury|luxurious|royal|upscale")) return "premium";
        if (has(lower, "relax|relaxed|relaxing|slow|slower|leisurely|less travel|travel time|travel distances?")) return "relaxed";
        if (has(lower, "fast[- ]paced|packed|more places")) return "fast-paced";
        return null;
    }

    public static String group(String lower) {
        if (has(lower, "family|families|kids?|kid-friendly|child|children|parents")) return "family";
        if (has(lower, "couple|romantic|honeymoon|wife|husband|girlfriend|boyfriend")) return "couple";
        if (has(lower, "solo|alone|by myself")) return "solo";
        if (has(lower, "friends?")) return "friends";
        return null;
    }
}
