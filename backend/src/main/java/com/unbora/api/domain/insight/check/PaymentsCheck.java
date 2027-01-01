package com.unbora.api.domain.insight.check;

import com.unbora.api.domain.payment.PaymentGateway;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(7)
class PaymentsCheck implements SystemCheck {

    private final PaymentGateway gateway;

    PaymentsCheck(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public String name() {
        return "Cobrança por PIX";
    }

    @Override
    public Result check() {
        return gateway.isReady() ? Result.ok("configurada") : Result.off("sem chave do Mercado Pago");
    }
}
