package com.unbora.api.domain.payment;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Quem recebe o dinheiro. O resto do sistema nao sabe qual empresa esta por tras. */
public interface PaymentGateway {

    /** idempotencyKey: repetir o pedido com a mesma chave devolve a mesma cobranca. */
    record PixRequest(String reference, String idempotencyKey, BigDecimal amount, String payerEmail, Duration validity) {}

    record PixCharge(String id, String copyPaste, Instant expiresAt) {}

    /** paid: quanto entrou de verdade, e nao o que foi pedido. */
    record Order(String id, String reference, BigDecimal paid) {}

    class UnavailableException extends RuntimeException {
        public UnavailableException(String message) { super(message); }
    }

    boolean isReady();

    PixCharge createPix(PixRequest request);

    Optional<Order> find(String id);
}
