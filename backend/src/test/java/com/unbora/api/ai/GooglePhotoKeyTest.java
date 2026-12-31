package com.unbora.api.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GooglePhotoKeyTest {

    private static final String SAVED = "https://places.googleapis.com/v1/p/media?maxWidthPx=960&key=antiga";

    @Test
    void savedUrlUsesTheCurrentKey() {
        assertEquals("https://places.googleapis.com/v1/p/media?maxWidthPx=960&key=nova",
                new GooglePlacesDiscoveryService("nova").withCurrentKey(SAVED));
    }

    @Test
    void withoutConfiguredKeyTheUrlStays() {
        assertEquals(SAVED, new GooglePlacesDiscoveryService("").withCurrentKey(SAVED));
    }
}
