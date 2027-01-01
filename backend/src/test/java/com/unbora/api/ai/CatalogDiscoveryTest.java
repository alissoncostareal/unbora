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

    @Test
    void photoComesOnlyForCatalogIdsAndOnlyOverHttps() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/places/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            byte[] body = (path.contains("node-1/") ? "{\"url\":\"https://bar.com/salao.jpg\",\"credit\":null,\"page\":null}" : "{\"url\":\"http://bar.com/a.jpg\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(path.contains("node-3/") ? 204 : 200, path.contains("node-3/") ? -1 : body.length);
            if (!path.contains("node-3/")) exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            GooglePlacesDiscoveryService service = new GooglePlacesDiscoveryService("");
            assertTrue(service.catalogPhoto("osm-node-1").isEmpty());
            service.setCatalogUrl("http://127.0.0.1:" + server.getAddress().getPort());

            assertEquals(new GooglePlacesDiscoveryService.PlacePhoto("https://bar.com/salao.jpg", null, null),
                    service.catalogPhoto("osm-node-1").orElseThrow());
            assertTrue(service.catalogPhoto("osm-node-2").isEmpty());
            assertTrue(service.catalogPhoto("osm-node-3").isEmpty());
            assertTrue(service.catalogPhoto("../admin").isEmpty());
        } finally {
            server.stop(0);
        }
    }
}
