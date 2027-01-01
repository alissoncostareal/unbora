package com.unbora.api.domain.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** PIX pela Orders API do Mercado Pago (POST /v1/orders). A /v1/payments e a versao antiga. */
@Component
public class MercadoPagoGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoGateway.class);
    private static final int CODE_ATTEMPTS = 4;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final String url;
    private final String token;

    public MercadoPagoGateway(ObjectMapper json,
                              @Value("${unbora.payments.mercadopago.url:https://api.mercadopago.com}") String url,
                              @Value("${unbora.payments.mercadopago.access-token:}") String token) {
        this.json = json;
        this.url = url;
        this.token = token.trim();
    }

    @Override
    public boolean isReady() {
        return !token.isEmpty();
    }

    @Override
    public PixCharge createPix(PixRequest request) {
        String amount = request.amount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        Instant expiresAt = Instant.now().plus(request.validity());
        Map<String, Object> body = Map.of(
                "type", "online",
                "processing_mode", "automatic",
                "total_amount", amount,
                "external_reference", request.reference(),
                "payer", Map.of("email", request.payerEmail()),
                "transactions", Map.of("payments", List.of(Map.of(
                        "amount", amount,
                        "payment_method", Map.of("id", "pix", "type", "bank_transfer"),
                        "expiration_time", request.validity().toString()))));
        JsonNode order = send(HttpRequest.newBuilder(URI.create(url + "/v1/orders"))
                .header("Content-Type", "application/json")
                .header("X-Idempotency-Key", request.idempotencyKey())
                .POST(HttpRequest.BodyPublishers.ofString(write(body))))
                .orElseThrow(() -> new UnavailableException("Mercado Pago nao criou a cobranca"));
        String id = order.path("id").asText();
        // a cobranca pode ser montada depois da resposta: o codigo aparece na consulta
        for (int attempt = 1; code(order).isEmpty() && attempt < CODE_ATTEMPTS; attempt++) {
            pause();
            order = get(id).orElse(order);
        }
        if (id.isEmpty() || code(order).isEmpty()) throw new UnavailableException("Mercado Pago respondeu sem o codigo PIX");
        return new PixCharge(id, code(order), expiresAt);
    }

    @Override
    public Optional<Order> find(String id) {
        // o id chega tambem pelo aviso do Mercado Pago: so letras e numeros entram no endereco
        if (id == null || !id.matches("[A-Za-z0-9]{6,64}")) return Optional.empty();
        return get(id).map(order -> new Order(order.path("id").asText(), order.path("external_reference").asText(), paid(order)));
    }

    private Optional<JsonNode> get(String id) {
        return send(HttpRequest.newBuilder(URI.create(url + "/v1/orders/" + id)).GET());
    }

    private static String code(JsonNode order) {
        return order.path("transactions").path("payments").path(0).path("payment_method").path("qr_code").asText("");
    }

    private static BigDecimal paid(JsonNode order) {
        BigDecimal total = BigDecimal.ZERO;
        if (!"processed".equals(order.path("status").asText())) return total;
        for (JsonNode payment : order.path("transactions").path("payments")) {
            if (!"processed".equals(payment.path("status").asText()) || !"accredited".equals(payment.path("status_detail").asText())) continue;
            total = total.add(new BigDecimal(payment.path("paid_amount").asText(payment.path("amount").asText("0"))));
        }
        return total;
    }

    /** Vazio quando nao existe (404); qualquer outra recusa e erro. */
    private Optional<JsonNode> send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> answer = http.send(request.timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofString());
            if (answer.statusCode() == 404) return Optional.empty();
            if (answer.statusCode() / 100 != 2) {
                // so os codigos do erro: o corpo pode repetir dados de quem paga
                log.error("Mercado Pago respondeu HTTP {} {}", answer.statusCode(), json.readTree(answer.body()).findValuesAsText("code"));
                throw new UnavailableException("Mercado Pago respondeu HTTP " + answer.statusCode());
            }
            return Optional.of(json.readTree(answer.body()));
        } catch (IOException e) {
            throw new UnavailableException("Mercado Pago nao respondeu");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UnavailableException("Consulta interrompida");
        }
    }

    private String write(Object body) {
        try {
            return json.writeValueAsString(body);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(700);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
