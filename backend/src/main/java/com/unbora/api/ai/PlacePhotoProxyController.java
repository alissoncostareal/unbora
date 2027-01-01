package com.unbora.api.ai;

import com.unbora.api.common.security.InputSanitizer;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * Proxy de fotos para o app mobile.
 * Preferir /api/media/p/{id} (URL curta) — o Image do Android quebra em ?src= muito longo.
 */
@RestController
@RequestMapping("/api/media")
public class PlacePhotoProxyController {

    private static final Logger log = LoggerFactory.getLogger(PlacePhotoProxyController.class);

    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "lh1.googleusercontent.com",
            "lh2.googleusercontent.com",
            "lh3.googleusercontent.com",
            "lh4.googleusercontent.com",
            "lh5.googleusercontent.com",
            "lh6.googleusercontent.com",
            "images.unsplash.com",
            "places.googleapis.com"
    );

    private final PlacePhotoLinkService placePhotoLinkService;
    private final GooglePlacesDiscoveryService googlePlacesDiscoveryService;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    public PlacePhotoProxyController(
            PlacePhotoLinkService placePhotoLinkService,
            GooglePlacesDiscoveryService googlePlacesDiscoveryService
    ) {
        this.placePhotoLinkService = placePhotoLinkService;
        this.googlePlacesDiscoveryService = googlePlacesDiscoveryService;
    }

    /** Diz se a URL é de um host que este proxy aceita buscar. */
    public static boolean canServe(String url) {
        return InputSanitizer.isSafeUrl(url, ALLOWED_HOSTS);
    }

    @GetMapping("/p/{id}")
    public void photoById(@PathVariable("id") String id, HttpServletResponse response) throws IOException {
        String cleanId = InputSanitizer.sanitizePlaceId(id, 64);
        String src = placePhotoLinkService.resolve(cleanId);
        if (src == null || src.isBlank()) {
            log.warn("[PhotoProxy] id={} não encontrado no cache", cleanId);
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        log.info("[PhotoProxy] GET /p/{} -> {}", cleanId, src.length() > 80 ? src.substring(0, 80) + "…" : src);
        // o Places responde com redirect, que o proxy não segue; a URL final fica em cache no banco
        String direct = googlePlacesDiscoveryService.resolveDirectPhotoUrl(src);
        if (direct == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        streamPhoto(direct, response);
    }

    @GetMapping("/photo")
    public void photo(@RequestParam("src") String src, HttpServletResponse response) throws IOException {
        streamPhoto(src, response);
    }

    private void streamPhoto(String src, HttpServletResponse response) throws IOException {
        if (!InputSanitizer.isSafeUrl(src, ALLOWED_HOSTS)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        // com o catalogo, este caminho seria uma foto paga fora do limite do mes
        if (googlePlacesDiscoveryService.usesCatalog() && src.toLowerCase(Locale.ROOT).contains("places.googleapis.com")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        URI uri;
        try {
            uri = URI.create(src.trim());
        } catch (Exception e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(12))
                    .header("User-Agent", "Mozilla/5.0")
                    .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    .GET()
                    .build();
            HttpResponse<byte[]> upstream = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (upstream.statusCode() < 200 || upstream.statusCode() >= 300 || upstream.body() == null || upstream.body().length == 0) {
                response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
                return;
            }
            String contentType = upstream.headers().firstValue("content-type").orElse("image/jpeg");
            if (contentType.contains(";")) {
                contentType = contentType.substring(0, contentType.indexOf(';')).trim();
            }
            try {
                contentType = MediaType.parseMediaType(contentType).toString();
            } catch (Exception e) {
                contentType = MediaType.IMAGE_JPEG_VALUE;
            }
            // o proxy publica no nosso dominio: so imagem, nunca pagina nem SVG com script
            if (!contentType.startsWith("image/") || contentType.contains("svg")) {
                response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
                return;
            }
            response.reset();
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setCharacterEncoding(null);
            response.setHeader("Content-Type", contentType);
            // 7 dias browser/CDN + 1 dia stale-while-revalidate; expo-image tambem cacheia no app
            response.setHeader("Cache-Control", "public, max-age=604800, stale-while-revalidate=86400, immutable");
            response.setHeader("Access-Control-Allow-Origin", "*");
            response.setContentLength(upstream.body().length);
            response.getOutputStream().write(upstream.body());
            log.debug("[PhotoProxy] ok host={} bytes={} type={}", uri.getHost(), upstream.body().length, contentType);
        } catch (Exception e) {
            log.warn("[PhotoProxy] falha ao buscar foto em {}: {}", uri.getHost(), e.getMessage());
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
            }
        }
    }
}
