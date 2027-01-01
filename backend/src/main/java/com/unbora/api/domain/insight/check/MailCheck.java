package com.unbora.api.domain.insight.check;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(4)
class MailCheck implements SystemCheck {

    private final boolean ready;

    MailCheck(@Value("${spring.mail.password:}") String password) {
        this.ready = !password.isBlank();
    }

    @Override
    public String name() {
        return "Envio de e-mail";
    }

    @Override
    public Result check() {
        return ready ? Result.ok("configurado") : Result.off("sem chave: nenhum e-mail sai");
    }
}
