package com.unbora.api.ai;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooglePhotoServiceTest {

    private static class MemoryStore extends GooglePhotoStore {
        final Map<String, Match> matches = new HashMap<>();
        final Map<String, Integer> used = new HashMap<>();

        MemoryStore() {
            super(null);
        }

        @Override
        public Optional<Match> match(String placeId) {
            return Optional.ofNullable(matches.get(placeId));
        }

        @Override
        public void saveMatch(String placeId, String googleId) {
            matches.put(placeId, new Match(googleId));
        }

        @Override
        public boolean hasBudget(String kind, int limit) {
            return used.getOrDefault(kind, 0) < limit;
        }

        @Override
        public boolean spend(String kind, int limit) {
            if (!hasBudget(kind, limit)) return false;
            used.merge(kind, 1, Integer::sum);
            return true;
        }
    }

    private final List<String> calls = Collections.synchronizedList(new ArrayList<>());
    private final MemoryStore store = new MemoryStore();
    private final GooglePlacesDiscoveryService places = new GooglePlacesDiscoveryService("chave");
    private HttpServer server;
    private String googleName = "Donut City Punta del Este - Cafe";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (path.startsWith("/v1/")) calls.add(path);
            String body = switch (path) {
                case "/places/osm-node-1" -> "{'id':'osm-node-1','name':'Donut City','city':'Punta del Este','latitude':-34.96,'longitude':-54.94,'photoUrl':null}";
                case "/places/osm-node-2" -> "{'id':'osm-node-2','name':'Com Foto','city':'X','latitude':1,'longitude':1,'photoUrl':'https://a/b.jpg'}";
                case "/v1/places:searchText" -> "{'places':[{'id':'G1','displayName':{'text':'" + googleName + "'}}]}";
                case "/v1/places/G1" -> "{'id':'G1','photos':[{'name':'places/G1/photos/P1','widthPx':900,'heightPx':600,"
                        + "'authorAttributions':[{'displayName':'Ana'}],'googleMapsUri':'https://www.google.com/maps/place/1'}]}";
                case "/v1/places/G1/photos/P1/media" -> "{'photoUri':'https://lh3.googleusercontent.com/p'}";
                default -> "{}";
            };
            byte[] bytes = body.replace('\'', '"').getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        places.setCatalogUrl(base());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private String base() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    private GooglePhotoService service(int limit) {
        return new GooglePhotoService(places, store, "chave", limit, base() + "v1/");
    }

    @Test
    void trazAFotoComCreditoEProcuraOLugarUmaVezSo() {
        GooglePhotoService service = service(10);
        assertEquals(new GooglePlacesDiscoveryService.PlacePhoto("https://lh3.googleusercontent.com/p", "Ana, Google Maps",
                "https://www.google.com/maps/place/1"), service.photo("osm-node-1").orElseThrow());
        assertTrue(service.photo("osm-node-1").isPresent());
        assertEquals(1, calls.stream().filter(path -> path.endsWith(":searchText")).count());
        assertEquals(2, store.used.get("photo"));
    }

    @Test
    void paraDeChamarOGoogleNoLimiteDoMes() {
        GooglePhotoService service = service(2);
        for (int i = 0; i < 2; i++) assertTrue(service.photo("osm-node-1").isPresent());
        calls.clear();
        assertTrue(service.photo("osm-node-1").isEmpty());
        assertEquals(List.of(), calls);
        assertTrue(service(0).photo("osm-node-1").isEmpty());
        assertEquals(List.of(), calls);
    }

    @Test
    void lugarVizinhoNaoEmprestaFoto() {
        googleName = "Farmacia Central";
        assertTrue(service(10).photo("osm-node-1").isEmpty());
        assertNull(store.matches.get("osm-node-1").googleId());
        assertFalse(store.used.containsKey("photo"));
    }

    @Test
    void quemTemFotoPropriaNaoGastaOLimite() {
        assertTrue(service(10).photo("osm-node-2").isEmpty());
        assertTrue(service(10).photo("../admin").isEmpty());
        assertEquals(List.of(), calls);
    }

    @Test
    void linkAntigoDoGoogleNaoGeraCobranca() {
        assertNull(places.resolveDirectPhotoUrl("https://places.googleapis.com/v1/places/A/photos/B/media?key=velha"));
    }

    @Test
    void comparaNomes() {
        assertTrue(GooglePhotoService.sameName("Restaurante do Zé", "Bar do Ze", "Natal"));
        assertTrue(GooglePhotoService.sameName("Coco Bambu", "Coco Bambu Beira Mar", "Fortaleza"));
        assertTrue(GooglePhotoService.sameName("Café Fortaleza", "Cafe Fortaleza", "Fortaleza"));
        assertTrue(GooglePhotoService.sameName("鮨さいとう", "鮨さいとう", "東京"));
        assertFalse(GooglePhotoService.sameName("Central", "Farmácia Central", "Natal"));
        assertFalse(GooglePhotoService.sameName("Restaurante", "Bar", "Natal"));
        assertFalse(GooglePhotoService.sameName("Coco Bambu", "Coco Verde", "Natal"));
    }
}
