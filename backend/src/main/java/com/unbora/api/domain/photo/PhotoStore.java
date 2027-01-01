package com.unbora.api.domain.photo;

import com.unbora.api.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Guarda as fotos no Cloudflare R2, num bucket fechado: so a API le. Sem as chaves, o envio de fotos fica desligado.
 * Sao tres chamadas simples da API do S3, e por isso a assinatura e feita aqui, sem a biblioteca da AWS.
 */
@Component
public class PhotoStore {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final String endpoint;
    private final String bucket;
    private final String accessKey;
    private final String secretKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public PhotoStore(@Value("${unbora.photos.endpoint:}") String endpoint, @Value("${unbora.photos.bucket:}") String bucket,
                      @Value("${unbora.photos.access-key:}") String accessKey, @Value("${unbora.photos.secret-key:}") String secretKey) {
        this.endpoint = endpoint.replaceAll("/+$", "");
        this.bucket = bucket;
        this.accessKey = accessKey;
        this.secretKey = secretKey;
    }

    public boolean isConfigured() {
        return !endpoint.isBlank() && !bucket.isBlank() && !accessKey.isBlank() && !secretKey.isBlank();
    }

    void put(String key, byte[] jpeg) {
        send("PUT", key, jpeg);
    }

    byte[] get(String key) {
        return send("GET", key, new byte[0]);
    }

    /** Apagar o que ja nao existe tambem da certo. */
    void delete(String key) {
        send("DELETE", key, new byte[0]);
    }

    private byte[] send(String method, String key, byte[] body) {
        if (!isConfigured()) throw unavailable();
        URI uri = URI.create(endpoint + "/" + bucket + "/" + key);
        String hash = sha256(body);
        Map<String, String> headers = new TreeMap<>(Map.of("host", uri.getAuthority(), "x-amz-content-sha256", hash, "x-amz-date", STAMP.format(Instant.now())));
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                .header("Authorization", authorization(method, uri.getPath(), headers, hash, "auto", accessKey, secretKey))
                .method(method, body.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
        // o "host" quem manda e o proprio HttpClient
        headers.forEach((name, value) -> {
            if (!name.equals("host")) request.header(name, value);
        });
        try {
            HttpResponse<byte[]> response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 404) throw ApiException.notFound("Foto não encontrada.");
            if (response.statusCode() / 100 != 2) throw new IOException("HTTP " + response.statusCode());
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(PhotoStore.class).warn("Armazenamento de fotos falhou em {}: {}", method, e.getMessage());
            throw unavailable();
        }
    }

    /** AWS Signature Version 4. */
    static String authorization(String method, String path, Map<String, String> sortedHeaders, String bodyHash, String region,
                                String accessKey, String secretKey) {
        String stamp = sortedHeaders.get("x-amz-date");
        String day = stamp.substring(0, 8);
        String names = String.join(";", sortedHeaders.keySet());
        String canonical = method + "\n" + path + "\n\n"
                + sortedHeaders.entrySet().stream().map(one -> one.getKey() + ":" + one.getValue() + "\n").collect(Collectors.joining())
                + "\n" + names + "\n" + bodyHash;
        String scope = day + "/" + region + "/s3/aws4_request";
        String toSign = "AWS4-HMAC-SHA256\n" + stamp + "\n" + scope + "\n" + sha256(canonical.getBytes(StandardCharsets.UTF_8));
        byte[] key = ("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8);
        for (String part : new String[]{day, region, "s3", "aws4_request"}) key = hmac(key, part);
        return "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope + ", SignedHeaders=" + names
                + ", Signature=" + HexFormat.of().formatHex(hmac(key, toSign));
    }

    static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] hmac(byte[] key, String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "O envio de fotos está indisponível agora. Tente mais tarde.");
    }
}
