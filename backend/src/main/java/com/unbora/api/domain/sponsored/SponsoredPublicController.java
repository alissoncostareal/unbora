package com.unbora.api.domain.sponsored;

import com.unbora.api.common.security.HttpRequestUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/sponsored")
public class SponsoredPublicController {

    private static final Duration SAME_VISITOR = Duration.ofHours(1);
    private static final int MAX_REMEMBERED = 50_000;

    private final SponsoredPlaceService service;
    private final Map<String, Instant> lastClick = new ConcurrentHashMap<>();

    public SponsoredPublicController(SponsoredPlaceService service) {
        this.service = service;
    }

    /** O que o publico pode ver de um anuncio: nada de documento, contato ou saldo do lojista. */
    public record Highlight(String id, String name, String city, String region, String type, String description,
                            String benefitText, String imageUrl, String mapsUrl, String address) {
        static Highlight of(SponsoredPlace p) {
            return new Highlight(p.getId(), p.getName(), p.getCity(), p.getRegion(), p.getType(), p.getDescription(),
                    p.getBenefitText(), p.getImageUrl(), p.getMapsUrl(), p.getAddress());
        }
    }

    @PostMapping("/{id}/click")
    public ResponseEntity<Map<String, Object>> recordClick(@PathVariable String id) {
        if (countsAsNew(id)) service.trackClick(id);
        return ResponseEntity.ok(Map.of("tracked", true, "id", id));
    }

    @GetMapping("/highlights")
    public ResponseEntity<List<Highlight>> getHomeHighlights(@RequestParam(defaultValue = "Fortaleza") String city) {
        return ResponseEntity.ok(service.getActiveHomeHighlights(city).stream().map(Highlight::of).toList());
    }

    /** Cada clique debita o lojista: repetir o clique nao pode esvaziar o saldo de um concorrente. */
    private boolean countsAsNew(String id) {
        Instant now = Instant.now();
        if (lastClick.size() >= MAX_REMEMBERED) lastClick.values().removeIf(at -> at.isBefore(now.minus(SAME_VISITOR)));
        if (lastClick.size() >= MAX_REMEMBERED) return false;
        boolean[] fresh = {false};
        lastClick.compute(HttpRequestUtil.getClientIp() + " " + id, (key, at) -> {
            fresh[0] = at == null || at.isBefore(now.minus(SAME_VISITOR));
            return fresh[0] ? now : at;
        });
        return fresh[0];
    }
}
