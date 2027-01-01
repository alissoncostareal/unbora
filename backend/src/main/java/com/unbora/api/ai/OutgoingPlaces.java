package com.unbora.api.ai;

import com.unbora.api.ai.dto.PlaceDto;
import com.unbora.api.ai.dto.RecommendationResult;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Ultimo passo antes da resposta: troca a foto pelo endereco que a tela consegue abrir e completa o link do mapa. */
final class OutgoingPlaces {

    private final GooglePlacesDiscoveryService googlePlacesDiscoveryService;
    private final ImageEnrichmentService imageEnrichmentService;
    private final PlacePhotoLinkService placePhotoLinkService;

    OutgoingPlaces(GooglePlacesDiscoveryService googlePlacesDiscoveryService, ImageEnrichmentService imageEnrichmentService,
                   PlacePhotoLinkService placePhotoLinkService) {
        this.googlePlacesDiscoveryService = googlePlacesDiscoveryService;
        this.imageEnrichmentService = imageEnrichmentService;
        this.placePhotoLinkService = placePhotoLinkService;
    }

    void resolveOutgoingPhotos(RecommendationResult result) {
        if (result == null || result.getLugares() == null || result.getLugares().isEmpty()) return;

        // 1. Substitui imediatamente qualquer URL do Places que ja tenha URI direta salva no cache do PostgreSQL / RAM
        for (PlaceDto place : result.getLugares()) {
            String url = place.getImagem();
            if (url == null || url.isBlank() || !url.contains("places.googleapis.com")) continue;

            String photoKey = googlePlacesDiscoveryService.extractPhotoKey(url);
            String cached = googlePlacesDiscoveryService.getCachedPhotoUri(photoKey);
            if (cached != null && !cached.isBlank()) {
                place.setImagem(cached);
                place.setImagemIlustrativa(false);
            }
        }

        // 2. Identifica o card em destaque principal
        int destaqueIdx = -1;
        for (int i = 0; i < result.getLugares().size(); i++) {
            if (Boolean.TRUE.equals(result.getLugares().get(i).getDestaque())) {
                destaqueIdx = i;
                break;
            }
        }
        if (destaqueIdx == -1 && !result.getLugares().isEmpty()) {
            destaqueIdx = 0;
        }

        // 3. Apenas o card em destaque resolve foto ao vivo no Google Places (se nao estiver em cache) e persiste no DB.
        // Os demais cards que ainda possuem URL bruta do Places recebem fallback tematico de alta qualidade para zerar cobrancas de foto ($7/1k).
        for (int i = 0; i < result.getLugares().size(); i++) {
            PlaceDto place = result.getLugares().get(i);
            String url = place.getImagem();
            if (url == null || url.isBlank() || !url.contains("places.googleapis.com")) continue;

            if (i == destaqueIdx) {
                String direct = googlePlacesDiscoveryService.resolveDirectPhotoUrl(url);
                if (direct != null && !direct.isBlank() && !direct.contains("places.googleapis.com")) {
                    place.setImagem(direct);
                    place.setImagemIlustrativa(false);
                } else {
                    String cat = place.getCategoryTag() != null ? place.getCategoryTag() : place.getTipo();
                    place.setImagem(imageEnrichmentService.getCuratedFallback(cat, place.getNome()));
                    place.setImagemIlustrativa(true);
                }
            } else {
                String cat = place.getCategoryTag() != null ? place.getCategoryTag() : place.getTipo();
                place.setImagem(imageEnrichmentService.getCuratedFallback(cat, place.getNome()));
                place.setImagemIlustrativa(true);
            }
        }

        // URLs curtas para o app Android (evita Image falhar em ?src= gigante)
        for (PlaceDto place : result.getLugares()) {
            String url = place.getImagem();
            if (url == null || url.isBlank()) continue;
            if (url.startsWith("/api/media/p/")) continue;
            if (isGoogleMapsPhotoUrl(url) || url.contains("images.unsplash.com")) {
                place.setImagem(placePhotoLinkService.toAppPath(url));
            }
        }
        ensureMapsLinks(result);
    }

    void ensureMapsLinks(RecommendationResult result) {
        ensureMapsLinks(result, null);
    }

    void ensureMapsLinks(RecommendationResult result, String city) {
        if (result == null || result.getLugares() == null) return;
        for (PlaceDto place : result.getLugares()) {
            if (place == null) continue;
            if (place.getGoogleMapsUri() == null || place.getGoogleMapsUri().isBlank()) {
                String name = place.getNome() != null ? place.getNome().trim() : "";
                String address = place.getEndereco() != null && !place.getEndereco().isBlank()
                        ? place.getEndereco().trim()
                        : (city != null && !city.isBlank() ? city.trim() : "");
                String query = (name + " " + address).trim();
                if (!query.isBlank()) {
                    place.setGoogleMapsUri("https://www.google.com/maps/search/?api=1&query="
                            + URLEncoder.encode(query, StandardCharsets.UTF_8));
                }
            }
        }
    }

    static boolean isGoogleMapsPhotoUrl(String url) {
        if (url == null || url.isBlank()) return false;
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("images.unsplash.com") || lower.contains("picsum.photos")) return false;
        return lower.contains("places.googleapis.com") || lower.contains("googleusercontent.com");
    }
}
