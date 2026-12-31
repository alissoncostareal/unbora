package com.unbora.api.common.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.stream.Stream;

/** IP de quem fez o pedido, usado nos limites de uso e de tentativas de senha. */
public final class HttpRequestUtil {

    private static final String LOCAL = "127.0.0.1";

    /** Quem pode dizer CF-Connecting-IP: a Cloudflare (https://www.cloudflare.com/ips) ou a rede interna do cluster. */
    private static final List<IpAddressMatcher> TRUSTED_PROXIES = Stream.of(
            "173.245.48.0/20", "103.21.244.0/22", "103.22.200.0/22", "103.31.4.0/22", "141.101.64.0/18",
            "108.162.192.0/18", "190.93.240.0/20", "188.114.96.0/20", "197.234.240.0/22", "198.41.128.0/17",
            "162.158.0.0/15", "104.16.0.0/13", "104.24.0.0/14", "172.64.0.0/13", "131.0.72.0/22",
            "2400:cb00::/32", "2606:4700::/32", "2803:f800::/32", "2405:b500::/32", "2405:8100::/32",
            "2a06:98c0::/29", "2c0f:f248::/32",
            "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "127.0.0.0/8", "::1/128", "fc00::/7"
    ).map(IpAddressMatcher::new).toList();

    private HttpRequestUtil() {}

    public static String getClientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? getClientIp(attributes.getRequest()) : LOCAL;
    }

    public static String getClientIp(HttpServletRequest request) {
        if (request == null) return LOCAL;
        // O Traefik sempre reescreve X-Real-Ip com quem se conectou a ele; os outros cabecalhos o cliente inventa.
        String peer = firstIp(request.getHeader("X-Real-Ip"));
        if (peer == null) peer = firstIp(request.getRemoteAddr());
        if (peer == null) return LOCAL;
        String visitor = firstIp(request.getHeader("CF-Connecting-IP"));
        return visitor != null && isTrustedProxy(peer) ? visitor : peer;
    }

    private static boolean isTrustedProxy(String ip) {
        return TRUSTED_PROXIES.stream().anyMatch(range -> range.matches(ip));
    }

    /** So aceita texto com cara de IP: o resto poderia virar uma consulta de DNS. */
    private static String firstIp(String header) {
        if (header == null) return null;
        String ip = header.split(",")[0].trim();
        return ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}") || ip.matches("[0-9a-fA-F.]*:[0-9a-fA-F:.]+") ? ip : null;
    }
}
