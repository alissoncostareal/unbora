package com.unbora.api.ai;

import com.unbora.api.ai.dto.PlaceDto;
import com.unbora.api.ai.dto.RecommendationResult;
import com.unbora.api.domain.sponsored.SponsoredPlace;
import com.unbora.api.domain.sponsored.SponsoredPlaceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Poe os lugares patrocinados no topo do resultado, marcados como tal. */
final class SponsoredSlots {

    private static final Logger log = LoggerFactory.getLogger(SponsoredSlots.class);

    private final SponsoredPlaceService sponsoredPlaceService;
    private final ImageEnrichmentService imageEnrichmentService;

    SponsoredSlots(SponsoredPlaceService sponsoredPlaceService, ImageEnrichmentService imageEnrichmentService) {
        this.sponsoredPlaceService = sponsoredPlaceService;
        this.imageEnrichmentService = imageEnrichmentService;
    }

    void injectSponsoredPlaces(
            RecommendationResult result,
            String city,
            String humor,
            List<String> activities,
            String query,
            int maxResults
    ) {
        if (result == null || sponsoredPlaceService == null) return;
        List<SponsoredPlace> sponsored = sponsoredPlaceService.getMatchingSponsoredForSearch(city, humor, activities, query);
        if (sponsored.isEmpty()) return;

        List<PlaceDto> list = result.getLugares() != null ? new ArrayList<>(result.getLugares()) : new ArrayList<>();

        // Para evitar duplicatas com lugares orgânicos que tenham o mesmo nome ou placeId
        Set<String> sponsoredNames = new HashSet<>();
        List<PlaceDto> injectedDtos = new ArrayList<>();

        for (SponsoredPlace sp : sponsored) {
            try {
                sponsoredPlaceService.trackImpression(sp.getId());
            } catch (Exception e) {
                log.debug("[Sponsored] Erro ao rastrear impressão para {}: {}", sp.getId(), e.getMessage());
            }
            sponsoredNames.add(imageEnrichmentService.normalizeText(sp.getName()));

            PlaceDto dto = new PlaceDto();
            dto.setNome(sp.getName());
            dto.setTipo(sp.getType() != null && !sp.getType().isBlank() ? sp.getType() : "Destaque Parceiro");
            dto.setIcone("");
            dto.setEndereco(sp.getAddress());
            dto.setNota(sp.getRating() != null ? sp.getRating() : 4.9);
            dto.setDescricao(sp.getDescription() != null && !sp.getDescription().isBlank() ? sp.getDescription() : "Parceiro Oficial Unbora com benefícios exclusivos.");
            dto.setDestaque(true);
            dto.setImagem(sp.getImageUrl());
            String mapsUrl = sp.getMapsUrl();
            if (mapsUrl == null || mapsUrl.isBlank()) {
                mapsUrl = "https://maps.google.com/?q=" + URLEncoder.encode(sp.getName() + " " + sp.getCity(), StandardCharsets.UTF_8);
            }
            dto.setGoogleMapsUri(mapsUrl);
            dto.setPlaceId(sp.getPlaceId());
            dto.setPriceLevel(sp.getPriceLevel());
            dto.setIsSponsored(true);
            dto.setBenefitText(sp.getBenefitText());
            dto.setSponsoredBadge("Destaque Parceiro");
            dto.setSponsoredId(sp.getId());
            if (sp.getCategoryTags() != null && !sp.getCategoryTags().isBlank()) {
                dto.setTags(Arrays.stream(sp.getCategoryTags().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList());
            }

            injectedDtos.add(dto);
        }

        // Remove do resultado orgânico qualquer local que coincida com o patrocinado
        list.removeIf(p -> p.getNome() != null && sponsoredNames.contains(imageEnrichmentService.normalizeText(p.getNome())));

        // Insere os patrocinados no topo (Slot de Ouro - Método A)
        for (int i = injectedDtos.size() - 1; i >= 0; i--) {
            list.add(0, injectedDtos.get(i));
        }

        // Limita ao número máximo permitido de resultados
        if (list.size() > maxResults) {
            list = new ArrayList<>(list.subList(0, maxResults));
        }

        result.setLugares(list);
    }
}
