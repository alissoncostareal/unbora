package com.unbora.api.ai;

import com.unbora.api.ai.dto.PlaceDto;
import com.unbora.api.domain.place.PlaceEmbeddingProjection;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Monta o cartao que vai para a tela a partir do lugar encontrado. */
final class PlaceCards {

    private final ImageEnrichmentService imageEnrichmentService;
    private final PlaceDnaTagExtractor placeDnaTagExtractor;

    PlaceCards(ImageEnrichmentService imageEnrichmentService, PlaceDnaTagExtractor placeDnaTagExtractor) {
        this.imageEnrichmentService = imageEnrichmentService;
        this.placeDnaTagExtractor = placeDnaTagExtractor;
    }

    PlaceDto toPlaceDto(GooglePlacesDiscoveryService.DiscoveredPlace p, boolean destaque) {
        PlaceDto place = new PlaceDto();
        place.setNome(p.displayName());
        place.setTipo(humanizePlaceType(p.primaryType()));
        place.setIcone("");
        place.setEndereco(p.formattedAddress());
        place.setNota(p.rating() != null && p.rating() > 0 ? p.rating() : null);
        place.setDescricao(p.editorialSummary() != null && !p.editorialSummary().isBlank()
                ? p.editorialSummary()
                : "Lugar do catálogo da cidade.");
        place.setDestaque(destaque);
        if (p.photoUrl() != null && !p.photoUrl().isBlank()) {
            place.setImagem(p.photoUrl());
            place.setImagemIlustrativa(false);
        } else {
            String category = categoryForPlaceType(p.primaryType());
            place.setImagem(imageEnrichmentService.getCuratedFallback(category, p.displayName()));
            place.setImagemIlustrativa(true);
        }
        place.setVisualQuery(p.displayName());
        place.setCategoryTag(categoryForPlaceType(p.primaryType()));
        place.setGoogleMapsUri(p.googleMapsUri());
        place.setPlaceId(p.placeId());
        place.setLatitude(p.latitude());
        place.setPriceLevel(p.priceLevel());
        place.setLongitude(p.longitude());
        place.setOpenNow(p.openNow());
        place.setUserRatingCount(p.userRatingCount());

        if (placeDnaTagExtractor != null) {
            PlaceDnaTagExtractor.DnaExtractionResult dna = placeDnaTagExtractor.extractDna(
                    p.displayName(), p.primaryType(), p.types(), p.formattedAddress(),
                    p.editorialSummary(), null, p.priceLevel(), null
            );
            if (dna != null && dna.tags() != null && !dna.tags().isEmpty()) {
                place.setTags(dna.tags());
            }
        }
        return place;
    }

    GooglePlacesDiscoveryService.DiscoveredPlace projectionToDiscoveredPlace(PlaceEmbeddingProjection p) {
        List<String> tagsList = (p.getTags() != null && !p.getTags().isBlank())
                ? Arrays.stream(p.getTags().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : null;
        return new GooglePlacesDiscoveryService.DiscoveredPlace(
                p.getName(),
                p.getName(),
                p.getFormattedAddress(),
                p.getId(),
                p.getLatitude(),
                p.getLongitude(),
                p.getRating() != null ? p.getRating() : 4.7,
                p.getUserRatingCount() != null ? p.getUserRatingCount() : 0,
                null,
                p.getPrimaryType() != null ? p.getPrimaryType() : p.getCategoryTag(),
                tagsList,
                p.getGoogleMapsUri(),
                p.getVibeSummary(),
                p.getPhotoUrl(),
                null
        );
    }

    static String humanizePlaceType(String primaryType) {
        if (primaryType == null || primaryType.isBlank()) return "Lugar";
        String t = primaryType.toLowerCase(Locale.ROOT);
        if (t.contains("restaurant")) return "Restaurante";
        if (t.contains("cafe") || t.contains("coffee")) return "Café";
        if (t.contains("bar") || t.contains("pub")) return "Bar";
        if (t.contains("park")) return "Parque";
        if (t.contains("museum") || t.contains("cultural")) return "Cultural";
        if (t.contains("beach")) return "Praia";
        return primaryType.replace('_', ' ');
    }

    static String categoryForPlaceType(String primaryType) {
        if (primaryType == null) return "gastronomia";
        String t = primaryType.toLowerCase(Locale.ROOT);
        if (t.contains("bar") || t.contains("pub") || t.contains("night")) return "bar";
        if (t.contains("park") || t.contains("natural")) return "natureza";
        if (t.contains("beach")) return "praia";
        if (t.contains("museum") || t.contains("cultural") || t.contains("theater")) return "cultura";
        return "gastronomia";
    }
}
