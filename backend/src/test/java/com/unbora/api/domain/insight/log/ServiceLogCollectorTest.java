package com.unbora.api.domain.insight.log;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ServiceLogCollectorTest {

    private static final Instant FIRST = Instant.parse("2027-01-01T10:00:00.100Z");
    private static final Instant SECOND = Instant.parse("2027-01-01T10:00:00.200Z");

    private final ClusterLogs cluster = mock(ClusterLogs.class);
    private final LogStore logs = mock(LogStore.class);
    private final ServiceLogCollector collector = new ServiceLogCollector(cluster, logs);

    private static ClusterLogs.Service service(String pod, String name) {
        return new ClusterLogs.Service(pod, name, true, 0, null, null, null, null);
    }

    @Test
    void guardaCadaLinhaUmaVezSoESemAsVerificacoesDeSaude() {
        var postgres = service("postgres-0", "postgres");
        when(cluster.available()).thenReturn(true);
        when(cluster.services()).thenReturn(List.of(postgres, service("api-1", "unbora-backend")));
        when(cluster.since(eq(postgres), any(), anyInt())).thenReturn(List.of(
                FIRST + " ja guardada", SECOND + " ERROR: relation nao existe", "2027-01-01T10:00:01Z GET /health 200"));
        when(logs.lastOf("postgres")).thenReturn(FIRST);

        collector.collect();
        collector.collect();

        verify(logs, times(1)).add(eq(SECOND), argThat(one -> one.kind() == LogEntry.Kind.SERVICE && one.level() == LogEntry.Level.ERROR
                && one.source().equals("postgres") && one.message().equals("ERROR: relation nao existe")));
        verify(logs, times(1)).add(any(), any());
        verify(cluster, never()).since(argThat(one -> one != null && one.name().equals("unbora-backend")), any(), anyInt());
    }

    @Test
    void servicoParadoNaoImpedeOsOutros() {
        var broken = service("web-1", "unbora-web");
        var good = service("rabbitmq-0", "rabbitmq");
        when(cluster.available()).thenReturn(true);
        when(cluster.services()).thenReturn(List.of(broken, good));
        when(cluster.since(eq(broken), any(), anyInt())).thenThrow(new IllegalStateException("parado"));
        when(cluster.since(eq(good), any(), anyInt())).thenReturn(List.of(FIRST + " pronto"));
        collector.collect();
        verify(logs).add(eq(FIRST), any());
    }
}
