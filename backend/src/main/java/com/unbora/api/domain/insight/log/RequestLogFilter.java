package com.unbora.api.domain.insight.log;

import com.unbora.api.security.AdminPrincipal;
import com.unbora.api.security.JwtAuthenticationFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.UUID;

/** Uma linha por pedido: rota, resultado, tempo e quem fez. Nunca guarda corpo, IP ou parametros do endereco. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
class RequestLogFilter extends OncePerRequestFilter {

    private final LogStore logs;

    RequestLogFilter(LogStore logs) {
        this.logs = logs;
    }

    /** As telas de acompanhamento se atualizam sozinhas e encheriam o registro com elas mesmas. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equals(request.getMethod()) || "/health".equals(path) || path.startsWith("/admin/logs") || path.startsWith("/admin/insights")
                || "/admin/events/pending-count".equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        long start = System.nanoTime();
        String id = UUID.randomUUID().toString().substring(0, 8);
        MDC.put(LogEntry.REQUEST_ID, id);
        int status = 500;
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            MDC.remove(LogEntry.REQUEST_ID);
            logs.add(entry(request, status, (System.nanoTime() - start) / 1_000_000, id));
        }
    }

    private static LogEntry entry(HttpServletRequest request, int status, long ms, String id) {
        Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        AdminPrincipal who = (AdminPrincipal) request.getAttribute(JwtAuthenticationFilter.PRINCIPAL);
        boolean team = request.getRequestURI().startsWith("/admin/") && !"GET".equals(request.getMethod());
        LogEntry.Level level = status >= 500 ? LogEntry.Level.ERROR : status >= 400 ? LogEntry.Level.WARN : LogEntry.Level.INFO;
        return new LogEntry(team ? LogEntry.Kind.TEAM : LogEntry.Kind.REQUEST, level, null,
                request.getMethod() + " " + (route == null ? "(sem rota)" : route),
                // o endereco exato diz qual item a equipe mexeu
                team ? request.getRequestURI() : null,
                who == null ? null : team ? who.email() : who.id(), status, ms, id);
    }
}
