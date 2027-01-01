package com.unbora.api.domain.insight;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.common.security.HttpRequestUtil;
import com.unbora.api.security.AdminPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/insights")
@Tag(name = "Insights", description = "Uso e tempo de tela enviados pelo site e pelo app")
public class InsightController {

    private static final Set<String> METRICS = Set.of("LCP", "INP", "TTFB", "CARGA", "TROCA");
    /** Lista fechada: nome livre deixaria qualquer um encher a tabela. */
    private static final Map<String, Set<String>> PAGES = Map.of(
            "site", Set.of("/", "/home", "/results", "/search", "/create", "/ratings", "/favorites", "/notifications", "/profile",
                    "/login", "/register", "/privacidade", "/excluir-conta", "/reset-password", "/confirm-account", "/merchant", "/outra"),
            "app", Set.of("/abrir", "/entrar", "/cidade", "/inicio", "/explorar", "/pedir", "/voce", "/lugar", "/configuracoes"));
    private static final Pattern PLACE = Pattern.compile("[A-Za-z0-9:_-]{1,80}");
    private static final Pattern DEVICE = Pattern.compile("[0-9a-f-]{16,40}");
    private static final Pattern KIND = Pattern.compile("[A-Z_]{2,30}");
    private static final int MAX_ITEMS = 50;
    private static final int PER_MINUTE = 60;

    public record PageTiming(String page, String metric, double ms) {}
    public record Timings(String source, List<PageTiming> items) {}
    public record Usage(String source, String device, List<UsageStore.Event> items) {}

    private final TimingStore timings;
    private final UsageStore usage;
    private final Map<String, Integer> calls = new ConcurrentHashMap<>();

    public InsightController(TimingStore timings, UsageStore usage) {
        this.timings = timings;
        this.usage = usage;
    }

    @PostMapping("/timings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void timings(@RequestBody Timings body) {
        check(body.source(), body.items());
        for (PageTiming one : body.items()) {
            if (one == null || !METRICS.contains(String.valueOf(one.metric())) || !PAGES.get(body.source()).contains(String.valueOf(one.page()))
                    || !(one.ms() >= 0 && one.ms() <= 120_000)) continue;
            timings.record(body.source(), one.metric() + " " + one.page(), Math.round(one.ms()), false);
        }
    }

    @PostMapping("/usage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void usage(@RequestBody Usage body, @AuthenticationPrincipal AdminPrincipal principal) {
        check(body.source(), body.items());
        if (body.device() == null || !DEVICE.matcher(body.device()).matches()) throw ApiException.badRequest("Aparelho inválido.");
        List<UsageStore.Event> events = body.items().stream()
                .filter(one -> one != null && UsageStore.EVENTS.containsKey(String.valueOf(one.event())))
                .map(one -> new UsageStore.Event(one.event(),
                        one.placeId() != null && PLACE.matcher(one.placeId()).matches() ? one.placeId() : null,
                        one.kind() != null && KIND.matcher(one.kind()).matches() ? one.kind() : null, cut(one.city(), 80)))
                .toList();
        if (!events.isEmpty()) usage.save(body.source(), body.device(), principal == null ? null : principal.id(), events);
    }

    /** O que a pessoa gosta, por tipo de lugar. O app usa para ordenar o Inicio. */
    @GetMapping("/taste")
    @PreAuthorize("isAuthenticated()")
    public Map<String, Double> taste(@AuthenticationPrincipal AdminPrincipal principal) {
        return usage.taste(principal.id());
    }

    @DeleteMapping("/usage")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forget(@AuthenticationPrincipal AdminPrincipal principal) {
        usage.forget(principal.id());
    }

    private void check(String source, List<?> items) {
        if (source == null || !UsageStore.SOURCES.contains(source) || items == null || items.size() > MAX_ITEMS) {
            throw ApiException.badRequest("Envio inválido.");
        }
        if (calls.merge(HttpRequestUtil.getClientIp(), 1, Integer::sum) > PER_MINUTE) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Muitos envios seguidos.");
        }
    }

    @Scheduled(fixedRateString = "PT1M")
    void newMinute() {
        calls.clear();
    }

    private static String cut(String text, int max) {
        if (text == null || text.isBlank()) return null;
        return text.length() > max ? text.substring(0, max) : text;
    }
}
