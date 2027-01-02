package com.unbora.api.domain.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/** Confere se o aviso veio mesmo do Mercado Pago. Sem a chave configurada, nenhum aviso e aceito. */
@Component
public class MercadoPagoSignature {

    private final String secret;

    public MercadoPagoSignature(@Value("${unbora.payments.mercadopago.webhook-secret:}") String secret) {
        this.secret = secret.trim();
    }

    public boolean matches(String header, String requestId, String dataId) {
        if (secret.isEmpty() || header == null || dataId == null) return false;
        String ts = "";
        String sent = "";
        for (String part : header.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length != 2) continue;
            if (pair[0].equals("ts")) ts = pair[1];
            if (pair[0].equals("v1")) sent = pair[1];
        }
        String signed = "id:" + dataId.toLowerCase(Locale.ROOT) + ";" + (requestId == null ? "" : "request-id:" + requestId + ";") + "ts:" + ts + ";";
        return MessageDigest.isEqual(hmac(signed).getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }

    String hmac(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
