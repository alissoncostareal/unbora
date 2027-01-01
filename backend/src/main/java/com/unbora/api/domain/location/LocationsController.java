package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.unbora.api.ai.GooglePlacesDiscoveryService;
import com.unbora.api.common.LocationsConstants;
import com.unbora.api.domain.photo.PlaceUploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/locations")
@Tag(name = "Locations", description = "Regiões e cidades atendidas")
public class LocationsController {

    private final CityLookupService cityLookupService;

    private final GooglePlacesDiscoveryService places;

    private final CityPhotoService cityPhotos;

    private static final CacheControl PUBLIC_DAY = CacheControl.maxAge(Duration.ofDays(1)).cachePublic();

    private final CitySightsService sights;

    private final PlaceUploadService uploads;

    public LocationsController(CityLookupService cityLookupService, GooglePlacesDiscoveryService places,
                               CityPhotoService cityPhotos, CitySightsService sights, PlaceUploadService uploads) {
        this.uploads = uploads;
        this.cityLookupService = cityLookupService;
        this.places = places;
        this.cityPhotos = cityPhotos;
        this.sights = sights;
    }

    @GetMapping("/sights")
    @Operation(summary = "Pontos conhecidos perto da coordenada, com foto real da Wikipedia e credito")
    public ResponseEntity<List<CitySightsService.Sight>> sights(@RequestParam double lat, @RequestParam double lng) {
        // fotos de pontos conhecidos quase nunca mudam: o navegador e a CDN guardam por um dia
        List<CitySightsService.Sight> found = sights.sights(lat, lng);
        // lista vazia pode ser a Wikipedia fora do ar: nao fica guardada por um dia
        CacheControl cache = found.isEmpty() ? CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic() : PUBLIC_DAY;
        return ResponseEntity.ok().cacheControl(cache).body(found);
    }

    @GetMapping("/photo")
    @Operation(summary = "Foto da cidade, da Wikipedia, com credito; 204 quando nao ha")
    public ResponseEntity<CityPhotoService.CityPhoto> photo(@RequestParam String city,
                                                            @RequestParam(required = false) String region,
                                                            @RequestParam(required = false) String country,
                                                            @RequestParam(required = false) Double lat,
                                                            @RequestParam(required = false) Double lng) {
        return cityPhotos.photo(city, region, country, lat, lng)
                .map(found -> ResponseEntity.ok().cacheControl(PUBLIC_DAY).body(found))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/prepare")
    @Operation(summary = "Comecar a importar os lugares da cidade escolhida, antes da primeira busca")
    public ResponseEntity<Void> prepare(@RequestParam String city,
                                        @RequestParam(required = false) String country,
                                        @RequestParam(required = false) Double lat,
                                        @RequestParam(required = false) Double lng) {
        // sem catalogo isto seria uma busca paga no Google
        if (places.usesCatalog()) places.searchPlaces("", lat, lng, 15.0, city, country, 1);
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/places")
    @Operation(summary = "Lugares do catalogo de uma cidade, com horario de funcionamento")
    public JsonNode places(@RequestParam String city,
                           @RequestParam(required = false) String country,
                           @RequestParam(defaultValue = "") String q,
                           @RequestParam(required = false) Double lat,
                           @RequestParam(required = false) Double lng) {
        return places.catalogPlaces(q, lat, lng, city, country);
    }

    @GetMapping("/places/{id}/photo")
    @Operation(summary = "Foto publicada no site do proprio lugar; 404 quando nao ha")
    public ResponseEntity<Void> placePhoto(@PathVariable String id) {
        // quem so recebe o redirect nao ve o credito, entao foto da Wikimedia fica de fora
        return places.catalogPhoto(id).filter(photo -> photo.credit() == null)
                .map(photo -> ResponseEntity.status(HttpStatus.FOUND).location(URI.create(photo.url())).cacheControl(PUBLIC_DAY).<Void>build())
                // curto: o site pode ter demorado e a foto chegar logo depois
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic()).build());
    }

    @GetMapping("/places/{id}/photo/info")
    @Operation(summary = "Endereco, credito e pagina da foto do lugar; 204 quando nao ha")
    public ResponseEntity<GooglePlacesDiscoveryService.PlacePhoto> placePhotoInfo(@PathVariable String id) {
        // a foto enviada passou pela equipe, entao vem antes; o tempo curto deixa ela sumir logo se for denunciada
        var sent = uploads.photoOf(id);
        if (sent.isPresent()) return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic()).body(sent.get());
        return places.catalogPhoto(id)
                .map(photo -> ResponseEntity.ok().cacheControl(PUBLIC_DAY).body(photo))
                .orElseGet(() -> ResponseEntity.noContent()
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic()).build());
    }

    @GetMapping("/places/{id}/social")
    @Operation(summary = "Pagina do lugar no Instagram ou no Facebook; 204 quando nao ha")
    public ResponseEntity<Map<String, String>> social(@PathVariable String id) {
        return places.catalogSocial(id)
                .map(url -> ResponseEntity.ok().cacheControl(PUBLIC_DAY).body(Map.of("url", url)))
                .orElseGet(() -> ResponseEntity.noContent()
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic()).build());
    }

    @GetMapping
    @Operation(summary = "Listar regiões e cidades padrão de Fortaleza e Ceará")
    public Map<String, Object> list() {
        return Map.of(
                "defaultCity", LocationsConstants.DEFAULT_CITY,
                "defaultRegion", LocationsConstants.DEFAULT_REGION,
                "regions", LocationsConstants.REGIONS
        );
    }

    @GetMapping("/suggest")
    @Operation(summary = "Sugerir cidades pelo nome no mapa aberto")
    public List<CitySuggestion> suggest(@RequestParam(defaultValue = "") String q) {
        return cityLookupService.suggest(q);
    }

    @GetMapping("/here")
    @Operation(summary = "Sugerir a cidade de uma coordenada")
    public ResponseEntity<CitySuggestion> here(@RequestParam double lat, @RequestParam double lng) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) return ResponseEntity.badRequest().build();
        CitySuggestion place = cityLookupService.here(lat, lng);
        return place == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(place);
    }
}
