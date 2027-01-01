package com.unbora.api.domain.insight.log;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unbora.api.common.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Le do Kubernetes os servicos do Unbora e o que cada um escreve no log. A permissao (k8s/vps/observability.yaml) e so de
 * leitura, so neste namespace e sem acesso aos segredos. Fora do servidor nao ha o que ler.
 */
@Component
public class ClusterLogs {

    private static final Logger log = LoggerFactory.getLogger(ClusterLogs.class);
    private static final int LINE = 2000;

    public record Service(String pod, String name, boolean ready, int restarts, String lastProblem, String startedAt, Integer cpuMilli, Integer memoryMb) {}

    private final ObjectMapper json = new ObjectMapper();
    private final String url;
    private final Path account;
    private HttpClient http;

    @Autowired
    ClusterLogs(@Value("${KUBERNETES_SERVICE_HOST:}") String host, @Value("${KUBERNETES_SERVICE_PORT_HTTPS:443}") String port) {
        this(host.isBlank() ? "" : "https://" + host + ":" + port, Path.of("/var/run/secrets/kubernetes.io/serviceaccount"));
    }

    ClusterLogs(String url, Path account) {
        this.url = url;
        this.account = account;
    }

    public boolean available() {
        return !url.isBlank() && Files.isReadable(account.resolve("token"));
    }

    public List<Service> services() {
        if (!available()) return List.of();
        JsonNode pods = read(get("/api/v1/namespaces/" + namespace() + "/pods"));
        Map<String, int[]> usage = usage();
        List<Service> found = new ArrayList<>();
        for (JsonNode pod : pods.path("items")) {
            String name = pod.at("/metadata/name").asText();
            JsonNode status = pod.at("/status/containerStatuses/0");
            int[] used = usage.get(name);
            found.add(new Service(name, pod.at("/metadata/labels/app").asText(name), status.path("ready").asBoolean(false),
                    status.path("restartCount").asInt(0), problem(pod, status), pod.at("/status/startTime").asText(null),
                    used == null ? null : used[0], used == null ? null : used[1]));
        }
        found.sort(Comparator.comparing(Service::name));
        return found;
    }

    /** As ultimas linhas de um servico, com a hora de cada uma. */
    public List<String> tail(String pod, int lines, boolean previous) {
        if (!available()) return List.of();
        // o nome vai no endereco: so vale um que existe neste namespace
        if (services().stream().noneMatch(one -> one.pod().equals(pod))) throw ApiException.notFound("Serviço não encontrado");
        return lines(pod, "&tailLines=" + lines + (previous ? "&previous=true" : ""));
    }

    /** O que um servico de {@link #services()} escreveu desde um instante. */
    List<String> since(Service service, Instant from, int lines) {
        return lines(service.pod(), "&tailLines=" + lines + (from == null ? "" : "&sinceTime=" + from.truncatedTo(ChronoUnit.SECONDS)));
    }

    private List<String> lines(String pod, String options) {
        return get("/api/v1/namespaces/" + namespace() + "/pods/" + pod + "/log?timestamps=true" + options).lines().map(line -> Redactor.clean(line.replaceAll("\\e\\[[\\d;]*m", ""), LINE)).toList();
    }

    private static String problem(JsonNode pod, JsonNode status) {
        String waiting = status.at("/state/waiting/reason").asText("");
        if (!waiting.isEmpty()) return waiting;
        String ended = status.at("/lastState/terminated/reason").asText("");
        if (!ended.isEmpty()) return ended;
        return status.isMissingNode() ? pod.at("/status/phase").asText(null) : null;
    }

    /** CPU em milesimos e memoria em MB. Sem o metrics-server a tela so fica sem esses numeros. */
    private Map<String, int[]> usage() {
        Map<String, int[]> found = new HashMap<>();
        try {
            for (JsonNode pod : read(get("/apis/metrics.k8s.io/v1beta1/namespaces/" + namespace() + "/pods")).path("items")) {
                double cpu = 0;
                double memory = 0;
                for (JsonNode container : pod.path("containers")) {
                    cpu += quantity(container.at("/usage/cpu").asText("0"));
                    memory += quantity(container.at("/usage/memory").asText("0"));
                }
                found.put(pod.at("/metadata/name").asText(), new int[]{(int) Math.round(cpu * 1000), (int) Math.round(memory / 1_048_576)});
            }
        } catch (RuntimeException e) {
            log.debug("Sem medidas de uso: {}", e.getMessage());
        }
        return found;
    }

    static double quantity(String value) {
        int end = value.length();
        while (end > 0 && Character.isLetter(value.charAt(end - 1))) end--;
        double number = end == 0 ? 0 : Double.parseDouble(value.substring(0, end));
        return number * switch (value.substring(end)) {
            case "n" -> 1e-9;
            case "u" -> 1e-6;
            case "m" -> 1e-3;
            case "k" -> 1e3;
            case "M" -> 1e6;
            case "G" -> 1e9;
            case "Ki" -> 1024;
            case "Mi" -> 1_048_576;
            case "Gi" -> 1_073_741_824;
            default -> 1;
        };
    }

    private JsonNode read(String body) {
        try {
            return json.readTree(body);
        } catch (IOException e) {
            throw new IllegalStateException("resposta do servidor ilegível", e);
        }
    }

    private String namespace() {
        return file("namespace");
    }

    private String file(String name) {
        try {
            return Files.readString(account.resolve(name)).trim();
        } catch (IOException e) {
            throw new IllegalStateException("conta do serviço ilegível", e);
        }
    }

    private String get(String path) {
        try {
            // o token gira sozinho: le a cada pedido
            HttpRequest request = HttpRequest.newBuilder(URI.create(url + path)).timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + file("token")).build();
            HttpResponse<String> answer = client().send(request, HttpResponse.BodyHandlers.ofString());
            if (answer.statusCode() != 200) throw new IllegalStateException("Kubernetes respondeu HTTP " + answer.statusCode());
            return answer.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("leitura interrompida", e);
        } catch (IOException e) {
            throw new IllegalStateException("Kubernetes não respondeu", e);
        }
    }

    private synchronized HttpClient client() {
        if (http == null) {
            HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3));
            if (url.startsWith("https:")) builder.sslContext(clusterTrust());
            http = builder.build();
        }
        return http;
    }

    /** O certificado do cluster e proprio: confia so nele. */
    private SSLContext clusterTrust() {
        try (InputStream file = Files.newInputStream(account.resolve("ca.crt"))) {
            KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
            store.load(null, null);
            int n = 0;
            for (var certificate : CertificateFactory.getInstance("X.509").generateCertificates(file)) store.setCertificateEntry("ca" + n++, certificate);
            TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trust.init(store);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trust.getTrustManagers(), null);
            return context;
        } catch (Exception e) {
            throw new IllegalStateException("certificado do cluster ilegível", e);
        }
    }
}
