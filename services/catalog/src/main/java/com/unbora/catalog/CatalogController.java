package com.unbora.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@RestController
class CatalogController {

    private final PlaceRepository repository;
    private final OsmImporter importer;
    private final SitePhotos photos;
    private final String adminToken;

    CatalogController(PlaceRepository repository, OsmImporter importer, SitePhotos photos,
                      @Value("${catalog.admin-token:}") String adminToken) {
        this.repository = repository;
        this.importer = importer;
        this.photos = photos;
        this.adminToken = adminToken;
    }

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /** X-Catalog-Coverage: "ready" se a regiao, ou uma vizinha que cobre o ponto, ja foi importada; "pending" se ainda nao. */
    @GetMapping("/places/search")
    ResponseEntity<List<Place>> search(@RequestParam String city,
                                       @RequestParam(required = false) String country,
                                       @RequestParam(defaultValue = "") String q,
                                       @RequestParam(required = false) Double lat,
                                       @RequestParam(required = false) Double lng,
                                       @RequestParam(required = false) Double radiusKm,
                                       @RequestParam(defaultValue = "20") int limit) {
        Optional<Region> region = lat != null && lng != null
                ? Optional.of(region(lat, lng))
                : importer.locate(city, country);
        if (region.isEmpty()) return covered(false, List.of());

        Region point = region.get();
        double radius = radiusKm == null ? Region.IMPORT_RADIUS_KM : Math.clamp(radiusKm, 0.5, 50);
        boolean imported = repository.isImported(point.cell());
        if (imported) repository.markUsed(point.cell());
        else importer.importInBackground(point, city);
        // a regiao vizinha ja responde enquanto a do ponto nao chega
        boolean ready = imported || repository.isCovered(point);
        String query = withoutPlaceNames(q, city, country);
        // folga para o Ranker desempatar
        List<Place> best = repository.best(point.lat(), point.lng(), radius, Ranker.request(query), 200);
        return covered(ready, Ranker.rank(best, query, point.lat(), point.lng(), radius, Math.clamp(limit, 1, 50)));
    }

    /** Foto do proprio lugar, com credito e pagina quando vem da Wikimedia; 204 quando nao ha. */
    @GetMapping("/places/{id}/photo")
    ResponseEntity<Photo> photo(@PathVariable String id) throws InterruptedException {
        return photos.photoOf(id).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/places/{id}/name")
    ResponseEntity<PlaceRepository.Name> name(@PathVariable String id) {
        return repository.name(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Pagina do lugar no Instagram ou no Facebook; 204 quando nao ha. */
    @GetMapping("/places/{id}/social")
    ResponseEntity<Map<String, String>> social(@PathVariable String id) {
        return repository.social(id).map(url -> ResponseEntity.ok(Map.of("url", url)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Pre-carrega uma regiao antes de divulgar numa cidade nova. */
    @PostMapping("/admin/import")
    Map<String, Integer> importRegion(@RequestParam String city,
                                      @RequestParam(required = false) String country,
                                      @RequestHeader(value = "X-Admin-Token", defaultValue = "") String token)
            throws IOException, InterruptedException {
        if (adminToken.isBlank() || !MessageDigest.isEqual(
                adminToken.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        Region region = importer.locate(city, country)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "cidade nao encontrada"));
        return Map.of("imported", importer.importRegion(region, city));
    }

    /** "cafes em Lisboa, Portugal" nao pode favorecer quem tem "Lisboa" no nome. */
    static String withoutPlaceNames(String query, String city, String country) {
        String text = query.replaceAll("(?iu)" + Pattern.quote(city), " ");
        return country == null || country.isBlank() ? text : text.replaceAll("(?iu)" + Pattern.quote(country), " ");
    }

    private static Region region(double lat, double lng) {
        try {
            return new Region(lat, lng);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private static ResponseEntity<List<Place>> covered(boolean ready, List<Place> places) {
        return ResponseEntity.ok().header("X-Catalog-Coverage", ready ? "ready" : "pending").body(places);
    }
}
