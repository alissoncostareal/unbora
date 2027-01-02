package com.unbora.api.domain.insight.log;

import com.unbora.api.security.AdminPrincipal;
import com.unbora.api.security.JwtAuthenticationFilter;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RequestLogFilterTest {

    private final LogStore logs = mock(LogStore.class);
    private final RequestLogFilter filter = new RequestLogFilter(logs);

    private LogEntry run(String method, String path, String route, int status) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setQueryString("email=ana@exemplo.com");
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, route);
            req.setAttribute(JwtAuthenticationFilter.PRINCIPAL, new AdminPrincipal("u1", "ana@exemplo.com", "Ana", "ADMIN"));
            ((MockHttpServletResponse) res).setStatus(status);
        });
        ArgumentCaptor<LogEntry> saved = ArgumentCaptor.forClass(LogEntry.class);
        verify(logs).add(saved.capture());
        return saved.getValue();
    }

    @Test
    void pedidoDePessoaLevaSoARotaEOId() throws Exception {
        LogEntry entry = run("GET", "/users/u1", "/users/{id}", 404);
        assertEquals(LogEntry.Kind.REQUEST, entry.kind());
        assertEquals(LogEntry.Level.WARN, entry.level());
        assertEquals("GET /users/{id}", entry.message());
        assertEquals("u1", entry.actor());
        assertNull(entry.detail());
    }

    @Test
    void mudancaNoPainelDizQuemEOQue() throws Exception {
        LogEntry entry = run("DELETE", "/admin/bans/7", "/admin/bans/{id}", 200);
        assertEquals(LogEntry.Kind.TEAM, entry.kind());
        assertEquals("ana@exemplo.com", entry.actor());
        assertEquals("/admin/bans/7", entry.detail());
    }

    @Test
    void falhaQueEscapaContaComoErroEContinuaSubindo() {
        assertThrows(ServletException.class, () -> filter.doFilter(new MockHttpServletRequest("GET", "/x"), new MockHttpServletResponse(),
                (req, res) -> { throw new ServletException("quebrou"); }));
        verify(logs).add(argThat(entry -> entry.status() == 500 && entry.level() == LogEntry.Level.ERROR));
    }

    @Test
    void aPropriaTelaNaoEntra() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/admin/logs"), new MockHttpServletResponse(), (req, res) -> {});
        verify(logs, never()).add(any());
    }
}
