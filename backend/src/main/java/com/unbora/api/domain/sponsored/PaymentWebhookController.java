package com.unbora.api.domain.sponsored;

import com.unbora.api.domain.payment.MercadoPagoSignature;
import com.unbora.api.domain.payment.PaymentGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Aviso do Mercado Pago. O corpo nem e lido: so o id, e o valor pago vem da consulta. */
@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final MercadoPagoSignature signature;
    private final InvoicePayments payments;

    public PaymentWebhookController(MercadoPagoSignature signature, InvoicePayments payments) {
        this.signature = signature;
        this.payments = payments;
    }

    @PostMapping("/mercadopago")
    public ResponseEntity<Void> notified(@RequestParam(name = "data.id", required = false) String id,
                                         @RequestHeader(name = "x-signature", required = false) String sign,
                                         @RequestHeader(name = "x-request-id", required = false) String requestId) {
        if (!signature.matches(sign, requestId, id)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            payments.confirm(id);
            return ResponseEntity.ok().build();
        } catch (PaymentGateway.UnavailableException e) {
            // o Mercado Pago manda o aviso de novo
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }
}
