package com.unbora.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogTest {

    private static Place place(String name, String type, String cuisine, double lat) {
        return new Place(name, "Fortaleza", name, type, cuisine, "Fortaleza", lat, -38.5, null, null, null, null, null, null, null);
    }

    private static List<String> names(List<Place> places) {
        return places.stream().map(Place::name).toList();
    }

    private final List<Place> places = List.of(
            place("Bar do Ze", "bar", null, -3.73),
            place("Cafe Longe", "cafe", null, -3.90),
            place("Cafe Perto", "cafe", null, -3.73),
            place("Cantina", "restaurant", "pizza", -3.73));

    @Test
    void mapsOverpassAndSkipsWhatHasNoNameOrType() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"elements":[
                 {"type":"node","id":1,"lat":-3.7,"lon":-38.5,"tags":{"name":"Santa","amenity":"pub","addr:street":"Rua A","addr:housenumber":"10"}},
                 {"type":"way","id":2,"center":{"lat":-3.8,"lon":-38.4},"tags":{"name":"Parque","leisure":"park"}},
                 {"type":"node","id":3,"lat":-3.7,"lon":-38.5,"tags":{"amenity":"cafe"}},
                 {"type":"node","id":4,"lat":-3.7,"lon":-38.5,"tags":{"name":"Banco","amenity":"bank"}}
                ]}""");

        var mapped = OsmMapper.map(json, "Fortaleza");

        assertEquals(List.of("Santa", "Parque"), names(mapped));
        assertEquals("bar", mapped.get(0).type());
        assertEquals("Rua A, 10 - Fortaleza", mapped.get(0).address());
        assertEquals("osm-way-2", mapped.get(1).id());
        assertNull(mapped.get(1).openingHours());
    }

    @Test
    void keepsWikidataAndContactWebsite() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"elements":[
                 {"type":"way","id":1,"lat":-3.7,"lon":-38.5,"tags":{"name":"Museu","tourism":"museum","wikidata":"Q42;Q43","contact:website":"https://museu.org"}},
                 {"type":"way","id":2,"lat":-3.7,"lon":-38.5,"tags":{"name":"Outro","tourism":"museum","wikidata":"x|Q1"}}
                ]}""");

        var mapped = OsmMapper.map(json, "Recife");

        assertEquals("Q42", mapped.get(0).wikidata());
        assertEquals("https://museu.org", mapped.get(0).website());
        assertNull(mapped.get(1).wikidata());
        assertFalse(new ObjectMapper().writeValueAsString(mapped.get(0)).contains("wikidata"));
    }

    @Test
    void placeWithPhotoComesBeforeItsEqual() {
        Place plain = place("A sem foto", "bar", null, -3.73);
        Place pictured = new Place("b", "Fortaleza", "B com foto", "bar", null, "Fortaleza", -3.73, -38.5, null, null,
                "https://bar.com/a.jpg", null, null, null, null);
        assertEquals(List.of("B com foto", "A sem foto"), names(Ranker.rank(List.of(plain, pictured), "", -3.73, -38.5, null, 10)));
    }

    @Test
    void returnsOnlyTheAskedCategoryNearestFirst() {
        var found = Ranker.rank(places, "melhores cafeterias em Fortaleza", -3.73, -38.5, null, 10);
        assertEquals(List.of("Cafe Perto", "Cafe Longe"), names(found));
    }

    @Test
    void nearbyPointsShareOneImportAnywhereInTheWorld() {
        assertEquals(new Region(35.6812, 139.7671).cell(), new Region(35.6899, 139.7702).cell());
        assertEquals("-3.7,-38.5", new Region(-3.7319, -38.5267).cell());
    }

    @Test
    void rejectsCoordinatesOutsideTheGlobe() {
        assertThrows(IllegalArgumentException.class, () -> new Region(91, 0));
    }

    @Test
    void cityAndCountryAreNotSearchTerms() {
        assertEquals("cafes em  ,  ", CatalogController.withoutPlaceNames("cafes em Lisboa, Portugal", "lisboa", "Portugal"));
    }

    @Test
    void radiusDropsFarPlaces() {
        var found = Ranker.rank(places, "cafe", -3.73, -38.5, 5.0, 10);
        assertEquals(List.of("Cafe Perto"), names(found));
    }

    @Test
    void cuisineInTheQueryFindsThePlace() {
        assertEquals(List.of("Cantina"), names(Ranker.rank(places, "pizza", null, null, null, 10)));
    }

    @Test
    void cheapDoesNotMeanBar() {
        var found = Ranker.rank(places, "algo barato", null, null, null, 10);
        assertEquals(4, found.size());
    }

    /** Com um limite so, os restaurantes de Paris ocupavam os 8.000 lugares e sobrava um parque. */
    @Test
    void parksAndMuseumsDoNotCompeteWithRestaurantsForTheLimit() {
        String[] groups = OsmImporter.query(new Region(48.9, 2.4)).split("out center tags \\d+;");
        assertTrue(groups[0].contains("museum") && groups[0].contains("park") && !groups[0].contains("restaurant"));
        assertTrue(groups[1].contains("(around:6000,48.9000,2.4000)") && groups[1].contains("restaurant"));
        assertEquals(4, java.util.Arrays.stream(groups).filter(group -> group.contains("nwr")).count());
    }

    @Test
    void cellGivesBackItsCenter() {
        Region center = new Region(-3.7319, -38.5267).cellCenter();
        assertEquals(center, Region.ofCell(center.cell()));
    }
}
