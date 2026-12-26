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
}
