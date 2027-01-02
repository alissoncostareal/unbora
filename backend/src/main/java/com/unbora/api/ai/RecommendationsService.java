package com.unbora.api.ai;

import com.unbora.api.ai.dto.*;
import com.unbora.api.domain.place.PlaceBanService;
import com.unbora.api.domain.place.PlaceEmbeddingProjection;
import com.unbora.api.domain.place.PlaceEmbeddingRepository;
import com.unbora.api.activity.ActivityLog;
import com.unbora.api.activity.RecommendationEvent;
import com.unbora.api.common.security.InputSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.unbora.api.domain.location.LocationSettingsService;
import com.unbora.api.domain.sponsored.SponsoredPlaceService;
import com.unbora.api.domain.checkin.Checkin;
import com.unbora.api.domain.checkin.CheckinRepository;
import com.unbora.api.domain.place.UserPlaceLike;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
public class RecommendationsService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationsService.class);

    private final GroqClient groqClient;
    private final ImageEnrichmentService imageEnrichmentService;
    private final ActivityLog activityLog;
    private final GooglePlacesDiscoveryService googlePlacesDiscoveryService;
    private final PromptTemplateService promptTemplateService;
    private final PlaceEmbeddingRepository placeEmbeddingRepository;
    private final EmbeddingService embeddingService;
    private final ImageSubjectClassifier imageSubjectClassifier;
    private final CityAnchor cityAnchor;
    private final PlacePreferences placePreferences;
    private final PlaceBanService placeBanService;
    private final LocationSettingsService locationSettingsService;
    private final CheckinRepository checkinRepository;
    private final RecommendationCacheService recommendationCacheService;
    private final PlaceDnaTagExtractor placeDnaTagExtractor;
    private final NasaAtmosphericService nasaAtmosphericService;
    private final PlaceCards cards;
    private final OutgoingPlaces outgoing;
    private final SponsoredSlots sponsoredSlots;

    // Singleflight: consolida requisicoes simultaneas identicas em um unico processamento
    private final ConcurrentHashMap<String, CompletableFuture<RecommendationResult>> inFlightRecommend = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CompletableFuture<RecommendationResult>> inFlightSearch = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CompletableFuture<DiscoverEventsResult>> inFlightEvents = new ConcurrentHashMap<>();

    private final ExecutorService discoveryExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @Autowired
    public RecommendationsService(
            GroqClient groqClient,
            ImageEnrichmentService imageEnrichmentService,
            ActivityLog activityLog,
            GooglePlacesDiscoveryService googlePlacesDiscoveryService,
            PromptTemplateService promptTemplateService,
            PlaceEmbeddingRepository placeEmbeddingRepository,
            EmbeddingService embeddingService,
            ImageSubjectClassifier imageSubjectClassifier,
            PlacePhotoLinkService placePhotoLinkService,
            CityAnchor cityAnchor,
            PlacePreferences placePreferences,
            PlaceBanService placeBanService,
            LocationSettingsService locationSettingsService,
            SponsoredPlaceService sponsoredPlaceService,
            CheckinRepository checkinRepository,
            RecommendationCacheService recommendationCacheService,
            @Autowired(required = false) PlaceDnaTagExtractor placeDnaTagExtractor,
            @Autowired(required = false) NasaAtmosphericService nasaAtmosphericService
    ) {
        this.groqClient = groqClient;
        this.imageEnrichmentService = imageEnrichmentService;
        this.activityLog = activityLog;
        this.googlePlacesDiscoveryService = googlePlacesDiscoveryService;
        this.promptTemplateService = promptTemplateService;
        this.placeEmbeddingRepository = placeEmbeddingRepository;
        this.embeddingService = embeddingService;
        this.imageSubjectClassifier = imageSubjectClassifier;
        this.cityAnchor = cityAnchor;
        this.placePreferences = placePreferences;
        this.placeBanService = placeBanService;
        this.locationSettingsService = locationSettingsService;
        this.checkinRepository = checkinRepository;
        this.recommendationCacheService = recommendationCacheService;
        this.placeDnaTagExtractor = placeDnaTagExtractor != null ? placeDnaTagExtractor : new PlaceDnaTagExtractor();
        this.nasaAtmosphericService = nasaAtmosphericService;
        this.cards = new PlaceCards(imageEnrichmentService, this.placeDnaTagExtractor);
        this.outgoing = new OutgoingPlaces(googlePlacesDiscoveryService, imageEnrichmentService, placePhotoLinkService);
        this.sponsoredSlots = new SponsoredSlots(sponsoredPlaceService, imageEnrichmentService);
    }

    public RecommendationResult recommend(RecommendDto dto) {
        String rawCity = InputSanitizer.sanitizeCityOrCountry(dto != null ? dto.city() : null, 100);
        final String city = (rawCity == null || rawCity.isBlank()) ? "Fortaleza" : rawCity;

        String rawCountry = InputSanitizer.sanitizeCityOrCountry(dto != null ? dto.country() : null, 100);
        final String country = (rawCountry == null || rawCountry.isBlank()) ? "Brasil" : rawCountry;

        String region = InputSanitizer.sanitizeCityOrCountry(dto != null ? dto.region() : null, 100);
        String humor = InputSanitizer.sanitizeForPrompt(dto != null ? dto.humor() : null, 100);
        String sentir = InputSanitizer.sanitizeForPrompt(dto != null ? dto.sentir() : null, 500);
        String userId = InputSanitizer.sanitizePlaceId(dto != null ? dto.userId() : null, 100);

        List<String> labels = (dto != null && dto.activities() != null)
                ? dto.activities().stream().map(a -> InputSanitizer.sanitizeText(a.label(), 100)).filter(Objects::nonNull).toList()
                : List.of();

        int effectiveMaxResults = 24;
        try {
            if (locationSettingsService != null) {
                effectiveMaxResults = locationSettingsService.getEffectiveMaxResults(city);
            }
        } catch (Exception e) {
            log.debug("[Settings] Erro ao carregar maxResults para {}: {}", city, e.getMessage());
        }
        final int maxResults = effectiveMaxResults;

        final Double radiusKm = (dto != null && dto.radiusKm() != null && dto.radiusKm() > 0) ? dto.radiusKm() : 30.0;
        CityAnchor.Center resolvedCenter = null;
        try {
            resolvedCenter = cityAnchor.resolve(city, region, country, dto != null ? dto.latitude() : null, dto != null ? dto.longitude() : null);
        } catch (Exception e) {
            log.debug("[CityAnchor] Erro ao resolver coordenadas para {}: {}", city, e.getMessage());
        }
        final CityAnchor.Center center = resolvedCenter;
        final Double lat = center != null ? center.latitude() : (dto != null ? dto.latitude() : null);
        final Double lng = center != null ? center.longitude() : (dto != null ? dto.longitude() : null);
        Set<String> dismissed = placePreferences.loadDismissed(userId);
        Double budgetReais = PlaceFilters.budgetCeiling(sentir);

        // 1. Verificacao de cache persistente (L1 em memoria / L2 no PostgreSQL)
        String cacheKey = (recommendationCacheService != null && dto != null)
                ? recommendationCacheService.computeRecommendKey(city, region, humor, sentir, dto.activities(), budgetReais)
                : ("rec:" + city + ":" + humor);

        try {
            if (recommendationCacheService != null) {
                Optional<RecommendationResult> cachedOpt = recommendationCacheService.getCachedRecommendation(cacheKey);
                if (cachedOpt.isPresent()) {
                    RecommendationResult cached = prepareCachedResult(
                            cachedOpt.get(), dismissed, city, dto != null ? dto.humor() : null,
                            labels, null, maxResults
                    );
                    if (cached != null && cached.getLugares() != null && !cached.getLugares().isEmpty()) {
                        cached.setId(cacheKey);
                        String topPlace = cached.getLugares().get(0).getNome();
                        activityLog.publishRecommendation(new RecommendationEvent(
                                "RECOMMENDATION_GENERATED_CACHE_HIT",
                                dto != null ? dto.humor() : null,
                                dto != null ? dto.sentir() : null,
                                labels,
                                null,
                                city,
                                cached.getLugares().size(),
                                topPlace,
                                Instant.now()
                        ));
                        return cached;
                    }
                }
            }

            // 2. Request Coalescing (Singleflight): se outra requisicao idêntica estiver em execucao, aguarda e reutiliza
            CompletableFuture<RecommendationResult> inFlight = inFlightRecommend.computeIfAbsent(cacheKey, key -> CompletableFuture.supplyAsync(() -> {
                return executeRecommendWorkflow(dto, city, country, region, humor, sentir, maxResults, radiusKm, center, lat, lng, budgetReais, labels, cacheKey);
            }, discoveryExecutor));

            try {
                RecommendationResult raw = inFlight.join();
                RecommendationResult ready = prepareCachedResult(raw, dismissed, city, dto != null ? dto.humor() : null, labels, null, maxResults);
                if (ready != null) ready.setId(cacheKey);
                return ready;
            } finally {
                inFlightRecommend.remove(cacheKey, inFlight);
            }
        } catch (Exception ex) {
            log.error("[Recommend] Falha no fluxo de recomendacao para '{}': {}", city, ex.getMessage(), ex);
            return buildResilientFallbackRecommendation(city, humor, labels, maxResults, dismissed);
        }
    }

    private RecommendationResult executeRecommendWorkflow(
            RecommendDto dto,
            String city,
            String country,
            String region,
            String humor,
            String sentir,
            int maxResults,
            Double radiusKm,
            CityAnchor.Center center,
            Double lat,
            Double lng,
            Double budgetReais,
            List<String> labels,
            String cacheKey
    ) {
        LocalDate now = LocalDate.now();
        String dateLabel = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")));
        String mesAno = now.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")));

        Map<String, GooglePlacesDiscoveryService.DiscoveredPlace> placeMap = new LinkedHashMap<>();

        // 1. Descoberta Local Híbrida via PostgreSQL (pgvector) antes do Google Maps
        boolean hasEnoughLocalPlaces = false;
        if (placeEmbeddingRepository != null && embeddingService != null) {
            try {
                long localCount = placeEmbeddingRepository.countByCityIgnoreCase(city);
                if (localCount >= 18) {
                    String queryText = (humor != null ? humor : "") + " "
                            + (sentir != null ? sentir : "") + " "
                            + (labels != null ? String.join(" ", labels) : "");
                    String queryVector = embeddingService.getEmbeddingVectorString(queryText.trim());
                    List<PlaceEmbeddingProjection> localProjections = placeEmbeddingRepository.findSimilarPlaces(city, queryVector, maxResults);
                    if (localProjections != null && localProjections.size() >= 12) {
                        for (PlaceEmbeddingProjection proj : localProjections) {
                            GooglePlacesDiscoveryService.DiscoveredPlace dp = cards.projectionToDiscoveredPlace(proj);
                            String key = dp.placeId() != null && !dp.placeId().isBlank()
                                    ? dp.placeId()
                                    : imageEnrichmentService.normalizeText(dp.displayName());
                            placeMap.putIfAbsent(key, dp);
                        }
                        if (placeMap.size() >= 12) {
                            hasEnoughLocalPlaces = true;
                            log.info("[LocalDiscovery] {} locais carregados do catálogo PostgreSQL para '{}'. Pulando Places API.", placeMap.size(), city);
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("[LocalDiscovery] Erro ao consultar catálogo local: {}", e.getMessage());
            }
        }

        CompletableFuture<String> webContextFuture = CompletableFuture.supplyAsync(
                () -> groqClient.fetchWebContext(city, labels, mesAno),
                discoveryExecutor
        );

        if (!hasEnoughLocalPlaces && googlePlacesDiscoveryService.isConfigured()) {
            List<String> queries = buildTargetedPlacesQueries(dto, city, maxResults);
            Double searchRadiusKm = maxResults > 20 ? Math.max(radiusKm, 16.0) : radiusKm;
            List<CompletableFuture<List<GooglePlacesDiscoveryService.DiscoveredPlace>>> futures = queries.stream()
                    .map(q -> CompletableFuture.supplyAsync(
                            () -> googlePlacesDiscoveryService.searchPlaces(q, lat, lng, searchRadiusKm, city, country, 20),
                            discoveryExecutor
                    ))
                    .toList();

            try {
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                        .get(1500, TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {}

            for (CompletableFuture<List<GooglePlacesDiscoveryService.DiscoveredPlace>> f : futures) {
                try {
                    if (f.isDone() && !f.isCompletedExceptionally()) {
                        List<GooglePlacesDiscoveryService.DiscoveredPlace> found = f.getNow(List.of());
                        if (found != null) {
                            for (GooglePlacesDiscoveryService.DiscoveredPlace p : found) {
                                String key = p.placeId() != null && !p.placeId().isBlank()
                                        ? p.placeId()
                                        : imageEnrichmentService.normalizeText(p.displayName());
                                placeMap.putIfAbsent(key, p);
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        keepInCity(placeMap, center, radiusKm, city, Set.of(), dto.activities(), budgetReais);
        List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces = new ArrayList<>(placeMap.values());

        // 2. Contexto da Web (Agenda local e Instagram ao vivo)
        String webContext = "";
        try {
            webContext = webContextFuture.get(800, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {}

        // 3. Grounding amplo — lista completa para a IA (e para merge posterior)
        StringBuilder groundingContext = new StringBuilder();
        if (!livePlaces.isEmpty()) {
            groundingContext.append("\n=== CANDIDATOS VIVOS DO GOOGLE MAPS (Use preferencialmente estes) ===\n");
            int count = 0;
            for (GooglePlacesDiscoveryService.DiscoveredPlace p : livePlaces) {
                if (count++ >= maxResults) break;
                groundingContext.append("- Nome: ").append(p.displayName())
                        .append(" | Endereço: ").append(p.formattedAddress())
                        .append(" | Nota: ").append(p.rating() != null ? p.rating() : "sem dado")
                        .append(" | Avaliações: ").append(p.userRatingCount() != null ? p.userRatingCount() : 0)
                        .append(" | Tipo: ").append(p.primaryType())
                        .append("\n");
            }
            groundingContext.append("=== FIM DOS CANDIDATOS DO GOOGLE MAPS ===\n");
            if (livePlaces.size() >= maxResults) {
                groundingContext.append("INSTRUÇÃO: use estes candidatos reais. Eles já estão em ")
                        .append(city)
                        .append(", no raio e no filtro escolhidos. Gere até ")
                        .append(maxResults)
                        .append(" recomendações detalhadas.\n");
            } else {
                groundingContext.append("INSTRUÇÃO: use todos os candidatos reais do Google Maps listados acima. Como a lista atual tem ")
                        .append(livePlaces.size())
                        .append(" lugares e a meta são ")
                        .append(maxResults)
                        .append(" experiências, complemente com outros lugares reais, famosos e bem avaliados de ")
                        .append(city)
                        .append(" que combinem com as atividades e perfil, totalizando ")
                        .append(maxResults)
                        .append(" experiências.\n");
            }
        }

        StringBuilder activitiesText = new StringBuilder();
        if (dto.activities() != null) {
            for (ActivityItemDto a : dto.activities()) {
                activitiesText.append("- ").append(a.label()).append(": ").append(a.searchHint()).append("\n");
            }
        }

        // Contexto atmosférico em tempo real via satélite NASA POWER
        String atmosphericContext = "";
        if (nasaAtmosphericService != null) {
            try {
                NasaAtmosphericService.AtmosphericSnapshot snap = nasaAtmosphericService.getAtmosphericSnapshot(lat, lng, city);
                if (snap != null && snap.promptSummary() != null) {
                    atmosphericContext = snap.promptSummary();
                }
            } catch (Exception e) {
                log.debug("[Atmosphere] Erro ao obter dados da NASA: {}", e.getMessage());
            }
        }

        // Perfil de gostos extraído dos lugares que o usuário curtiu
        String userId = InputSanitizer.sanitizePlaceId(dto != null ? dto.userId() : null, 100);
        StringBuilder userTasteContext = new StringBuilder();
        if (userId != null && !userId.isBlank()) {
            try {
                List<UserPlaceLike> likes = placePreferences.getUserLikes(userId);
                if (likes != null && !likes.isEmpty()) {
                    userTasteContext.append("LUGARES QUE O USUÁRIO CURTIU ANTERIORMENTE:\n");
                    for (UserPlaceLike l : likes.stream().limit(6).toList()) {
                        userTasteContext.append("- ").append(l.getPlaceName());
                        if (l.getPlaceType() != null && !l.getPlaceType().isBlank()) {
                            userTasteContext.append(" (Tipo: ").append(l.getPlaceType()).append(")");
                        }
                        userTasteContext.append("\n");
                    }
                    userTasteContext.append("Diretriz de Afinidade: Priorize estabelecimentos com atmosfera, proposta e perfil sensorial semelhantes aos locais que o usuário já curtiu.");
                }
            } catch (Exception e) {
                log.debug("[UserTaste] Erro ao carregar likes: {}", e.getMessage());
            }
        }

        // 4. Renderização do Prompt desacoplado
        String systemPrompt = promptTemplateService.getTemplate("system-prompt");
        Map<String, Object> promptVars = new HashMap<>();
        promptVars.put("city", city);
        promptVars.put("country", country);
        promptVars.put("latitude", lat != null ? lat.toString() : "N/A");
        promptVars.put("longitude", lng != null ? lng.toString() : "N/A");
        promptVars.put("dateLabel", dateLabel);
        promptVars.put("humor", humor != null ? humor : "Animado");
        promptVars.put("sentir", sentir != null ? sentir : "Alegre");
        promptVars.put("activitiesText", activitiesText.toString());
        promptVars.put("groundingContext", groundingContext.toString());
        promptVars.put("webContext", webContext != null ? webContext : "");
        promptVars.put("atmosphericContext", atmosphericContext);
        promptVars.put("userTasteContext", userTasteContext.toString());
        promptVars.put("maxResults", maxResults);

        String userPrompt = promptTemplateService.render("recommendation-user-prompt", promptVars);

        RecommendationResult result;
        try {
            int maxTokens = Math.max(1600, Math.min(4000, maxResults * 140));
            result = groqClient.callGroqJson(
                    systemPrompt,
                    userPrompt,
                    RecommendationResult.class,
                    0.3,
                    maxTokens,
                    Duration.ofSeconds(12),
                    4
            );
        } catch (Exception e) {
            log.warn("[Recommend] Groq falhou — lista completa via Google Places: {}", e.getMessage());
            result = recommendationFromLivePlaces(
                    "Sugestões para o seu humor",
                    "Lista completa em " + city,
                    livePlaces,
                    maxResults
            );
        }
        if (result == null || result.getLugares() == null || result.getLugares().isEmpty()) {
            result = recommendationFromLivePlaces(
                    "Sugestões para o seu humor",
                    "Lista completa em " + city,
                    livePlaces,
                    maxResults
            );
        }
        RecommendationResult enriched = enrichPlaces(result, city, country, lat, lng, livePlaces);
        enriched = appendMissingLivePlaces(enriched, livePlaces, city, maxResults);
        retainInCity(enriched, center, radiusKm, city, Set.of(), dto.activities(), budgetReais);
        supplementMissingPlaces(enriched, livePlaces, city, country, lat, lng, maxResults, center, radiusKm, budgetReais, dto.activities());
        fillMissingMapsPhotos(enriched, city, lat, lng);
        ensurePhotographedPlaces(enriched, livePlaces, maxResults);
        sponsoredSlots.injectSponsoredPlaces(enriched, city, humor, dto.activities() != null ? dto.activities().stream().map(ActivityItemDto::label).toList() : List.of(), null, maxResults);

        String topPlace = (enriched != null && enriched.getLugares() != null && !enriched.getLugares().isEmpty())
                ? (enriched.getLugares().get(0).getNome() != null ? enriched.getLugares().get(0).getNome() : "none")
                : "none";

        outgoing.resolveOutgoingPhotos(enriched);
        outgoing.ensureMapsLinks(enriched, city);

        if (enriched != null) {
            activityLog.publishRecommendation(new RecommendationEvent(
                    "RECOMMENDATION_GENERATED",
                    humor,
                    sentir,
                    labels,
                    null,
                    city,
                    enriched.getLugares() != null ? enriched.getLugares().size() : 0,
                    topPlace,
                    Instant.now()
            ));

            enriched.setId(cacheKey);
            recommendationCacheService.putRecommendation(cacheKey, "RECOMMEND", city, enriched, Duration.ofDays(7));
        }

        return enriched;
    }

    public RecommendationResult search(SearchDto dto) {
        String query = InputSanitizer.sanitizeForPrompt(dto != null ? dto.query() : null, 300);
        String rawCity = InputSanitizer.sanitizeCityOrCountry(dto != null ? dto.city() : null, 100);
        final String city = (rawCity == null || rawCity.isBlank()) ? "Fortaleza" : rawCity;

        String rawCountry = InputSanitizer.sanitizeCityOrCountry(dto != null ? dto.country() : null, 100);
        final String country = (rawCountry == null || rawCountry.isBlank()) ? "Brasil" : rawCountry;

        String region = InputSanitizer.sanitizeCityOrCountry(dto != null ? dto.region() : null, 100);
        String userId = InputSanitizer.sanitizePlaceId(dto != null ? dto.userId() : null, 100);

        int effectiveMaxResults = 24;
        try {
            if (locationSettingsService != null) {
                effectiveMaxResults = locationSettingsService.getEffectiveMaxResults(city);
            }
        } catch (Exception e) {
            log.debug("[Settings] Erro ao carregar maxResults para {}: {}", city, e.getMessage());
        }
        final int maxResults = effectiveMaxResults;

        CityAnchor.Center resolvedCenter = null;
        try {
            resolvedCenter = cityAnchor.resolve(city, region, country, dto != null ? dto.latitude() : null, dto != null ? dto.longitude() : null);
        } catch (Exception e) {
            log.debug("[CityAnchor] Erro ao resolver coordenadas para {}: {}", city, e.getMessage());
        }
        final CityAnchor.Center center = resolvedCenter;
        final Double lat = center != null ? center.latitude() : (dto != null ? dto.latitude() : null);
        final Double lng = center != null ? center.longitude() : (dto != null ? dto.longitude() : null);
        final double radiusKm = 25.0;
        Set<String> dismissed = placePreferences.loadDismissed(userId);

        String cacheKey = (recommendationCacheService != null)
                ? recommendationCacheService.computeSearchKey(city, region, query)
                : ("search:" + city + ":" + query);

        try {
            if (recommendationCacheService != null) {
                Optional<RecommendationResult> cachedOpt = recommendationCacheService.getCachedRecommendation(cacheKey);
                if (cachedOpt.isPresent()) {
                    RecommendationResult cached = prepareCachedResult(
                            cachedOpt.get(), dismissed, city, null,
                            List.of(), query, maxResults
                    );
                    if (cached != null && cached.getLugares() != null && !cached.getLugares().isEmpty()) {
                        cached.setId(cacheKey);
                        String topPlace = cached.getLugares().get(0).getNome();
                        activityLog.publishRecommendation(new RecommendationEvent(
                                "SEARCH_PERFORMED_CACHE_HIT",
                                null,
                                null,
                                List.of(),
                                query,
                                city,
                                cached.getLugares().size(),
                                topPlace,
                                Instant.now()
                        ));
                        return cached;
                    }
                }
            }

            // 2. Request Coalescing (Singleflight) para buscas simultâneas
            CompletableFuture<RecommendationResult> inFlight = inFlightSearch.computeIfAbsent(cacheKey, key -> CompletableFuture.supplyAsync(() -> {
                return executeSearchWorkflow(dto, query, city, country, region, maxResults, radiusKm, center, lat, lng, cacheKey);
            }, discoveryExecutor));

            try {
                RecommendationResult raw = inFlight.join();
                RecommendationResult ready = prepareCachedResult(raw, dismissed, city, null, List.of(), query, maxResults);
                if (ready != null) ready.setId(cacheKey);
                return ready;
            } finally {
                inFlightSearch.remove(cacheKey, inFlight);
            }
        } catch (Exception ex) {
            log.error("[Search] Falha no fluxo de busca para '{}' em '{}': {}", query, city, ex.getMessage(), ex);
            return buildResilientFallbackSearch(city, query, maxResults, dismissed);
        }
    }

    private RecommendationResult executeSearchWorkflow(
            SearchDto dto,
            String query,
            String city,
            String country,
            String region,
            int maxResults,
            double radiusKm,
            CityAnchor.Center center,
            Double lat,
            Double lng,
            String cacheKey
    ) {
        LocalDate now = LocalDate.now();
        String dateLabel = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")));
        String mesAno = now.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")));

        Map<String, GooglePlacesDiscoveryService.DiscoveredPlace> placeMap = new LinkedHashMap<>();

        // 1. Descoberta Local Híbrida no PostgreSQL
        boolean hasEnoughLocalPlaces = false;
        if (placeEmbeddingRepository != null && embeddingService != null) {
            try {
                long localCount = placeEmbeddingRepository.countByCityIgnoreCase(city);
                if (localCount >= 18) {
                    String queryVector = embeddingService.getEmbeddingVectorString(query + " " + city);
                    List<PlaceEmbeddingProjection> localProjections = placeEmbeddingRepository.findSimilarPlaces(city, queryVector, maxResults);
                    if (localProjections != null && localProjections.size() >= 12) {
                        for (PlaceEmbeddingProjection proj : localProjections) {
                            GooglePlacesDiscoveryService.DiscoveredPlace dp = cards.projectionToDiscoveredPlace(proj);
                            String key = dp.placeId() != null && !dp.placeId().isBlank()
                                    ? dp.placeId()
                                    : imageEnrichmentService.normalizeText(dp.displayName());
                            placeMap.putIfAbsent(key, dp);
                        }
                        if (placeMap.size() >= 12) {
                            hasEnoughLocalPlaces = true;
                            log.info("[LocalSearch] {} locais carregados do catálogo PostgreSQL para '{}'. Pulando Places API.", placeMap.size(), city);
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("[LocalSearch] Erro ao consultar catálogo local: {}", e.getMessage());
            }
        }

        CompletableFuture<String> webContextFuture = CompletableFuture.supplyAsync(
                () -> groqClient.fetchWebContext(city, List.of(query), mesAno),
                discoveryExecutor
        );

        if (!hasEnoughLocalPlaces && googlePlacesDiscoveryService.isConfigured()) {
            List<String> searchQueries = buildSearchPlacesQueries(query, city, maxResults);
            List<CompletableFuture<List<GooglePlacesDiscoveryService.DiscoveredPlace>>> futures = searchQueries.stream()
                    .map(q -> CompletableFuture.supplyAsync(
                            () -> googlePlacesDiscoveryService.searchPlaces(q, lat, lng, radiusKm, city, country, 20),
                            discoveryExecutor
                    ))
                    .toList();

            try {
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                        .get(1500, TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {}

            for (CompletableFuture<List<GooglePlacesDiscoveryService.DiscoveredPlace>> f : futures) {
                try {
                    if (f.isDone() && !f.isCompletedExceptionally()) {
                        List<GooglePlacesDiscoveryService.DiscoveredPlace> found = f.getNow(List.of());
                        if (found != null) {
                            for (GooglePlacesDiscoveryService.DiscoveredPlace p : found) {
                                String key = p.placeId() != null && !p.placeId().isBlank()
                                        ? p.placeId()
                                        : imageEnrichmentService.normalizeText(p.displayName());
                                placeMap.putIfAbsent(key, p);
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        }
        keepInCity(placeMap, center, radiusKm, city, Set.of(), null, null);
        List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces = new ArrayList<>(placeMap.values());

        String webContext = "";
        try {
            webContext = webContextFuture.get(800, TimeUnit.MILLISECONDS);
            if (webContext != null && webContext.length() > 900) {
                webContext = webContext.substring(0, 900);
            }
        } catch (Exception ignored) {}

        StringBuilder groundingContext = new StringBuilder();
        if (!livePlaces.isEmpty()) {
            groundingContext.append("\n=== CANDIDATOS VIVOS DO GOOGLE MAPS ===\n");
            int count = 0;
            for (GooglePlacesDiscoveryService.DiscoveredPlace p : livePlaces) {
                if (count++ >= maxResults) break;
                groundingContext.append("- ").append(p.displayName()).append(" (").append(p.formattedAddress()).append(")")
                        .append(" | Nota: ").append(p.rating() != null ? p.rating() : "sem dado")
                        .append(" | Avaliações: ").append(p.userRatingCount() != null ? p.userRatingCount() : 0)
                        .append("\n");
            }
            groundingContext.append("=== FIM DOS CANDIDATOS ===\n");
            if (livePlaces.size() >= maxResults) {
                groundingContext.append("INSTRUÇÃO: inclua preferencialmente estes candidatos reais do Google Maps na lista de lugares.\n");
            } else {
                groundingContext.append("INSTRUÇÃO: inclua todos os candidatos reais listados acima e complemente com outros lugares reais, notórios e bem avaliados de ")
                        .append(city)
                        .append(" até atingir ")
                        .append(maxResults)
                        .append(" experiências.\n");
            }
        }

        String systemPrompt = promptTemplateService.getTemplate("system-prompt");
        String userPrompt = promptTemplateService.render("search-user-prompt", Map.of(
                "city", city,
                "country", country,
                "dateLabel", dateLabel,
                "query", query,
                "maxResults", maxResults,
                "groundingContext", groundingContext.toString(),
                "webContext", webContext != null ? webContext : ""
        ));

        RecommendationResult result;
        try {
            int maxTokens = Math.max(1600, Math.min(4000, maxResults * 140));
            result = groqClient.callGroqJson(
                    systemPrompt,
                    userPrompt,
                    RecommendationResult.class,
                    0.3,
                    maxTokens,
                    Duration.ofSeconds(12),
                    4
            );
        } catch (Exception e) {
            log.warn("[Search] Groq falhou — lista completa via Google Places: {}", e.getMessage());
            result = recommendationFromLivePlaces(
                    "Busca: " + query,
                    "Lista completa em " + city,
                    livePlaces,
                    maxResults
            );
        }
        if (result == null || result.getLugares() == null || result.getLugares().isEmpty()) {
            result = recommendationFromLivePlaces(
                    "Busca: " + query,
                    "Lista completa em " + city,
                    livePlaces,
                    maxResults
            );
        }
        RecommendationResult enriched = enrichPlaces(result, city, country, lat, lng, livePlaces);
        enriched = appendMissingLivePlaces(enriched, livePlaces, city, maxResults);
        retainInCity(enriched, center, radiusKm, city, Set.of(), null, null);
        supplementMissingPlaces(enriched, livePlaces, city, country, lat, lng, maxResults, center, radiusKm, null, null);
        fillMissingMapsPhotos(enriched, city, lat, lng);
        ensurePhotographedPlaces(enriched, livePlaces, maxResults);
        sponsoredSlots.injectSponsoredPlaces(enriched, city, null, List.of(), query, maxResults);

        String topPlace = (enriched != null && enriched.getLugares() != null && !enriched.getLugares().isEmpty())
                ? (enriched.getLugares().get(0).getNome() != null ? enriched.getLugares().get(0).getNome() : "none")
                : "none";

        outgoing.resolveOutgoingPhotos(enriched);
        outgoing.ensureMapsLinks(enriched, city);

        if (enriched != null) {
            activityLog.publishRecommendation(new RecommendationEvent(
                    "SEARCH_PERFORMED",
                    null,
                    null,
                    List.of(),
                    query,
                    city,
                    enriched.getLugares() != null ? enriched.getLugares().size() : 0,
                    topPlace,
                    Instant.now()
            ));

            enriched.setId(cacheKey);
            recommendationCacheService.putRecommendation(cacheKey, "SEARCH", city, enriched, Duration.ofDays(7));
        }

        return enriched;
    }

    public Optional<RecommendationResult> getSnapshot(String snapshotId) {
        if (snapshotId == null || snapshotId.isBlank()) return Optional.empty();
        String sanitized = InputSanitizer.sanitizePlaceId(snapshotId, 120);
        if (sanitized == null || sanitized.isBlank()) return Optional.empty();
        if (recommendationCacheService != null) {
            Optional<RecommendationResult> opt = recommendationCacheService.getSnapshot(sanitized);
            if (opt.isPresent()) {
                RecommendationResult res = opt.get();
                if (res != null && res.getLugares() != null && res.getLugares().size() < 24) {
                    supplementSnapshot(res, sanitized);
                }
                return Optional.ofNullable(res);
            }
        }
        return Optional.empty();
    }

    public DiscoverEventsResult discoverEvents(DiscoverEventsDto dto) {
        String city = (dto != null && dto.city() != null && !dto.city().isBlank()) ? dto.city().trim() : "Fortaleza";
        
        // 1. Verificacao de cache persistente para eventos
        String cacheKey = recommendationCacheService.computeEventsKey(city);
        Optional<DiscoverEventsResult> cachedOpt = recommendationCacheService.getCachedEvents(cacheKey);
        if (cachedOpt.isPresent()) {
            return cachedOpt.get();
        }

        // 2. Request Coalescing (Singleflight)
        CompletableFuture<DiscoverEventsResult> inFlight = inFlightEvents.computeIfAbsent(cacheKey, key -> CompletableFuture.supplyAsync(() -> {
            return executeEventsWorkflow(dto, city, cacheKey);
        }, discoveryExecutor));

        try {
            return inFlight.join();
        } catch (Exception ex) {
            log.error("[Events] Falha ao descobrir eventos em '{}': {}", city, ex.getMessage(), ex);
            return new DiscoverEventsResult("Agenda cultural em " + city, "Sugestões de eventos", List.of());
        } finally {
            inFlightEvents.remove(cacheKey, inFlight);
        }
    }

    private DiscoverEventsResult executeEventsWorkflow(DiscoverEventsDto dto, String city, String cacheKey) {
        LocalDate now = LocalDate.now();
        String dateLabel = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")));
        String mesAno = now.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")));

        String webContext = groqClient.fetchWebContext(city, List.of("agenda cultural shows eventos feiras gastronomia festival"), mesAno);

        String systemPrompt = promptTemplateService.getTemplate("system-prompt");
        String userPrompt = promptTemplateService.render("events-user-prompt", Map.of(
                "city", city,
                "dateLabel", dateLabel,
                "webContext", webContext != null ? webContext : ""
        ));

        DiscoverEventsResult result = groqClient.callGroqJson(systemPrompt, userPrompt, DiscoverEventsResult.class, 0.35, 1600);
        DiscoverEventsResult enriched = enrichEvents(result, city);

        String topEvent = enriched.getEventos() != null && !enriched.getEventos().isEmpty()
                ? enriched.getEventos().get(0).getTitulo()
                : "none";

        activityLog.publishRecommendation(new RecommendationEvent(
                "EVENTS_DISCOVERED",
                null,
                null,
                List.of(),
                null,
                city,
                enriched.getEventos() != null ? enriched.getEventos().size() : 0,
                topEvent,
                Instant.now()
        ));

        recommendationCacheService.putEvents(cacheKey, city, enriched, Duration.ofHours(4));

        return enriched;
    }

    public RecommendationResult recommendFromHistory(PersonalizedRecommendDto dto) {
        String rawCity = InputSanitizer.sanitizeCityOrCountry(dto.city(), 100);
        final String city = (rawCity == null || rawCity.isBlank()) ? "Fortaleza" : rawCity;

        String rawCountry = InputSanitizer.sanitizeCityOrCountry(dto.country(), 100);
        final String country = (rawCountry == null || rawCountry.isBlank()) ? "Brasil" : rawCountry;

        String region = InputSanitizer.sanitizeCityOrCountry(dto.region(), 100);
        String userId = InputSanitizer.sanitizePlaceId(dto.userId(), 100);

        int maxResults = locationSettingsService != null ? locationSettingsService.getEffectiveMaxResults(city) : 18;

        final Double radiusKm = dto.radiusKm() != null ? Math.min(Math.max(dto.radiusKm(), 1.0), 100.0) : 15.0;
        CityAnchor.Center center = cityAnchor.resolve(city, region, country, dto.latitude(), dto.longitude());
        final Double lat = center != null ? center.latitude() : (dto != null ? dto.latitude() : null);
        final Double lng = center != null ? center.longitude() : (dto != null ? dto.longitude() : null);
        Set<String> dismissed = placePreferences.loadDismissed(userId);

        List<Checkin> checkins = (userId != null && !userId.isBlank())
                ? checkinRepository.findByUserIdOrderByVisitedAtDesc(userId)
                : Collections.emptyList();

        List<UserPlaceLike> userLikes = (userId != null && !userId.isBlank())
                ? placePreferences.getUserLikes(userId)
                : Collections.emptyList();

        Set<String> visitedNames = new HashSet<>();
        StringBuilder historySummary = new StringBuilder();
        List<String> searchKeywords = new ArrayList<>();

        if (!checkins.isEmpty()) {
            historySummary.append("HISTÓRICO DE CHECK-INS E VISITAS:\n");
            for (Checkin c : checkins) {
                if (c.getPlaceName() != null && !c.getPlaceName().isBlank()) {
                    visitedNames.add(c.getPlaceName().trim().toLowerCase(Locale.ROOT));
                }
                historySummary.append("- ").append(c.getPlaceName());
                if (c.getPlaceType() != null && !c.getPlaceType().isBlank()) {
                    historySummary.append(" (Tipo: ").append(c.getPlaceType()).append(")");
                    if (!searchKeywords.contains(c.getPlaceType())) {
                        searchKeywords.add(c.getPlaceType());
                    }
                }
                if (Boolean.TRUE.equals(c.getLiked())) {
                    historySummary.append(" | [Aprovado / Curtiu]");
                }
                if (c.getNotes() != null && !c.getNotes().isBlank()) {
                    historySummary.append(" | Anotação: \"").append(c.getNotes()).append("\"");
                }
                historySummary.append("\n");
            }
        }

        if (!userLikes.isEmpty()) {
            historySummary.append("\nLUGARES CURTIDOS PELO USUÁRIO:\n");
            for (UserPlaceLike l : userLikes) {
                if (l.getPlaceName() != null && !l.getPlaceName().isBlank()) {
                    visitedNames.add(l.getPlaceName().trim().toLowerCase(Locale.ROOT));
                }
                historySummary.append("- ").append(l.getPlaceName());
                if (l.getPlaceType() != null && !l.getPlaceType().isBlank()) {
                    historySummary.append(" (Tipo: ").append(l.getPlaceType()).append(")");
                    if (!searchKeywords.contains(l.getPlaceType())) {
                        searchKeywords.add(l.getPlaceType());
                    }
                }
                historySummary.append(" | [Curtiu]\n");
            }
        }

        String atmosphericText = "";
        if (nasaAtmosphericService != null) {
            try {
                NasaAtmosphericService.AtmosphericSnapshot snap = nasaAtmosphericService.getAtmosphericSnapshot(lat, lng, city);
                if (snap != null && snap.promptSummary() != null) {
                    atmosphericText = "\n" + snap.promptSummary() + "\n";
                }
            } catch (Exception ignored) {}
        }

        Map<String, GooglePlacesDiscoveryService.DiscoveredPlace> placeMap = new LinkedHashMap<>();

        if (googlePlacesDiscoveryService.isConfigured()) {
            List<String> queries = new ArrayList<>();
            if (!searchKeywords.isEmpty()) {
                for (String kw : searchKeywords.stream().limit(4).toList()) {
                    queries.add("melhores " + kw + " em " + city);
                }
            } else {
                queries.add("melhores cafeterias especiais em " + city);
                queries.add("melhores restaurantes e bistros autorais em " + city);
                queries.add("melhores bares de coquetelaria em " + city);
            }

            List<CompletableFuture<List<GooglePlacesDiscoveryService.DiscoveredPlace>>> futures = queries.stream()
                    .map(q -> CompletableFuture.supplyAsync(
                            () -> googlePlacesDiscoveryService.searchPlaces(q, lat, lng, radiusKm, city, country, 15),
                            discoveryExecutor
                    ))
                    .toList();

            try {
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                        .get(1500, TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {}

            for (CompletableFuture<List<GooglePlacesDiscoveryService.DiscoveredPlace>> f : futures) {
                try {
                    if (f.isDone() && !f.isCompletedExceptionally()) {
                        List<GooglePlacesDiscoveryService.DiscoveredPlace> found = f.getNow(List.of());
                        if (found != null) {
                            for (GooglePlacesDiscoveryService.DiscoveredPlace p : found) {
                                String normName = p.displayName().trim().toLowerCase(Locale.ROOT);
                                if (visitedNames.contains(normName)) {
                                    continue;
                                }
                                String key = p.placeId() != null && !p.placeId().isBlank()
                                        ? p.placeId()
                                        : imageEnrichmentService.normalizeText(p.displayName());
                                placeMap.putIfAbsent(key, p);
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        keepInCity(placeMap, center, radiusKm, city, dismissed, null, null);
        List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces = new ArrayList<>(placeMap.values());

        StringBuilder groundingContext = new StringBuilder();
        if (!livePlaces.isEmpty()) {
            groundingContext.append("\n=== CANDIDATOS DO GOOGLE MAPS NÃO VISITADOS ===\n");
            int count = 0;
            for (GooglePlacesDiscoveryService.DiscoveredPlace p : livePlaces) {
                if (count++ >= maxResults) break;
                groundingContext.append("- Nome: ").append(p.displayName())
                        .append(" | Endereço: ").append(p.formattedAddress())
                        .append(" | Nota: ").append(p.rating() != null ? p.rating() : "sem dado")
                        .append(" | Tipo: ").append(p.primaryType())
                        .append("\n");
            }
            groundingContext.append("=== FIM DOS CANDIDATOS ===\n");
        }

        String topVisited = checkins.stream()
                .map(Checkin::getPlaceName)
                .filter(Objects::nonNull)
                .limit(2)
                .reduce((a, b) -> a + " e " + b)
                .orElse("suas preferências");

        String systemPrompt = promptTemplateService.getTemplate("system-prompt");
        String promptInstruction;
        if (!checkins.isEmpty() || !userLikes.isEmpty()) {
            promptInstruction = """
                Cidade: %s, %s
                %s
                HISTÓRICO REAL DE VISITAS E LUGARES CURTIDOS PELO USUÁRIO:
                %s

                CANDIDATOS REAIS DO GOOGLE MAPS:
                %s

                INSTRUÇÃO:
                Com base nos lugares que o usuário já visitou e curtiu, recomende até %d NOVOS lugares INÉDITOS em %s que combinem com a vibe, o estilo e as condições do momento.
                É EXPRESSAMENTE PROIBIDO sugerir qualquer lugar que o usuário já visitou (%s).
                No campo 'titulo', use algo charmoso como 'Descobertas sob medida para você'.
                No campo 'subtitulo', mencione 'Inspirado nas suas preferências e no clima do momento'.
                No campo 'descricao' de cada lugar, explique em 1 ou 2 frases a conexão sensorial com o que ele curtiu ou com a atmosfera atual.
                Retorne estritamente o JSON com 'titulo', 'subtitulo' e lista de 'lugares'.
                """.formatted(city, country, atmosphericText, historySummary.toString(), groundingContext.toString(), maxResults, city, String.join(", ", visitedNames));
        } else {
            promptInstruction = """
                Cidade: %s, %s
                %s
                CANDIDATOS REAIS DO GOOGLE MAPS:
                %s

                INSTRUÇÃO:
                O usuário está iniciando o seu passaporte e diário de experiências no Unbora.
                Recomende até %d experiências icônicas, charmosas e bem avaliadas em %s (cafés especiais, gastronomia acolhedora, cultura e bares elegantes), alinhadas com as condições atmosféricas do momento.
                No campo 'titulo', use 'Novas Descobertas na Cidade'.
                No campo 'subtitulo', use 'Curadoria especial para começar o seu passaporte'.
                Retorne estritamente o JSON com 'titulo', 'subtitulo' e lista de 'lugares'.
                """.formatted(city, country, atmosphericText, groundingContext.toString(), maxResults, city);
        }

        RecommendationResult result;
        try {
            boolean hasLive = !livePlaces.isEmpty();
            int maxTokens = Math.max(1600, Math.min(4000, maxResults * 140));
            result = groqClient.callGroqJson(
                    systemPrompt,
                    promptInstruction,
                    RecommendationResult.class,
                    0.3,
                    maxTokens,
                    Duration.ofSeconds(12),
                    4
            );
        } catch (Exception e) {
            log.warn("[PersonalizedRecommend] Groq falhou — lista via Google Places: {}", e.getMessage());
            result = recommendationFromLivePlaces(
                    "Descobertas para Você",
                    "Com base no seu perfil em " + city,
                    livePlaces,
                    maxResults
            );
        }

        if (result == null || result.getLugares() == null || result.getLugares().isEmpty()) {
            result = recommendationFromLivePlaces(
                    "Descobertas para Você",
                    "Com base no seu perfil em " + city,
                    livePlaces,
                    maxResults
            );
        }

        RecommendationResult enriched = enrichPlaces(result, city, country, lat, lng, livePlaces);
        enriched = appendMissingLivePlaces(enriched, livePlaces, city, maxResults);
        retainInCity(enriched, center, radiusKm, city, dismissed, null, null);
        supplementMissingPlaces(enriched, livePlaces, city, country, lat, lng, maxResults, center, radiusKm, null, null);
        fillMissingMapsPhotos(enriched, city, lat, lng);
        ensurePhotographedPlaces(enriched, livePlaces, maxResults);
        sponsoredSlots.injectSponsoredPlaces(enriched, city, null, List.of(), "personalizado", maxResults);

        String topPlace = enriched.getLugares() != null && !enriched.getLugares().isEmpty()
                ? enriched.getLugares().get(0).getNome()
                : "none";

        outgoing.resolveOutgoingPhotos(enriched);
        outgoing.ensureMapsLinks(enriched, city);

        activityLog.publishRecommendation(new RecommendationEvent(
                "PERSONALIZED_RECOMMENDATION_GENERATED",
                userId,
                null,
                searchKeywords,
                null,
                city,
                enriched.getLugares() != null ? enriched.getLugares().size() : 0,
                topPlace,
                Instant.now()
        ));

        return enriched;
    }

    private void keepInCity(
            Map<String, GooglePlacesDiscoveryService.DiscoveredPlace> placeMap,
            CityAnchor.Center center,
            double radiusKm,
            String city,
            Set<String> dismissed,
            List<ActivityItemDto> activities,
            Double budgetReais
    ) {
        placeMap.entrySet().removeIf(entry -> {
            GooglePlacesDiscoveryService.DiscoveredPlace place = entry.getValue();
            if (PlaceFilters.isDismissed(dismissed, place.placeId(), place.displayName())) return true;
            if (placeBanService.blocked(place.placeId(), place.displayName())) return true;
            if (!cityAnchor.contains(center, radiusKm, place.latitude(), place.longitude(), place.formattedAddress(), city)) {
                return true;
            }
            if (!PlaceFilters.matchesActivities(PlaceFilters.placeHaystack(place), activities)) return true;
            return !PlaceFilters.fitsBudget(place.priceLevel(), budgetReais);
        });
    }

    private void retainInCity(
            RecommendationResult result,
            CityAnchor.Center center,
            double radiusKm,
            String city,
            Set<String> dismissed,
            List<ActivityItemDto> activities,
            Double budgetReais
    ) {
        if (result == null || result.getLugares() == null) return;
        List<PlaceDto> kept = new ArrayList<>();
        for (PlaceDto place : result.getLugares()) {
            if (PlaceFilters.isDismissed(dismissed, place.getPlaceId(), place.getNome())) continue;
            if (placeBanService.blocked(place.getPlaceId(), place.getNome())) continue;
            if (!cityAnchor.contains(center, radiusKm, place.getLatitude(), place.getLongitude(), place.getEndereco(), city)) continue;
            String hay = PlaceFilters.fold((place.getNome() == null ? "" : place.getNome()) + " "
                    + (place.getTipo() == null ? "" : place.getTipo()) + " "
                    + (place.getCategoryTag() == null ? "" : place.getCategoryTag()));
            if (!PlaceFilters.matchesActivities(hay, activities)) continue;
            if (!PlaceFilters.fitsBudget(place.getPriceLevel(), budgetReais)) continue;
            kept.add(place);
        }
        result.setLugares(kept);
    }

    private RecommendationResult enrichPlaces(
            RecommendationResult result,
            String city,
            String country,
            Double latitude,
            Double longitude,
            List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces
    ) {
        if (result == null || result.getLugares() == null) {
            return new RecommendationResult("Destaques para você", "Sugestões para seu momento", List.of());
        }

        List<PlaceDto> enriched = new ArrayList<>();
        ImageEnrichmentService.BatchSession batch = new ImageEnrichmentService.BatchSession();
        final String effectiveAddressSuffix = city + ", " + country;

        List<PlaceDto> sourcePlaces = result.getLugares();
        List<CompletableFuture<PlaceDto>> futures = new ArrayList<>();
        for (int i = 0; i < sourcePlaces.size(); i++) {
            final int index = i;
            PlaceDto place = sourcePlaces.get(i);
            futures.add(CompletableFuture.supplyAsync(() -> {
                String address = place.getEndereco() != null ? place.getEndereco() : effectiveAddressSuffix;

                GooglePlacesDiscoveryService.DiscoveredPlace matched = null;
                if (livePlaces != null) {
                    for (GooglePlacesDiscoveryService.DiscoveredPlace lp : livePlaces) {
                        if (imageEnrichmentService.calculateNameSimilarity(place.getNome(), lp.displayName()) >= 0.4) {
                            matched = lp;
                            break;
                        }
                    }
                }

                ImageSubjectClassifier.Kind imageKind = imageSubjectClassifier.classify(
                        place.getNome(),
                        place.getTipo(),
                        place.getCategoryTag()
                );
                boolean culturalEvent = matched == null
                        && imageKind == ImageSubjectClassifier.Kind.CULTURAL_EVENT;

                if (matched != null) {
                    if (matched.googleMapsUri() != null && !matched.googleMapsUri().isBlank()) {
                        place.setGoogleMapsUri(matched.googleMapsUri());
                    }
                    if (matched.placeId() != null) place.setPlaceId(matched.placeId());
                    if (matched.latitude() != null) place.setLatitude(matched.latitude());
                    if (matched.longitude() != null) place.setLongitude(matched.longitude());
                    if (matched.rating() != null && matched.rating() > 0) place.setNota(matched.rating());
                    if (matched.openNow() != null) place.setOpenNow(matched.openNow());
                    if (matched.priceLevel() != null) place.setPriceLevel(matched.priceLevel());
                    if (matched.userRatingCount() != null) place.setUserRatingCount(matched.userRatingCount());
                    if (place.getTipo() == null || place.getTipo().isBlank()) {
                        place.setTipo(PlaceCards.humanizePlaceType(matched.primaryType()));
                    }
                    if (place.getCategoryTag() == null || place.getCategoryTag().isBlank()) {
                        place.setCategoryTag(PlaceCards.categoryForPlaceType(matched.primaryType()));
                    }
                }

                if (place.getGoogleMapsUri() == null || place.getGoogleMapsUri().isBlank()) {
                    String query = (place.getNome() != null ? place.getNome() : "") + " "
                            + (place.getEndereco() != null && !place.getEndereco().isBlank() ? place.getEndereco() : effectiveAddressSuffix);
                    place.setGoogleMapsUri("https://www.google.com/maps/search/?api=1&query="
                            + URLEncoder.encode(query.trim(), StandardCharsets.UTF_8));
                }

                if (culturalEvent) {
                    place.setImagem(null);
                    String photo = imageEnrichmentService.fetchEventImage(
                            place.getNome(),
                            address,
                            city,
                            place.getTipo(),
                            place.getVisualQuery(),
                            place.getCategoryTag(),
                            batch
                    );
                    place.setImagem(photo);
                    place.setImagemIlustrativa(
                            photo != null && imageEnrichmentService.isIllustrativeImageUrl(photo)
                    );
                } else {
                    boolean isDestaque = Boolean.TRUE.equals(place.getDestaque()) || (index == 0);
                    applyMapsPhoto(place, matched, address, city, latitude, longitude, batch, isDestaque);
                }

                if (place.getIcone() == null || place.getIcone().isBlank()) place.setIcone("");
                return place;
            }, discoveryExecutor));
        }

        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .get(4000, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {}

        for (int i = 0; i < futures.size(); i++) {
            CompletableFuture<PlaceDto> f = futures.get(i);
            PlaceDto original = sourcePlaces.get(i);
            try {
                if (f.isDone() && !f.isCompletedExceptionally()) {
                    PlaceDto p = f.getNow(null);
                    enriched.add(p != null ? p : original);
                } else {
                    if (original.getImagem() == null || original.getImagem().isBlank()) {
                        original.setImagem(imageEnrichmentService.getCuratedFallback(original.getCategoryTag(), original.getNome()));
                        original.setImagemIlustrativa(true);
                    }
                    if (original.getIcone() == null || original.getIcone().isBlank()) original.setIcone("");
                    enriched.add(original);
                }
            } catch (Exception e) {
                enriched.add(original);
            }
        }

        result.setLugares(enriched);
        return result;
    }

    /** Lugares físicos: busca Google Maps e usa fallback temático se não houver foto no Maps. */
    private void applyMapsPhoto(
            PlaceDto place,
            GooglePlacesDiscoveryService.DiscoveredPlace matched,
            String address,
            String city,
            Double latitude,
            Double longitude,
            ImageEnrichmentService.BatchSession batch,
            boolean isDestaque
    ) {
        String mapsPhoto = OutgoingPlaces.isGoogleMapsPhotoUrl(place.getImagem()) ? place.getImagem() : null;
        if (mapsPhoto == null && matched != null && matched.photoUrl() != null && !matched.photoUrl().isBlank()) {
            batch.claim(matched.photoUrl());
            mapsPhoto = matched.photoUrl();
        }

        if (!OutgoingPlaces.isGoogleMapsPhotoUrl(mapsPhoto) && isDestaque) {
            String fetched = imageEnrichmentService.fetchPlaceImage(
                    place.getNome(),
                    address,
                    place.getTipo(),
                    place.getVisualQuery(),
                    place.getCategoryTag(),
                    city,
                    latitude != null ? latitude : place.getLatitude(),
                    longitude != null ? longitude : place.getLongitude(),
                    batch
            );
            if (OutgoingPlaces.isGoogleMapsPhotoUrl(fetched)) {
                mapsPhoto = fetched;
            } else {
                mapsPhoto = null;
            }
        }

        if (mapsPhoto != null && !mapsPhoto.isBlank()) {
            place.setImagem(mapsPhoto);
            place.setImagemIlustrativa(false);
        } else {
            String category = place.getCategoryTag() != null ? place.getCategoryTag() : place.getTipo();
            String fallback = imageEnrichmentService.getCuratedFallback(category, place.getNome(), batch);
            place.setImagem(fallback);
            place.setImagemIlustrativa(true);
        }
    }

    /**
     * A IA pode devolver 24 nomes sem foto e impedir a entrada dos lugares do mapa.
     * Copia a foto do candidato correspondente e abre espaço para os que já têm imagem.
     */
    private void ensurePhotographedPlaces(
            RecommendationResult result,
            List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces,
            int maxResults
    ) {
        if (result == null) return;
        List<PlaceDto> current = result.getLugares() != null
                ? new ArrayList<>(result.getLugares())
                : new ArrayList<>();
        if (livePlaces != null) {
            for (PlaceDto place : current) {
                if (hasRealPhoto(place)) continue;
                for (GooglePlacesDiscoveryService.DiscoveredPlace live : livePlaces) {
                    if (live.photoUrl() == null || live.photoUrl().isBlank() || !samePlace(place, live)) continue;
                    place.setImagem(live.photoUrl());
                    place.setImagemIlustrativa(false);
                    if (place.getPlaceId() == null || place.getPlaceId().isBlank()) place.setPlaceId(live.placeId());
                    if (place.getGoogleMapsUri() == null || place.getGoogleMapsUri().isBlank()) {
                        place.setGoogleMapsUri(live.googleMapsUri());
                    }
                    break;
                }
            }
            for (GooglePlacesDiscoveryService.DiscoveredPlace live : livePlaces) {
                if (live.photoUrl() == null || live.photoUrl().isBlank()) continue;
                boolean present = false;
                for (PlaceDto place : current) {
                    if (samePlace(place, live)) {
                        present = true;
                        break;
                    }
                }
                if (!present) current.add(cards.toPlaceDto(live, current.isEmpty()));
            }
        }
        current.sort((left, right) -> Boolean.compare(hasRealPhoto(right), hasRealPhoto(left)));
        int targetMax = maxResults > 0 ? maxResults : 24;
        if (current.size() > targetMax) current = new ArrayList<>(current.subList(0, targetMax));
        for (PlaceDto p : current) {
            if (p.getImagem() == null || p.getImagem().isBlank()) {
                String cat = p.getCategoryTag() != null ? p.getCategoryTag() : p.getTipo();
                p.setImagem(imageEnrichmentService.getCuratedFallback(cat, p.getNome()));
                p.setImagemIlustrativa(true);
            }
        }
        result.setLugares(current);
    }

    private boolean samePlace(PlaceDto place, GooglePlacesDiscoveryService.DiscoveredPlace live) {
        if (place.getPlaceId() != null && live.placeId() != null
                && !place.getPlaceId().isBlank() && place.getPlaceId().equals(live.placeId())) {
            return true;
        }
        return imageEnrichmentService.calculateNameSimilarity(place.getNome(), live.displayName()) >= 0.45;
    }

    private static boolean hasRealPhoto(PlaceDto place) {
        return place.getImagem() != null && !place.getImagem().isBlank() && !Boolean.TRUE.equals(place.getImagemIlustrativa());
    }

    /** Completa lugares ainda sem foto do Maps (ex.: anexados depois do enrich). */
    private void fillMissingMapsPhotos(
            RecommendationResult result,
            String city,
            Double latitude,
            Double longitude
    ) {
        if (result == null || result.getLugares() == null || result.getLugares().isEmpty()) return;
        ImageEnrichmentService.BatchSession batch = new ImageEnrichmentService.BatchSession();
        for (PlaceDto place : result.getLugares()) {
            if (OutgoingPlaces.isGoogleMapsPhotoUrl(place.getImagem())) {
                batch.claim(place.getImagem());
            }
        }
        for (int i = 0; i < result.getLugares().size(); i++) {
            PlaceDto place = result.getLugares().get(i);
            if (OutgoingPlaces.isGoogleMapsPhotoUrl(place.getImagem())) continue;

            ImageSubjectClassifier.Kind kind = imageSubjectClassifier.classify(
                    place.getNome(), place.getTipo(), place.getCategoryTag());
            if (kind == ImageSubjectClassifier.Kind.CULTURAL_EVENT
                    && Boolean.TRUE.equals(place.getImagemIlustrativa())) {
                continue;
            }
            if (kind == ImageSubjectClassifier.Kind.CULTURAL_EVENT
                    && place.getPlaceId() == null
                    && !OutgoingPlaces.isGoogleMapsPhotoUrl(place.getImagem())
                    && place.getImagem() != null
                    && !place.getImagem().isBlank()) {
                continue;
            }

            boolean isDestaque = Boolean.TRUE.equals(place.getDestaque()) || (i == 0);
            if (isDestaque) {
                String address = place.getEndereco() != null ? place.getEndereco() : city;
                applyMapsPhoto(place, null, address, city, latitude, longitude, batch, true);
            } else {
                if (place.getImagem() == null || place.getImagem().isBlank()) {
                    String category = place.getCategoryTag() != null ? place.getCategoryTag() : place.getTipo();
                    place.setImagem(imageEnrichmentService.getCuratedFallback(category, place.getNome(), batch));
                    place.setImagemIlustrativa(true);
                }
            }
        }
    }

    private DiscoverEventsResult enrichEvents(DiscoverEventsResult result, String city) {
        if (result == null || result.getEventos() == null) {
            return new DiscoverEventsResult("Agenda em " + city, "Sugestões da IA", List.of());
        }

        ImageEnrichmentService.BatchSession batch = new ImageEnrichmentService.BatchSession();
        List<AiEventDto> enriched = new ArrayList<>();
        for (AiEventDto event : result.getEventos()) {
            String photo = imageEnrichmentService.fetchEventImage(
                    event.getTitulo(),
                    event.getLocal(),
                    city,
                    event.getTipo(),
                    event.getVisualQuery(),
                    event.getCategoryTag(),
                    batch
            );
            event.setImagem(photo);
            event.setImagemIlustrativa(
                    photo != null && imageEnrichmentService.isIllustrativeImageUrl(photo)
            );
            enriched.add(event);
        }

        result.setEventos(enriched);
        return result;
    }

    private List<String> buildTargetedPlacesQueries(RecommendDto dto, String city, int maxResults) {
        List<String> queries = new ArrayList<>();
        String mood = PlaceFilters.fold(dto.humor());
        String company = PlaceFilters.fold(dto.sentir());
        if (dto.activities() != null) {
            for (ActivityItemDto activity : dto.activities()) {
                String rawHint = activity.searchHint() != null && !activity.searchHint().isBlank()
                        ? activity.searchHint()
                        : activity.label();
                if (rawHint == null || rawHint.isBlank()) continue;

                // Divide searchHints complexos como "restaurantes, bistrôs, almoço e jantar" em termos simples
                List<String> terms = Arrays.stream(rawHint.split("[,;]|\\be\\b"))
                        .map(String::trim)
                        .filter(s -> !s.isBlank() && s.length() >= 3)
                        .toList();

                if (terms.isEmpty()) {
                    terms = List.of(rawHint.trim());
                }

                // Gera queries naturais que funcionam tanto em metropoles quanto em cidades menores
                for (int i = 0; i < Math.min(2, terms.size()); i++) {
                    String term = terms.get(i);
                    queries.add(term + " em " + city);
                    queries.add("melhores " + term + " em " + city);
                }

                String primaryTerm = terms.get(0);
                if (mood.contains("relax") || mood.contains("paz")) {
                    queries.add(primaryTerm + " aconchegantes em " + city);
                } else if (mood.contains("animad") || mood.contains("energia")) {
                    queries.add(primaryTerm + " badalados em " + city);
                } else if (company.contains("a dois") || company.contains("encontro")) {
                    queries.add(primaryTerm + " romanticos em " + city);
                }
            }
        }
        if (queries.isEmpty()) {
            queries.add("melhores restaurantes em " + city);
            queries.add("melhores bares em " + city);
            queries.add("lugares famosos para sair em " + city);
        }
        int queryLimit = 2;
        return queries.stream().distinct().limit(queryLimit).toList();
    }

    private List<String> buildSearchPlacesQueries(String query, String city, int maxResults) {
        String q = query != null ? query.trim() : "";
        List<String> queries = new ArrayList<>();
        queries.add(q + " em " + city);
        queries.add("melhores " + q + " em " + city);
        queries.add(q);

        int queryLimit = 2;
        return queries.stream().distinct().limit(queryLimit).toList();
    }

    /** Monta resultado só com Places quando a IA falha ou devolve lista vazia. */
    private RecommendationResult recommendationFromLivePlaces(
            String title,
            String subtitle,
            List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces,
            int maxResults
    ) {
        List<PlaceDto> lugares = new ArrayList<>();
        int targetMax = maxResults > 0 ? maxResults : 24;
        if (livePlaces != null) {
            int i = 0;
            for (GooglePlacesDiscoveryService.DiscoveredPlace p : livePlaces) {
                if (i >= targetMax) break;
                lugares.add(cards.toPlaceDto(p, i == 0));
                i++;
            }
        }
        return new RecommendationResult(title, subtitle, lugares);
    }

    /**
     * Completa a lista da IA com candidatos do Google Places que faltaram
     * (JSON truncado / modelo resumiu demais).
     */
    private RecommendationResult appendMissingLivePlaces(
            RecommendationResult result,
            List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces,
            String city,
            int maxResults
    ) {
        int targetMax = maxResults > 0 ? maxResults : 24;
        if (result == null) {
            return recommendationFromLivePlaces("Sugestões", "Lista em " + city, livePlaces, targetMax);
        }
        if (livePlaces == null || livePlaces.isEmpty()) {
            return result;
        }

        List<PlaceDto> current = result.getLugares() != null
                ? new ArrayList<>(result.getLugares())
                : new ArrayList<>();

        for (GooglePlacesDiscoveryService.DiscoveredPlace lp : livePlaces) {
            if (current.size() >= targetMax) break;
            boolean already = false;
            for (PlaceDto existing : current) {
                if (imageEnrichmentService.calculateNameSimilarity(existing.getNome(), lp.displayName()) >= 0.45) {
                    already = true;
                    break;
                }
            }
            if (!already) {
                current.add(cards.toPlaceDto(lp, false));
            }
        }

        if (current.size() > targetMax) {
            current = new ArrayList<>(current.subList(0, targetMax));
        }

        result.setLugares(current);
        if (result.getSubtitulo() == null || result.getSubtitulo().isBlank()) {
            result.setSubtitulo(current.size() + " opções em " + city);
        }
        log.info("[Places] Lista completa: {} lugares (IA + Google Maps, limite={})", current.size(), targetMax);
        return result;
    }

    /**
     * Se a lista ainda tiver menos que maxResults, complementa com candidatos de livePlaces,
     * catalogo local pgvector ou busca direta no Google Places para atingir o total configurado.
     */
    private void supplementMissingPlaces(
            RecommendationResult result,
            List<GooglePlacesDiscoveryService.DiscoveredPlace> livePlaces,
            String city,
            String country,
            Double lat,
            Double lng,
            int maxResults,
            CityAnchor.Center center,
            Double radiusKm,
            Double budgetReais,
            List<ActivityItemDto> activities
    ) {
        if (result == null || result.getLugares() == null) return;
        List<PlaceDto> current = result.getLugares();
        int targetMax = maxResults > 0 ? maxResults : 24;
        if (current.size() >= targetMax) return;

        // 1. Tenta usar os livePlaces coletados que ainda nao entraram
        if (livePlaces != null) {
            for (GooglePlacesDiscoveryService.DiscoveredPlace lp : livePlaces) {
                if (current.size() >= targetMax) break;
                boolean already = current.stream().anyMatch(p ->
                        imageEnrichmentService.calculateNameSimilarity(p.getNome(), lp.displayName()) >= 0.45);
                if (!already) {
                    current.add(cards.toPlaceDto(lp, false));
                }
            }
        }

        // 2. Se ainda faltar, busca do catalogo local pgvector se disponivel
        if (current.size() < targetMax && placeEmbeddingRepository != null && embeddingService != null) {
            try {
                String vector = embeddingService.getEmbeddingVectorString("melhores lugares " + city);
                List<PlaceEmbeddingProjection> projs = placeEmbeddingRepository.findSimilarPlaces(city, vector, targetMax);
                if (projs != null) {
                    for (PlaceEmbeddingProjection proj : projs) {
                        if (current.size() >= targetMax) break;
                        boolean already = current.stream().anyMatch(p ->
                                imageEnrichmentService.calculateNameSimilarity(p.getNome(), proj.getName()) >= 0.45);
                        if (!already) {
                            GooglePlacesDiscoveryService.DiscoveredPlace dp = cards.projectionToDiscoveredPlace(proj);
                            current.add(cards.toPlaceDto(dp, false));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // 3. Se ainda faltar e for crítico (< 12) e Google Places estiver configurado, faz no máximo 1 busca complementar rápida
        if (current.size() < Math.min(12, targetMax) && googlePlacesDiscoveryService != null && googlePlacesDiscoveryService.isConfigured()) {
            try {
                String extraQuery = "melhores restaurantes e cafés em " + city;
                List<GooglePlacesDiscoveryService.DiscoveredPlace> found =
                        googlePlacesDiscoveryService.searchPlaces(extraQuery, lat, lng, radiusKm != null ? radiusKm : 30.0, city, country, targetMax - current.size());
                if (found != null) {
                    for (GooglePlacesDiscoveryService.DiscoveredPlace dp : found) {
                        if (current.size() >= targetMax) break;
                        boolean already = current.stream().anyMatch(p ->
                                imageEnrichmentService.calculateNameSimilarity(p.getNome(), dp.displayName()) >= 0.45);
                        if (!already) {
                            current.add(cards.toPlaceDto(dp, false));
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("[Recommend] Falha na busca complementar do Places: {}", ex.getMessage());
            }
        }

        if (current.size() > targetMax) {
            result.setLugares(new ArrayList<>(current.subList(0, targetMax)));
        } else {
            result.setLugares(current);
        }
    }

    /**
     * Suplementa snapshots legados (salvos com poucos lugares) para atingir ate 24 opcoes reais.
     */
    private void supplementSnapshot(RecommendationResult res, String snapshotId) {
        if (res == null || res.getLugares() == null) return;
        List<PlaceDto> places = new ArrayList<>(res.getLugares());
        int targetMax = 24;
        if (places.size() >= targetMax) return;

        String city = "São Paulo";
        if (!places.isEmpty()) {
            for (PlaceDto p : places) {
                if (p.getEndereco() != null && !p.getEndereco().isBlank()) {
                    String addr = p.getEndereco();
                    if (addr.contains("—")) {
                        String after = addr.substring(addr.lastIndexOf("—") + 1).trim();
                        if (!after.isBlank()) {
                            city = after.split(",")[0].trim();
                            break;
                        }
                    } else if (addr.contains(",")) {
                        String[] parts = addr.split(",");
                        if (parts.length >= 2) {
                            city = parts[parts.length - 1].trim();
                            break;
                        }
                    }
                }
            }
        }
        if (res.getSubtitulo() != null && res.getSubtitulo().contains(" em ")) {
            String sub = res.getSubtitulo();
            city = sub.substring(sub.lastIndexOf(" em ") + 4).trim();
        }

        log.info("[Snapshot] Suplementando snapshot '{}' (atual={} lugares, meta={}) para cidade '{}'",
                snapshotId, places.size(), targetMax, city);

        CityAnchor.Center center = null;
        try {
            center = cityAnchor.resolve(city, null, null, null, null);
        } catch (Exception ignored) {}
        Double lat = center != null ? center.latitude() : null;
        Double lng = center != null ? center.longitude() : null;

        List<GooglePlacesDiscoveryService.DiscoveredPlace> extra = new ArrayList<>();
        if (googlePlacesDiscoveryService != null && googlePlacesDiscoveryService.isConfigured()) {
            try {
                List<String> queries = List.of(
                        "melhores restaurantes em " + city,
                        "cafes especiais em " + city,
                        "bares e bistros em " + city,
                        "pontos turisticos e cultura em " + city
                );
                for (String q : queries) {
                    if (places.size() + extra.size() >= targetMax) break;
                    List<GooglePlacesDiscoveryService.DiscoveredPlace> found =
                            googlePlacesDiscoveryService.searchPlaces(q, lat, lng, 35.0, city, "Brasil", 20);
                    if (found != null) {
                        for (GooglePlacesDiscoveryService.DiscoveredPlace dp : found) {
                            if (places.size() + extra.size() >= targetMax) break;
                            boolean exists = places.stream().anyMatch(existing ->
                                    imageEnrichmentService.calculateNameSimilarity(existing.getNome(), dp.displayName()) >= 0.45);
                            boolean inExtra = extra.stream().anyMatch(ex ->
                                    imageEnrichmentService.calculateNameSimilarity(ex.displayName(), dp.displayName()) >= 0.45);
                            if (!exists && !inExtra) {
                                extra.add(dp);
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("[Snapshot] Erro ao buscar complementos no Google Places: {}", ex.getMessage());
            }
        }

        for (GooglePlacesDiscoveryService.DiscoveredPlace dp : extra) {
            if (places.size() >= targetMax) break;
            places.add(cards.toPlaceDto(dp, false));
        }

        res.setLugares(places);
        outgoing.resolveOutgoingPhotos(res);
        outgoing.ensureMapsLinks(res, city);

        try {
            if (recommendationCacheService != null) {
                recommendationCacheService.putRecommendation(snapshotId, "RECOMMEND", city, res, Duration.ofDays(7));
            }
        } catch (Exception ex) {
            log.warn("[Snapshot] Erro ao atualizar snapshot persistente: {}", ex.getMessage());
        }
    }

    private RecommendationResult prepareCachedResult(
            RecommendationResult cached,
            Set<String> dismissed,
            String city,
            String humor,
            List<String> activities,
            String visualQuery,
            int maxResults
    ) {
        if (cached == null) return null;
        List<PlaceDto> places = new ArrayList<>();
        if (cached.getLugares() != null) {
            for (PlaceDto p : cached.getLugares()) {
                if (p == null || p.getNome() == null) continue;
                if (PlaceFilters.isDismissed(dismissed, p.getPlaceId(), p.getNome())) {
                    continue;
                }
                places.add(p);
            }
        }
        RecommendationResult copy = new RecommendationResult(cached.getTitulo(), cached.getSubtitulo(), places);
        sponsoredSlots.injectSponsoredPlaces(copy, city, humor, activities != null ? activities : List.of(), visualQuery, maxResults);
        outgoing.resolveOutgoingPhotos(copy);
        outgoing.ensureMapsLinks(copy, city);
        return copy;
    }

    private RecommendationResult buildResilientFallbackRecommendation(
            String city,
            String humor,
            List<String> activities,
            int maxResults,
            Set<String> dismissed
    ) {
        List<PlaceDto> fallbackPlaces = new ArrayList<>();
        if (placeEmbeddingRepository != null && embeddingService != null) {
            try {
                String queryText = (humor != null ? humor : "") + " " + (activities != null ? String.join(" ", activities) : "");
                String vector = embeddingService.getEmbeddingVectorString(queryText.trim());
                List<PlaceEmbeddingProjection> projs = placeEmbeddingRepository.findSimilarPlaces(city, vector, maxResults);
                if (projs != null) {
                    for (PlaceEmbeddingProjection proj : projs) {
                        if (PlaceFilters.isDismissed(dismissed, proj.getId(), proj.getName())) continue;
                        GooglePlacesDiscoveryService.DiscoveredPlace dp = cards.projectionToDiscoveredPlace(proj);
                        fallbackPlaces.add(cards.toPlaceDto(dp, fallbackPlaces.isEmpty()));
                    }
                }
            } catch (Exception e) {
                log.debug("[Fallback] Catálogo local indisponível: {}", e.getMessage());
            }
        }

        if (fallbackPlaces.isEmpty() && googlePlacesDiscoveryService != null && googlePlacesDiscoveryService.isConfigured()) {
            try {
                String term = (humor != null && !humor.isBlank() ? humor : "pontos turísticos")
                        + (activities != null && !activities.isEmpty() ? " " + String.join(" ", activities) : "");
                CityAnchor.Center c = cityAnchor != null ? cityAnchor.resolve(city, null, null, null, null) : null;
                Double lat = c != null ? c.latitude() : null;
                Double lng = c != null ? c.longitude() : null;
                List<GooglePlacesDiscoveryService.DiscoveredPlace> places = googlePlacesDiscoveryService.searchPlaces(
                        term, lat, lng, 15.0, city, "Brasil", maxResults
                );
                if (places != null) {
                    for (GooglePlacesDiscoveryService.DiscoveredPlace dp : places) {
                        if (PlaceFilters.isDismissed(dismissed, dp.placeId(), dp.displayName())) continue;
                        fallbackPlaces.add(cards.toPlaceDto(dp, fallbackPlaces.isEmpty()));
                    }
                }
            } catch (Exception ex) {
                log.debug("[Fallback] Places API indisponível no fallback de recomendação: {}", ex.getMessage());
            }
        }

        RecommendationResult result = new RecommendationResult(
                "Sugestões em " + city,
                "Opções selecionadas para você",
                fallbackPlaces
        );
        sponsoredSlots.injectSponsoredPlaces(result, city, humor, activities != null ? activities : List.of(), null, maxResults);
        outgoing.resolveOutgoingPhotos(result);
        return result;
    }

    private RecommendationResult buildResilientFallbackSearch(
            String city,
            String query,
            int maxResults,
            Set<String> dismissed
    ) {
        List<PlaceDto> fallbackPlaces = new ArrayList<>();
        if (placeEmbeddingRepository != null && embeddingService != null) {
            try {
                String vector = embeddingService.getEmbeddingVectorString(query + " " + city);
                List<PlaceEmbeddingProjection> projs = placeEmbeddingRepository.findSimilarPlaces(city, vector, maxResults);
                if (projs != null) {
                    for (PlaceEmbeddingProjection proj : projs) {
                        if (PlaceFilters.isDismissed(dismissed, proj.getId(), proj.getName())) continue;
                        GooglePlacesDiscoveryService.DiscoveredPlace dp = cards.projectionToDiscoveredPlace(proj);
                        fallbackPlaces.add(cards.toPlaceDto(dp, fallbackPlaces.isEmpty()));
                    }
                }
            } catch (Exception e) {
                log.debug("[Fallback] Catálogo local de busca indisponível: {}", e.getMessage());
            }
        }

        if (fallbackPlaces.isEmpty() && googlePlacesDiscoveryService != null && googlePlacesDiscoveryService.isConfigured()) {
            try {
                CityAnchor.Center c = cityAnchor != null ? cityAnchor.resolve(city, null, null, null, null) : null;
                Double lat = c != null ? c.latitude() : null;
                Double lng = c != null ? c.longitude() : null;
                List<GooglePlacesDiscoveryService.DiscoveredPlace> places = googlePlacesDiscoveryService.searchPlaces(
                        query, lat, lng, 15.0, city, "Brasil", maxResults
                );
                if (places != null) {
                    for (GooglePlacesDiscoveryService.DiscoveredPlace dp : places) {
                        if (PlaceFilters.isDismissed(dismissed, dp.placeId(), dp.displayName())) continue;
                        fallbackPlaces.add(cards.toPlaceDto(dp, fallbackPlaces.isEmpty()));
                    }
                }
            } catch (Exception ex) {
                log.debug("[Fallback] Places API indisponível no fallback de busca: {}", ex.getMessage());
            }
        }

        RecommendationResult result = new RecommendationResult(
                "Busca: " + query,
                "Lugares encontrados em " + city,
                fallbackPlaces
        );
        sponsoredSlots.injectSponsoredPlaces(result, city, null, List.of(), query, maxResults);
        outgoing.resolveOutgoingPhotos(result);
        return result;
    }
}

