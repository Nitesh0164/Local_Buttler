package com.example.jaipurtravel.service;

import com.example.jaipurtravel.entity.BusRoute;
import com.example.jaipurtravel.entity.BusStop;
import com.example.jaipurtravel.entity.Place;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Bus lookup for the chat: understands landmarks ("City Palace") as well as stop names,
 * merges the spelling variants in the route data, and treats routes as running both ways.
 */
@Component
@RequiredArgsConstructor
public class ChatRouteFinder {

    private final PlaceMatcher placeMatcher;

    /** Nearest bus stop for places that aren't stops themselves. */
    private static final Map<String, String> STOP_FOR_PLACE = Map.ofEntries(
            Map.entry("amber-fort", "Amber Fort"),
            Map.entry("panna-meena-kund", "Amber Fort"),
            Map.entry("city-palace", "Badi Chopar"),
            Map.entry("hawa-mahal", "Badi Chopar"),
            Map.entry("jantar-mantar", "Badi Chopar"),
            Map.entry("johari-bazaar", "Badi Chopar"),
            Map.entry("bapu-bazaar", "Sanganeri Gate"),
            Map.entry("albert-hall", "Ajmeri Gate"),
            Map.entry("lassiwala", "Ajmeri Gate"),
            Map.entry("bar-palladio", "Rambag"),
            Map.entry("shikaar-bagh", "Rambag"));

    /** One end of a journey. {@code stop} is null when no known bus stop serves it. */
    public record Endpoint(String label, Place place, String stop) {}

    public record Leg(BusRoute route, String from, String to, int stops) {}

    public record Journey(List<Leg> legs) {
        public int totalStops() {
            return legs.stream().mapToInt(Leg::stops).sum();
        }
    }

    public Endpoint resolve(String text, List<Place> places, List<BusRoute> routes) {
        String stop = findStop(text, routes);
        if (stop != null && canonical(stop).equals(canonical(text))) return new Endpoint(stop, null, stop);

        Place place = placeMatcher.find(text, places).orElse(null);
        if (place != null) return new Endpoint(place.getName(), place, STOP_FOR_PLACE.get(place.getSlug()));
        return new Endpoint(stop != null ? stop : text.trim(), null, stop);
    }

    /** Best journeys first: direct buses, otherwise options with one change. */
    public List<Journey> find(String fromStop, String toStop, List<BusRoute> routes) {
        List<Journey> direct = new ArrayList<>();
        for (BusRoute route : routes) {
            Leg leg = leg(route, fromStop, toStop);
            if (leg != null) direct.add(new Journey(List.of(leg)));
        }
        if (!direct.isEmpty()) return best(direct);

        List<Journey> oneChange = new ArrayList<>();
        for (BusRoute first : routes) {
            if (indexOf(first, fromStop) < 0) continue;
            for (BusRoute second : routes) {
                if (first == second || indexOf(second, toStop) < 0) continue;
                Journey shortest = null;
                for (BusStop change : first.getStops()) {
                    Leg a = leg(first, fromStop, change.getStopName());
                    Leg b = leg(second, change.getStopName(), toStop);
                    if (a == null || b == null) continue;
                    Journey candidate = new Journey(List.of(a, b));
                    if (shortest == null || candidate.totalStops() < shortest.totalStops()) shortest = candidate;
                }
                if (shortest != null) oneChange.add(shortest);
            }
        }
        return best(oneChange);
    }

    public List<BusRoute> serving(String stop, List<BusRoute> routes) {
        return routes.stream().filter(r -> indexOf(r, stop) >= 0).toList();
    }

    private List<Journey> best(List<Journey> journeys) {
        return journeys.stream().sorted(Comparator.comparingInt(Journey::totalStops)).limit(3).toList();
    }

    private Leg leg(BusRoute route, String from, String to) {
        int a = indexOf(route, from);
        int b = indexOf(route, to);
        if (a < 0 || b < 0 || a == b) return null;
        return new Leg(route, route.getStops().get(a).getStopName(), route.getStops().get(b).getStopName(), Math.abs(a - b));
    }

    private int indexOf(BusRoute route, String stop) {
        String wanted = canonical(stop);
        List<BusStop> stops = route.getStops();
        for (int i = 0; i < stops.size(); i++) {
            if (canonical(stops.get(i).getStopName()).equals(wanted)) return i;
        }
        return -1;
    }

    private String findStop(String text, List<BusRoute> routes) {
        String wanted = canonical(text);
        if (wanted.length() < 3) return null;
        Map<String, String> stops = new LinkedHashMap<>();
        routes.forEach(r -> r.getStops().forEach(s -> stops.putIfAbsent(canonical(s.getStopName()), s.getStopName())));

        if (stops.containsKey(wanted)) return stops.get(wanted);
        String padded = " " + wanted + " ";
        Optional<String> partial = stops.keySet().stream()
                .filter(s -> padded.contains(" " + s + " ") || (" " + s + " ").contains(padded))
                .max(Comparator.comparingInt(String::length));
        if (partial.isPresent()) return stops.get(partial.get());
        return stops.keySet().stream()
                .filter(s -> s.length() >= 7 && PlaceMatcher.isTypoOf(wanted, s))
                .findFirst().map(stops::get).orElse(null);
    }

    public static boolean sameStop(String a, String b) {
        return canonical(a).equals(canonical(b));
    }

    /** Folds the different spellings used for the same stop into one form. */
    static String canonical(String stop) {
        return PlaceMatcher.normalize(stop)
                .replaceAll("\\b(?:chopad|chaupar|choupad|choupar|chaupad|chopra)\\b", "chopar")
                .replaceAll("\\bchandpol\\b", "chandpole")
                .replaceAll("\\bpuliya\\b", "pulia")
                .replaceAll("\\bfatak\\b", "phatak")
                .replaceAll("\\bjhotwada\\b", "jhotwara")
                .replaceAll("\\bmode\\b", "mod")
                .replaceAll("\\bramgad\\b", "ramgarh")
                .replaceAll("\\brambagh\\b", "rambag")
                .replaceAll("\\btp nagar\\b", "transport nagar")
                .replaceAll("\\bsanganer thana\\b", "sanganer police station")
                .replaceAll("\\bgalta gate\\b", "galtagate")
                .replaceAll("^(?:jaipur )?(?:junction|railway junction|station)$", "railway station");
    }
}
