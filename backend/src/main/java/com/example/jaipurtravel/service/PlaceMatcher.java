package com.example.jaipurtravel.service;

import com.example.jaipurtravel.entity.Place;
import org.springframework.stereotype.Component;

import java.util.*;

/** Finds which known place a message mentions, allowing for aliases and small typos. */
@Component
public class PlaceMatcher {

    private static final Map<String, List<String>> ALIASES = Map.ofEntries(
            Map.entry("amber-fort", List.of("amer fort", "amber palace", "amer palace", "amber", "amer")),
            Map.entry("hawa-mahal", List.of("hawamahal", "palace of winds")),
            Map.entry("nahargarh-fort", List.of("nahargarh")),
            Map.entry("panna-meena-kund", List.of("panna meena", "panna meena kund")),
            Map.entry("lassiwala", List.of("lassi wala")),
            Map.entry("anokhi-cafe", List.of("anokhi")),
            Map.entry("johari-bazaar", List.of("johari bazar", "johari market", "johri bazaar", "johri bazar")),
            Map.entry("tapri-central", List.of("tapri")),
            Map.entry("bapu-bazaar", List.of("bapu bazar", "bapu market")),
            Map.entry("albert-hall", List.of("albert hall")),
            Map.entry("bar-palladio", List.of("palladio")),
            Map.entry("shikaar-bagh", List.of("shikar bagh")),
            Map.entry("townsend", List.of("townsend")));

    /** The place mentioned in the text; the most specific (longest) name wins. */
    public Optional<Place> find(String text, List<Place> places) {
        String padded = " " + normalize(text) + " ";
        Place best = null;
        int bestLength = 0;
        for (Place place : places) {
            for (String name : namesOf(place)) {
                if (name.length() > bestLength && padded.contains(" " + name + " ")) {
                    best = place;
                    bestLength = name.length();
                }
            }
        }
        return best != null ? Optional.of(best) : findWithTypo(padded.trim(), places);
    }

    private Optional<Place> findWithTypo(String text, List<Place> places) {
        String[] words = text.split(" ");
        for (Place place : places) {
            for (String name : namesOf(place)) {
                if (name.length() < 7) continue;
                int size = name.split(" ").length;
                for (int i = 0; i + size <= words.length; i++) {
                    String window = String.join(" ", Arrays.copyOfRange(words, i, i + size));
                    if (isTypoOf(window, name)) return Optional.of(place);
                }
            }
        }
        return Optional.empty();
    }

    private List<String> namesOf(Place place) {
        List<String> names = new ArrayList<>(ALIASES.getOrDefault(place.getSlug(), List.of()));
        names.add(normalize(place.getName()));
        return names;
    }

    static boolean isTypoOf(String a, String b) {
        int allowed = b.length() >= 9 ? 2 : 1;
        return Math.abs(a.length() - b.length()) <= allowed && distance(a, b) <= allowed;
    }

    private static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1], prev[j]) + 1, prev[j - 1] + cost);
            }
            prev = cur;
        }
        return prev[b.length()];
    }

    static String normalize(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
    }
}
