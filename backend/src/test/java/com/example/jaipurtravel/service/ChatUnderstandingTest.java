package com.example.jaipurtravel.service;

import com.example.jaipurtravel.entity.BusRoute;
import com.example.jaipurtravel.entity.BusStop;
import com.example.jaipurtravel.entity.MessageType;
import com.example.jaipurtravel.entity.Place;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Covers how the chat reads a message: intent, trip details, place names and bus stops. */
class ChatUnderstandingTest {

    private final PlaceMatcher matcher = new PlaceMatcher();
    private final IntentResolverService intents = new IntentResolverService();
    private final ChatRouteFinder finder = new ChatRouteFinder(matcher);

    private final List<Place> places = List.of(
            place("amber-fort", "Amber Fort"), place("hawa-mahal", "Hawa Mahal"),
            place("city-palace", "City Palace"), place("nahargarh-fort", "Nahargarh Fort"));

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Best hotels in Jaipur                          | HOTEL_INFO",
            "What's the weather like today?                 | WEATHER_INFO",
            "Tell me about Hawa Mahal                       | PLACE_INFO",
            "I want to visit Hawa Mahal                     | PLACE_INFO",
            "What is the entry fee of Amber Fort?           | PLACE_INFO",
            "Show me the johari bazaar                      | PLACE_INFO",
            "How to get from Amber Fort to City Palace?     | ROUTE_INFO",
            "Amber Fort to City Palace                      | ROUTE_INFO",
            "Best street food near Hawa Mahal?              | FOOD_INFO",
            "Best cafes in Jaipur under ₹300                | FOOD_INFO",
            "Plan my 2-day Jaipur trip under ₹3,000         | ITINERARY_INFO",
            "Family Jaipur trip for 3 days                  | ITINERARY_INFO",
            "Two days in Jaipur, great food, under ₹3,000   | ITINERARY_INFO",
            "Make this itinerary cheaper                    | ITINERARY_INFO",
            "Plan my trip                                   | ITINERARY_INFO",
            "Plan a 2-day trip using my trip preferences    | ITINERARY_INFO",
            "Show my saved trips                            | TRIP_INFO",
            "What should I pack?                            | GENERAL_CHAT"})
    void detectsIntent(String message, MessageType expected) {
        assertThat(intents.resolveIntent(message, matcher.find(message, places).isPresent())).isEqualTo(expected);
    }

    @Test
    void readsDaysAndBudget() {
        assertThat(TripRequestParser.days("plan a 3-day trip")).isEqualTo(3);
        assertThat(TripRequestParser.days("two days in jaipur")).isEqualTo(2);
        assertThat(TripRequestParser.days("romantic weekend")).isEqualTo(2);
        assertThat(TripRequestParser.days("plan a trip")).isNull();

        assertThat(TripRequestParser.budget("under ₹3,000", 2)).isEqualByComparingTo(new BigDecimal("3000"));
        assertThat(TripRequestParser.budget("budget of 5k", 2)).isEqualByComparingTo(new BigDecimal("5000"));
        assertThat(TripRequestParser.budget("₹2000 per day", 3)).isEqualByComparingTo(new BigDecimal("6000"));
        assertThat(TripRequestParser.budget("plan 3 days within 2 hours of jaipur", 3)).isNull();
    }

    @Test
    void findsPlacesByAliasAndTypo() {
        assertThat(matcher.find("is amer worth it", places)).map(Place::getSlug).contains("amber-fort");
        assertThat(matcher.find("tell me about hawa mehal", places)).map(Place::getSlug).contains("hawa-mahal");
        assertThat(matcher.find("best cafes in jaipur", places)).isEmpty();
    }

    @Test
    void findsBusesInBothDirectionsAndWithOneChange() {
        List<BusRoute> routes = List.of(
                route(1, "AC 1", "Sanganer", "Ajmeri Gate", "Badi Chopar", "Amber Fort"),
                route(2, "6A", "Ajmeri Gate", "Malviya Nagar", "Jaipur Airport"));

        String palace = finder.resolve("city palace", places, routes).stop();
        assertThat(palace).isEqualTo("Badi Chopar");
        assertThat(finder.find("Amber Fort", palace, routes)).singleElement()
                .satisfies(j -> assertThat(j.legs()).hasSize(1));

        String airport = finder.resolve("airport", places, routes).stop();
        assertThat(finder.find(airport, palace, routes)).singleElement()
                .satisfies(j -> assertThat(j.legs()).extracting(ChatRouteFinder.Leg::to)
                        .containsExactly("Ajmeri Gate", "Badi Chopar"));
        assertThat(finder.resolve("badi chaupar", places, routes).stop()).isEqualTo("Badi Chopar");
    }

    private static Place place(String slug, String name) {
        return Place.builder().slug(slug).name(name).build();
    }

    private static BusRoute route(long id, String no, String... stops) {
        BusRoute route = new BusRoute();
        route.setId(id);
        route.setRouteNo(no);
        List<BusStop> list = new ArrayList<>();
        for (int i = 0; i < stops.length; i++) {
            list.add(BusStop.builder().route(route).stopName(stops[i]).stopOrder(i + 1).build());
        }
        route.setStops(list);
        return route;
    }
}
