package com.unbora.api.domain.insight;

import com.unbora.api.domain.insight.check.SystemCheck;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/** Roda todas as verificacoes ao mesmo tempo: uma parte fora do ar nao soma espera com as outras. */
@Component
public class SystemStatus {

    private static final int TIMEOUT_SECONDS = 5;
    private static final Executor THREADS = task -> Thread.ofVirtual().name("system-check").start(task);

    public record Part(String name, SystemCheck.State state, String detail, long ms) {}
    public record Process(long uptimeMinutes, long memoryMb, long memoryLimitMb) {}

    private final List<SystemCheck> checks;

    public SystemStatus(List<SystemCheck> checks) {
        this.checks = checks;
    }

    public List<Part> parts() {
        return checks.stream().map(this::run).toList().stream().map(CompletableFuture::join).toList();
    }

    private CompletableFuture<Part> run(SystemCheck check) {
        return CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            SystemCheck.Result result;
            try {
                result = check.check();
            } catch (Exception e) {
                result = SystemCheck.Result.down("não respondeu");
            }
            return new Part(check.name(), result.state(), result.detail(), (System.nanoTime() - start) / 1_000_000);
        }, THREADS).completeOnTimeout(new Part(check.name(), SystemCheck.State.DOWN, "não respondeu em " + TIMEOUT_SECONDS + " segundos",
                TIMEOUT_SECONDS * 1000L), TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    public Process process() {
        Runtime runtime = Runtime.getRuntime();
        return new Process(ManagementFactory.getRuntimeMXBean().getUptime() / 60_000,
                (runtime.totalMemory() - runtime.freeMemory()) / 1_048_576, runtime.maxMemory() / 1_048_576);
    }
}
