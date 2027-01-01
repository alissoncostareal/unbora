package com.unbora.api.domain.insight;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;

/** Mede cada pedido pelo desenho da rota (/places/{id}), nunca pelo endereco, que pode levar um dado pessoal. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestTimingFilter extends OncePerRequestFilter {

    private final TimingStore timings;

    public RequestTimingFilter(TimingStore timings) {
        this.timings = timings;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "OPTIONS".equals(request.getMethod()) || "/health".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        long start = System.nanoTime();
        boolean failed = true;
        try {
            chain.doFilter(request, response);
            failed = response.getStatus() >= 500;
        } finally {
            // sem rota: endereco que nao existe ou pedido barrado antes de chegar ao controller
            Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String name = route == null ? "(sem rota)" : request.getMethod() + " " + route;
            timings.record(TimingStore.API, name, (System.nanoTime() - start) / 1_000_000, failed);
        }
    }
}
