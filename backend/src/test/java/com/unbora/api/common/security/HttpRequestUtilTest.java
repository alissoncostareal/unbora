package com.unbora.api.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HttpRequestUtilTest {

    @Test
    void acreditaNaCloudflareENaRedeInterna() {
        assertEquals("203.0.113.9", ip("172.70.1.1", "203.0.113.9"));
        assertEquals("2001:db8::9", ip("2606:4700::1", "2001:db8::9"));
        assertEquals("203.0.113.9", ip("10.42.0.1", "203.0.113.9"));
    }

    @Test
    void quemBateDiretoNoServidorNaoEscolheOProprioIp() {
        assertEquals("198.51.100.7", ip("198.51.100.7", "203.0.113.9"));
    }

    @Test
    void ignoraTextoQueNaoEIp() {
        assertEquals("172.70.1.1", ip("172.70.1.1", "exemplo.com"));
    }

    @Test
    void ignoraXForwardedFor() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.7");
        request.addHeader("X-Forwarded-For", "203.0.113.9");
        assertEquals("198.51.100.7", HttpRequestUtil.getClientIp(request));
    }

    private static String ip(String peer, String visitor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.42.0.5");
        request.addHeader("X-Real-Ip", peer);
        request.addHeader("CF-Connecting-IP", visitor);
        return HttpRequestUtil.getClientIp(request);
    }
}
