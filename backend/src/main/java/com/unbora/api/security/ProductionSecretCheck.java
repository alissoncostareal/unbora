package com.unbora.api.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Este repositorio e publico: em producao, a chave de exemplo deixaria qualquer um assinar uma sessao de administrador. */
@Component
public class ProductionSecretCheck {

    public ProductionSecretCheck(@Value("${unbora.jwt.secret:}") String jwtSecret,
                                 @Value("${unbora.public-base-url:}") String publicBaseUrl) {
        boolean production = publicBaseUrl != null && publicBaseUrl.startsWith("https://");
        boolean weak = jwtSecret == null || jwtSecret.isBlank() || jwtSecret.startsWith("unbora-super-secret");
        if (production && weak) {
            throw new IllegalStateException("ADMIN_JWT_SECRET ausente ou igual ao exemplo do repositorio. A API nao sobe assim.");
        }
    }
}
