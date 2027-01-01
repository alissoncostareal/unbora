package com.unbora.catalog;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SitePhotosTest {

    private static byte[] png(int width, int height, boolean colorful, int type) throws IOException {
        BufferedImage image = new BufferedImage(width, height, type);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, colorful ? new Color(x * 255 / width, y * 255 / height, (x + y) % 256).getRGB() : Color.ORANGE.getRGB());
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void keepsPhotosAndDropsLogos() throws Exception {
        assertTrue(PhotoCheck.isPhoto(png(800, 600, true, BufferedImage.TYPE_INT_RGB)));
        assertFalse(PhotoCheck.isPhoto(png(800, 600, false, BufferedImage.TYPE_INT_RGB)));
    }

    @Test
    void dropsSmallTransparentStretchedAndBrokenImages() throws Exception {
        assertFalse(PhotoCheck.isPhoto(png(200, 200, true, BufferedImage.TYPE_INT_RGB)));
        assertFalse(PhotoCheck.isPhoto(png(2000, 400, true, BufferedImage.TYPE_INT_RGB)));
        BufferedImage clear = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        assertFalse(PhotoCheck.looksLikePhoto(clear));
        assertFalse(PhotoCheck.isPhoto("nao e imagem".getBytes()));
    }

    @Test
    void readsWebp() {
        assertTrue(ImageIO.getImageReadersByFormatName("webp").hasNext());
    }

    @Test
    void sharedImageComesFirstAndLogosAreSkipped() {
        var html = Jsoup.parse("""
                <meta property="og:image" content="/capa.jpg">
                <img src="/logo.png"><img alt="Logo da casa" src="/a.jpg">
                <img src="data:image/gif;base64,AA" data-src="http://cdn.exemplo.com/salao.jpg">
                <img src="https://scontent.fbcdn.net/b.jpg"><img src="/iStock-997968670.jpg">""", "https://exemplo.com/");
        assertEquals(List.of("https://exemplo.com/capa.jpg", "https://cdn.exemplo.com/salao.jpg"), SitePhotos.candidates(html));
    }

    @Test
    void socialProfilesAreNotSites() {
        assertTrue(SitePhotos.isSocial(URI.create("https://www.instagram.com/bar")));
        assertTrue(SitePhotos.isSocial(URI.create("https://linktr.ee/bar")));
        assertFalse(SitePhotos.isSocial(URI.create("https://bardoinstagram.com.br")));
        assertEquals("https://bar.com.br", SitePhotos.address("bar.com.br; outro.com").toString());
    }

    @Test
    void internalAddressesAreRefused() throws Exception {
        for (String ip : List.of("127.0.0.1", "10.42.0.1", "192.168.0.1", "169.254.169.254", "100.64.0.1", "0.0.0.0",
                "::1", "fd00::1", "fe80::1", "64:ff9b::a00:1", "2002:a00:1::")) {
            assertFalse(SafeFetcher.isPublic(InetAddress.getByName(ip)), ip);
        }
        assertTrue(SafeFetcher.isPublic(InetAddress.getByName("8.8.8.8")));
        assertTrue(SafeFetcher.isPublic(InetAddress.getByName("2606:4700::1111")));
        for (String url : List.of("http://127.0.0.1/", "http://[::1]/", "https://8.8.8.8:5432/", "file:///etc/passwd", "https://a@8.8.8.8/")) {
            assertThrows(IOException.class, () -> SafeFetcher.requirePublic(URI.create(url)), url);
        }
    }

    /** Banco de mentira: guarda so o que o servico grava. */
    private static class FakeRepository extends PlaceRepository {
        private final PhotoState state;
        final List<String> writes = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

        FakeRepository(PhotoState state) {
            super(null);
            this.state = state;
        }

        @Override
        java.util.Optional<PhotoState> photoState(String id) {
            return java.util.Optional.ofNullable(state);
        }

        @Override
        void savePhoto(String website, String photoUrl) {
            writes.add("salvou " + photoUrl);
        }

        @Override
        void postponePhotoCheck(String website) {
            writes.add("adiou");
        }
    }

    @Test
    void knownAnswerDoesNotVisitTheSiteAgain() throws Exception {
        var with = new FakeRepository(new PlaceRepository.PhotoState("http://127.0.0.1/", new Photo("https://a.com/a.jpg", null, null), false));
        assertEquals("https://a.com/a.jpg", new SitePhotos(with).photoOf("x").orElseThrow().url());
        var without = new FakeRepository(new PlaceRepository.PhotoState("http://127.0.0.1/", null, false));
        assertTrue(new SitePhotos(without).photoOf("x").isEmpty());
        assertTrue(new SitePhotos(new FakeRepository(null)).photoOf("x").isEmpty());
        assertTrue(with.writes.isEmpty() && without.writes.isEmpty());
    }

    @Test
    void creditedPhotoIsServedEvenWithoutWebsite() throws Exception {
        var museum = new FakeRepository(new PlaceRepository.PhotoState(null, new Photo("https://w.org/a.jpg", "Ana, CC BY 4.0", "https://w.org/a"), false));
        assertEquals("Ana, CC BY 4.0", new SitePhotos(museum).photoOf("x").orElseThrow().credit());
    }

    @Test
    void backgroundVisitsEachUnseenSiteOnce() throws Exception {
        var sites = new FakeRepository(null) {
            @Override
            List<String> unseenSites(int limit) {
                return List.of("https://instagram.com/a", "http://127.0.0.1/");
            }
        };
        new SitePhotos(sites).visitUnseenSites();
        assertEquals(List.of("adiou", "salvou null"), sites.writes.stream().sorted().toList());
    }

    @Test
    void failedVisitIsPostponedAndSocialProfileIsSettled() throws Exception {
        var internal = new FakeRepository(new PlaceRepository.PhotoState("http://127.0.0.1/", null, true));
        assertTrue(new SitePhotos(internal).photoOf("x").isEmpty());
        assertEquals(List.of("adiou"), internal.writes);
        var social = new FakeRepository(new PlaceRepository.PhotoState("https://instagram.com/bar", null, true));
        assertTrue(new SitePhotos(social).photoOf("x").isEmpty());
        assertEquals(List.of("salvou null"), social.writes);
    }
}
