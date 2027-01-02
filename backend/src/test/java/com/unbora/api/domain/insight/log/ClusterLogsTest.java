package com.unbora.api.domain.insight.log;

import com.sun.net.httpserver.HttpServer;
import com.unbora.api.common.exception.ApiException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClusterLogsTest {

    private static final String PODS = """
            {"items":[{"metadata":{"name":"api-1","labels":{"app":"unbora-backend"}},"status":{"startTime":"2027-01-01T10:00:00Z",
            "containerStatuses":[{"ready":true,"restartCount":2,"state":{"running":{}},"lastState":{"terminated":{"reason":"OOMKilled"}}}]}}]}""";
    private static final String USAGE = """
            {"items":[{"metadata":{"name":"api-1"},"containers":[{"usage":{"cpu":"250m","memory":"512Mi"}}]}]}""";

    @TempDir
    Path account;
    private HttpServer server;
    private ClusterLogs cluster;

    @BeforeEach
    void start() throws Exception {
        Files.writeString(account.resolve("token"), "t");
        Files.writeString(account.resolve("namespace"), "unbora\n");
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        answer("/api/v1/namespaces/unbora/pods", PODS);
        answer("/apis/metrics.k8s.io/v1beta1/namespaces/unbora/pods", USAGE);
        answer("/api/v1/namespaces/unbora/pods/api-1/log", "hora \u001b[32mINFO\u001b[0m pronto password=abc\n");
        server.start();
        cluster = new ClusterLogs("http://127.0.0.1:" + server.getAddress().getPort(), account);
    }

    private void answer(String path, String body) {
        server.createContext(path, exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders("Bearer t".equals(exchange.getRequestHeaders().getFirst("Authorization")) ? 200 : 401, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void mostraEstadoUsoEMotivoDaUltimaQueda() {
        assertEquals(List.of(new ClusterLogs.Service("api-1", "unbora-backend", true, 2, "OOMKilled", "2027-01-01T10:00:00Z", 250, 512)), cluster.services());
    }

    @Test
    void logVemSemCorESemSenha() {
        assertEquals(List.of("hora INFO pronto password=***"), cluster.tail("api-1", 10, false));
    }

    @Test
    void servicoDesconhecidoNaoViraEndereco() {
        assertThrows(ApiException.class, () -> cluster.tail("../../secrets", 10, false));
    }

    @Test
    void foraDoServidorFicaVazio() {
        ClusterLogs local = new ClusterLogs("", account);
        assertFalse(local.available());
        assertTrue(local.services().isEmpty());
    }
}
