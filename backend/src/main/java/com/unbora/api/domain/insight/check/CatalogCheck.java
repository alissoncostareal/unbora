package com.unbora.api.domain.insight.check;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
@Order(2)
class CatalogCheck implements SystemCheck {

    private final String url;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    CatalogCheck(@Value("${unbora.catalog.url:}") String url) {
        this.url = url.replaceAll("/+$", "");
    }

    @Override
    public String name() {
        return "Catálogo de lugares";
    }

    @Override
    public Result check() throws Exception {
        if (url.isBlank()) return Result.off("não configurado");
        HttpResponse<Void> answer = http.send(HttpRequest.newBuilder(URI.create(url + "/health")).timeout(Duration.ofSeconds(4)).build(),
                HttpResponse.BodyHandlers.discarding());
        return answer.statusCode() == 200 ? Result.ok("respondendo") : Result.down("respondeu HTTP " + answer.statusCode());
    }
}
