package com.unbora.catalog;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OvertureTest {

    private static Place place(String id, String name, double lat, String website, String social) {
        return new Place(id, "Fortaleza", name, "bar", null, "Fortaleza", lat, -38.5, null, website, null, null, null, social, null);
    }

    @Test
    void tileIdsFollowTheHilbertCurve() {
        // valores da especificacao do PMTiles
        assertEquals(0, PmTiles.tileId(0, 0, 0));
        assertEquals(List.of(1L, 2L, 3L, 4L), List.of(PmTiles.tileId(1, 0, 0), PmTiles.tileId(1, 0, 1), PmTiles.tileId(1, 1, 1), PmTiles.tileId(1, 1, 0)));
        assertEquals(5, PmTiles.tileId(2, 0, 0));
        assertEquals(19078479, PmTiles.tileId(12, 3423, 1763));
    }

    @Test
    void readsTheDirectoryAndFindsTheEntry() throws Exception {
        // dois itens: ids 5 e 47; repeticoes 1 e 1; tamanhos 10 e 200; o segundo logo depois do primeiro
        byte[] raw = {2, 5, 42, 1, 1, 10, (byte) 200, 1, 1, 0};
        ByteArrayOutputStream zipped = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(zipped)) {
            out.write(raw);
        }
        PmTiles.Entry[] entries = PmTiles.directory(zipped.toByteArray());
        assertEquals(new PmTiles.Entry(47, 10, 200, 1), entries[1]);
        assertNull(PmTiles.find(entries, 4));
        assertEquals(5, PmTiles.find(entries, 46).id());
    }

    private static byte[] field(int number, byte[] body) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(number << 3 | 2);
        out.write(body.length);
        out.writeBytes(body);
        return out.toByteArray();
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.writeBytes(part);
        return out.toByteArray();
    }

    private static byte[] utf(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void readsPointsFromAMapTile() {
        // ponto em 2048,2048 de um quadrado de 4096: o meio do mapa no nivel 0
        byte[] point = {9, (byte) 0x80, 32, (byte) 0x80, 32};
        byte[] tile = field(3, join(field(1, utf("place")), field(2, join(field(2, new byte[]{0, 0}), field(4, point))),
                field(3, utf("@name")), field(4, field(1, utf("Café")))));
        MapPoints.Point found = MapPoints.read(tile, "place", 0, 0, 0).getFirst();
        assertEquals("Café", found.tags().get("@name"));
        assertEquals(0, found.lat(), 1e-9);
        assertEquals(0, found.lng(), 1e-9);
        assertTrue(MapPoints.read(tile, "outra", 0, 0, 0).isEmpty());
    }

    @Test
    void sameplaceBecomesOneAndKeepsWhatWeHad() {
        List<Place> ours = List.of(place("osm-node-1", "Bar do Ze", -3.7300, null, null), place("osm-node-2", "Com Site", -3.7400, "https://a.com", "https://instagram.com/a"));
        var merge = OvertureImporter.merge(ours, List.of(
                place("ovt-1", "Bar do Zé", -3.7305, "https://ze.com", "https://instagram.com/ze"),
                place("ovt-2", "Com Site", -3.7400, "https://b.com", null),
                place("ovt-3", "Novo", -3.7300, null, null),
                place("ovt-4", "Novo", -3.7301, null, null),
                place("ovt-5", "Bar do Ze", -3.7600, null, null)), "Fortaleza");
        assertEquals(List.of("ovt-3", "ovt-5"), merge.added().stream().map(Place::id).toList());
        assertEquals(1, merge.linked().size());
        assertEquals("osm-node-1", merge.linked().getFirst().id());
        assertEquals("https://ze.com", merge.linked().getFirst().website());
    }

    @Test
    void neighbourIsNotTheSamePlace() {
        assertTrue(PlaceNames.same("Coco Bambu", "Coco Bambu Beira Mar", "Fortaleza"));
        assertTrue(PlaceNames.same("鮨さいとう", "鮨さいとう", "東京"));
        assertFalse(PlaceNames.same("Central", "Farmácia Central", "Natal"));
        assertFalse(PlaceNames.same("Restaurante", "Bar", "Natal"));
    }

    @Test
    void instagramComesFirstAndOnlyRealAddressesPass() {
        assertEquals(Optional.of("https://www.instagram.com/bar"),
                Overture.social(List.of("https://www.facebook.com/123", "http://www.instagram.com/bar")));
        assertEquals(Optional.empty(), Overture.social(List.of("https://instagram.com.golpe.com/bar", "javascript:alert(1)")));
    }
}
