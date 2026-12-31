package com.unbora.api.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductionSecretCheckTest {

    private static final String PUBLIC = "https://api.exemplo.com";

    @Test
    void producaoNaoSobeComChaveConhecida() {
        assertThrows(IllegalStateException.class, () -> new ProductionSecretCheck("", PUBLIC));
        assertThrows(IllegalStateException.class, () -> new ProductionSecretCheck("unbora-super-secret-jwt-key", PUBLIC));
        assertDoesNotThrow(() -> new ProductionSecretCheck("uma-chave-propria-e-longa", PUBLIC));
        assertDoesNotThrow(() -> new ProductionSecretCheck("", ""));
    }
}
