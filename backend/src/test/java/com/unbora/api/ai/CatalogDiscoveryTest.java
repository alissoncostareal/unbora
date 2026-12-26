package com.unbora.api.ai;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogDiscoveryTest {

    @Test
    void readsFromCatalogWithoutGoogleKeyAndInventsNoRating() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/places/search", exchange -> {
            byte[] body = """
                    [{"id":"osm-node-1","name":"Café Ilha","type":"cafe","address":"Rua A - Fortaleza",
                      "latitude":-3.71,"longitude":-38.51}]""".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("X-Catalog-Coverage", "ready");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            GooglePlacesDiscoveryService service = new GooglePlacesDiscoveryService("");
            service.setCatalogUrl("http://127.0.0.1:" + server.getAddress().getPort());

            assertTrue(service.isConfigured());
            var found = service.searchPlaces("cafeterias", -3.73, -38.52, 10.0, "Fortaleza", "Brasil", 5);

            assertEquals(1, found.size());
            assertEquals("Café Ilha", found.get(0).displayName());
            assertNull(found.get(0).rating());
            assertNull(found.get(0).photoUrl());
        } finally {
            server.stop(0);
        }
    }
}
