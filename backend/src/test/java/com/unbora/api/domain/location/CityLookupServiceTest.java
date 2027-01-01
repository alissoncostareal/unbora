package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CityLookupServiceTest {

    @Test
    void readsPhotonCitiesWithLatitudeAndLongitudeInTheRightOrder() throws Exception {
        var found = CityLookupService.parse(new ObjectMapper().readTree("""
                {"features":[{"geometry":{"coordinates":[-9.14,38.72]},
                  "properties":{"name":"Lisboa","country":"Portugal"}}]}"""));

        assertEquals(1, found.size());
        assertEquals("Lisboa, Portugal", found.get(0).label());
        assertEquals(38.72, found.get(0).latitude());
        assertEquals(-9.14, found.get(0).longitude());
    }

    @Test
    void namesInAnotherScriptBecomeEnglishAndTheOthersStay() {
        var tbilisi = new CitySuggestion("თბილისი", "", "საქართველო", "თბილისი, საქართველო", 41.69, 44.8);
        var lisboa = new CitySuggestion("Lisboa", "", "Portugal", "Lisboa, Portugal", 38.72, -9.14);
        var english = java.util.List.of(
                new CitySuggestion("Lisbon", "", "Portugal", "Lisbon, Portugal", 38.72, -9.14),
                new CitySuggestion("Tbilisi", "", "Georgia", "Tbilisi, Georgia", 41.69, 44.8));

        var found = CityLookupService.withLatinNames(java.util.List.of(tbilisi, lisboa), english);

        assertEquals(java.util.List.of("Tbilisi", "Lisboa"), found.stream().map(CitySuggestion::city).toList());
    }
}
