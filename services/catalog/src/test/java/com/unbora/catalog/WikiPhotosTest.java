package com.unbora.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WikiPhotosTest {

    private static JsonNode json(String text) throws IOException {
        return new ObjectMapper().readTree(text);
    }

    @Test
    void readsThePreferredImageAndFollowsRedirects() throws Exception {
        var body = json("""
                {"entities":{
                 "Q1":{"claims":{"P18":[{"rank":"normal","mainsnak":{"datavalue":{"value":"Velha.jpg"}}},
                                        {"rank":"preferred","mainsnak":{"datavalue":{"value":"Nova_foto.jpg"}}}]}},
                 "Q9":{"redirects":{"from":"Q2","to":"Q9"},"claims":{"P18":[{"rank":"normal","mainsnak":{"datavalue":{"value":"B.jpg"}}}]}},
                 "Q3":{"missing":""}}}""");
        assertEquals(Map.of("Q1", "Nova foto.jpg", "Q2", "B.jpg"), WikiPhotos.files(body));
    }

    private static String page(String title, String mime, int width, int height, String license) {
        return """
                {"title":"File:%s","imageinfo":[{"mime":"%s","width":%d,"height":%d,"thumburl":"https://w.org/a.jpg","descriptionurl":"https://w.org/p",
                 "extmetadata":{"Artist":{"value":"<a href='x'>Ana &amp; Bia</a>"},"LicenseShortName":{"value":"%s"}}}]}"""
                .formatted(title, mime, width, height, license);
    }

    @Test
    void keepsOnlyPhotosThatCanBeCredited() throws Exception {
        var found = WikiPhotos.photos(json("{\"query\":{\"pages\":{\"1\":" + page("Boa.jpg", "image/jpeg", 2000, 1500, "CC BY-SA 4.0")
                + ",\"2\":" + page("Brasao.svg", "image/svg+xml", 2000, 1500, "CC0")
                + ",\"3\":" + page("Sem licenca.jpg", "image/jpeg", 2000, 1500, "")
                + ",\"4\":" + page("Faixa.jpg", "image/jpeg", 9000, 1500, "CC0") + "}}}"));
        assertEquals(Map.of("Boa.jpg", new Photo("https://w.org/a.jpg", "Ana & Bia, CC BY-SA 4.0, Wikimedia Commons", "https://w.org/p")), found);
    }

    @Test
    void apiErrorIsNotTheSameAsNoPhoto() {
        assertThrows(IOException.class, () -> WikiPhotos.files(json("{\"error\":{\"code\":\"maxlag\"}}")));
        assertThrows(IOException.class, () -> WikiPhotos.photos(json("{\"error\":{\"code\":\"maxlag\"}}")));
    }

    @Test
    void barsAndRestaurantsNeverUseWikimedia() {
        assertTrue(WikiPhotos.OWN_SITE_ONLY.containsAll(java.util.List.of("bar", "restaurant", "cafe", "night_club")));
    }
}
