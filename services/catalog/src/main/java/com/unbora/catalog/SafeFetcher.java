package com.unbora.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Baixa paginas e imagens de enderecos escritos por terceiros no mapa aberto.
 * Qualquer pessoa edita aquele campo, entao so vale host publico, conferido a cada redirect.
 */
final class SafeFetcher {

    record Body(URI uri, String type, byte[] bytes) {}

    private static final int MAX_REDIRECTS = 4;

    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    Body get(URI start, String accept, int maxBytes) throws IOException, InterruptedException {
        URI uri = start;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            requirePublic(uri);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "UnboraBot/1.0 (https://unbora.com.br)")
                    .header("Accept", accept)
                    .build();
            HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = response.body()) {
                int status = response.statusCode();
                if (status >= 300 && status < 400) {
                    String next = response.headers().firstValue("location").orElseThrow(() -> new IOException("redirect vazio"));
                    uri = uri.resolve(next.trim().replace(" ", "%20"));
                    continue;
                }
                if (status != 200) throw new IOException("HTTP " + status);
                byte[] bytes = in.readNBytes(maxBytes + 1);
                if (bytes.length > maxBytes) throw new IOException("resposta grande demais");
                return new Body(uri, response.headers().firstValue("content-type").orElse(""), bytes);
            } catch (IllegalArgumentException e) {
                throw new IOException("redirect invalido");
            }
        }
        throw new IOException("redirects demais");
    }

    static void requirePublic(URI uri) throws IOException {
        String scheme = uri.getScheme();
        boolean web = "https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme);
        int port = uri.getPort();
        if (!web || uri.getHost() == null || uri.getUserInfo() != null || (port != -1 && port != 80 && port != 443)) {
            throw new IOException("endereco recusado");
        }
        for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
            if (!isPublic(address)) throw new IOException("endereco interno recusado");
        }
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] b = address.getAddress();
        int first = b[0] & 0xff;
        int second = b[1] & 0xff;
        if (b.length == 4) {
            // 0/8, 100.64/10 (redes de operadora), 192.0.0/24, 198.18/15 e 240/4 em diante
            return first != 0 && !(first == 100 && (second & 0xc0) == 64) && !(first == 192 && second == 0 && b[2] == 0)
                    && !(first == 198 && (second & 0xfe) == 18) && first < 240;
        }
        // so 2000::/3 e publico; 2002::/16 e 2001:0::/32 embutem um IPv4 qualquer
        boolean tunnel = first == 0x20 && (second == 0x02 || (second == 0x01 && b[2] == 0 && b[3] == 0));
        return (first & 0xe0) == 0x20 && !tunnel;
    }
}
