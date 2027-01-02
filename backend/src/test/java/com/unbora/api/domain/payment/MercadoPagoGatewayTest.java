package com.unbora.api.domain.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MercadoPagoGatewayTest {

    private static final String WAITING = """
            {"id":"ORD01ABC","external_reference":"fatura-1","status":"action_required","transactions":{"payments":[
            {"amount":"99.00","status":"action_required","status_detail":"waiting_transfer","payment_method":{"id":"pix","qr_code":"000201CODIGO"}}]}}""";
    private static final String PAID = """
            {"id":"ORD01ABC","external_reference":"fatura-1","status":"processed","transactions":{"payments":[
            {"amount":"99.00","paid_amount":"99.00","status":"processed","status_detail":"accredited"}]}}""";

    private final List<String> sent = new ArrayList<>();
    private HttpServer server;
    private MercadoPagoGateway gateway;
    private String onCreate = WAITING;
    private String onRead = WAITING;
    private int status = 200;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/orders", call -> {
            sent.add(call.getRequestMethod() + " " + call.getRequestHeaders().getFirst("X-Idempotency-Key") + " " + new String(call.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = (call.getRequestMethod().equals("POST") ? onCreate : onRead).getBytes(StandardCharsets.UTF_8);
            call.sendResponseHeaders(status, body.length);
            call.getResponseBody().write(body);
            call.close();
        });
        server.start();
        gateway = new MercadoPagoGateway(new ObjectMapper(), "http://127.0.0.1:" + server.getAddress().getPort(), "token");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private PaymentGateway.PixCharge create() {
        return gateway.createPix(new PaymentGateway.PixRequest("fatura-1", "chave-1", new BigDecimal("99"), "lojista@exemplo.test", Duration.ofDays(3)));
    }

    @Test
    void criaPixComValorEmDuasCasas() {
        assertEquals("000201CODIGO", create().copyPaste());
        assertTrue(sent.getFirst().startsWith("POST chave-1 "));
        assertTrue(sent.getFirst().contains("\"total_amount\":\"99.00\""));
    }

    @Test
    void codigoQueChegaDepoisEBuscadoNaConsulta() {
        onCreate = "{\"id\":\"ORD01ABC\",\"status\":\"processing\"}";
        assertEquals("000201CODIGO", create().copyPaste());
    }

    @Test
    void soContaDinheiroCreditado() {
        assertEquals(0, gateway.find("ORD01ABC").orElseThrow().paid().signum());
        onRead = PAID;
        assertEquals(new BigDecimal("99.00"), gateway.find("ORD01ABC").orElseThrow().paid());
        assertTrue(gateway.find("../users/me").isEmpty(), "id estranho nem vira chamada");
    }

    @Test
    void recusaViraIndisponivel() {
        status = 401;
        assertThrows(PaymentGateway.UnavailableException.class, this::create);
    }

    @Test
    void avisoSoValeAssinado() {
        MercadoPagoSignature signature = new MercadoPagoSignature("segredo");
        String good = "ts=1742505638683,v1=" + signature.hmac("id:ord01abc;request-id:r1;ts:1742505638683;");
        assertTrue(signature.matches(good, "r1", "ORD01ABC"));
        assertFalse(signature.matches(good, "r1", "ORD01XYZ"));
        assertFalse(signature.matches(null, "r1", "ORD01ABC"));
        assertFalse(new MercadoPagoSignature("").matches(good, "r1", "ORD01ABC"));
    }
}
