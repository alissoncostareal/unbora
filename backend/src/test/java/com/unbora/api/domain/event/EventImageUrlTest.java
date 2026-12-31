package com.unbora.api.domain.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unbora.api.ai.ImageEnrichmentService;
import com.unbora.api.ai.PlacePhotoLinkService;
import com.unbora.api.domain.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class EventImageUrlTest {

    private static final String GOOGLE =
            "https://places.googleapis.com/v1/places/abc/photos/def/media?maxHeightPx=720&key=segredo";

    private EventRepository events;
    private ImageEnrichmentService images;
    private PlacePhotoLinkService links;
    private EventsService service;

    @BeforeEach
    void setUp() {
        events = Mockito.mock(EventRepository.class);
        images = Mockito.mock(ImageEnrichmentService.class);
        links = new PlacePhotoLinkService("", null);
        service = new EventsService(events, Mockito.mock(UserRepository.class), images, links);
    }

    private String publicImage(String saved) {
        Event event = new Event();
        event.setId("e1");
        event.setTitle("Feira");
        event.setImageUrl(saved);
        event.setStatus(Event.STATUS_APPROVED);
        event.setActive(true);
        when(events.findAllByOrderByStartsAtDesc()).thenReturn(List.of(event));
        return service.list(null, null, true, null).get(0).imageUrl();
    }

    @Test
    void savedGoogleUrlLeavesAsProxyLink() throws Exception {
        String url = publicImage(GOOGLE);

        assertTrue(url.startsWith("/api/media/p/"), url);
        assertEquals(GOOGLE, links.resolve(url.substring("/api/media/p/".length())));
        String json = new ObjectMapper().writeValueAsString(service.list(null, null, true, null));
        assertFalse(json.contains("places.googleapis.com"));
        assertFalse(json.contains("segredo"));
    }

    @Test
    void enrichedGoogleUrlLeavesAsProxyLink() {
        when(images.fetchEventImage(any(), any(), any(), any(), any(), any())).thenReturn(GOOGLE);

        assertTrue(publicImage("").startsWith("/api/media/p/"));
    }

    @Test
    void merchantFeedAlsoUsesProxyLink() {
        Event event = new Event();
        event.setTitle("Feira");
        event.setImageUrl(GOOGLE);
        when(events.findByMerchantIdOrderByStartsAtDesc("m1")).thenReturn(List.of(event));

        assertTrue(service.listByMerchant("m1").get(0).imageUrl().startsWith("/api/media/p/"));
    }

    @Test
    void hostsOutsideTheProxyAndProxyLinksStayAsTheyAre() {
        assertEquals("https://scontent.cdninstagram.com/a.jpg", publicImage("https://scontent.cdninstagram.com/a.jpg"));
        assertEquals("/api/media/p/abc123", publicImage("/api/media/p/abc123"));
    }
}
