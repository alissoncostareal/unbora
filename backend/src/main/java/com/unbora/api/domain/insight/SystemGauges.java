package com.unbora.api.domain.insight;

import com.unbora.api.domain.insight.check.SystemCheck;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Leva o estado de cada parte do sistema para o Grafana: 1 funciona, 0 parou. O que nao foi configurado fica de fora. */
@Component
class SystemGauges {

    private final SystemStatus status;
    private final MeterRegistry meters;
    private final Map<String, Double> states = new ConcurrentHashMap<>();

    SystemGauges(SystemStatus status, MeterRegistry meters) {
        this.status = status;
        this.meters = meters;
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT40S")
    void refresh() {
        for (SystemStatus.Part part : status.parts()) {
            if (part.state() == SystemCheck.State.OFF) continue;
            states.put(part.name(), part.state() == SystemCheck.State.OK ? 1.0 : 0.0);
            Gauge.builder("unbora.part.up", states, all -> all.get(part.name())).tag("part", part.name()).register(meters);
        }
    }
}
