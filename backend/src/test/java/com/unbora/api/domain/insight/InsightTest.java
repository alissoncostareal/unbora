package com.unbora.api.domain.insight;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.security.AdminPrincipal;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InsightTest {

    private static final String DEVICE = "0f8fad5b-d9cb-469f-a165-70867728950e";

    private final TimingStore timings = mock(TimingStore.class);
    private final UsageStore usage = mock(UsageStore.class);
    private final InsightController controller = new InsightController(timings, usage);

    @Test
    void percentilCaiNaFaixaCerta() {
        long[] counts = new long[Durations.LIMITS.length + 1];
        counts[Durations.bucket(40)] = 95;
        counts[Durations.bucket(2500)] = 5;
        assertEquals(50, Durations.percentile(counts, 0.95));
        assertTrue(Durations.percentile(counts, 0.99) > 2000);
        assertEquals(0, Durations.percentile(new long[counts.length], 0.95));
    }

    @Test
    void tempoAcimaDaUltimaFaixaNaoQuebra() {
        long[] counts = new long[Durations.LIMITS.length + 1];
        counts[Durations.bucket(500_000)] = 1;
        assertEquals(60_000, Durations.percentile(counts, 0.95));
    }

    @Test
    void telaDesconhecidaOuTempoAbsurdoNaoEntra() {
        controller.timings(new InsightController.Timings("site", List.of(
                new InsightController.PageTiming("/home", "LCP", 1234.4),
                new InsightController.PageTiming("/inventada", "LCP", 10),
                new InsightController.PageTiming("/home", "OUTRA", 10),
                new InsightController.PageTiming("/home", "LCP", Double.NaN),
                new InsightController.PageTiming("/home", "LCP", -1))));
        verify(timings).record("site", "LCP /home", 1234, false);
        verifyNoMoreInteractions(timings);
    }

    @Test
    void usoGuardaSoOQueConhece() {
        controller.usage(new InsightController.Usage("app", DEVICE, List.of(
                new UsageStore.Event("SAVE", "osm-node-1", "BAR", "Fortaleza"),
                new UsageStore.Event("PLACE_VIEW", "../segredo", "bar; drop", null),
                new UsageStore.Event("INVENTADO", "osm-node-1", "BAR", null))), new AdminPrincipal("u1", "a@b.test", "Ana", "USER"));
        verify(usage).save("app", DEVICE, "u1", List.of(
                new UsageStore.Event("SAVE", "osm-node-1", "BAR", "Fortaleza"),
                new UsageStore.Event("PLACE_VIEW", null, null, null)));
    }

    @Test
    void envioForaDoCombinadoERecusado() {
        var one = new UsageStore.Event("OPEN", null, null, null);
        assertThrows(ApiException.class, () -> controller.usage(new InsightController.Usage("outro", DEVICE, List.of(one)), null));
        assertThrows(ApiException.class, () -> controller.usage(new InsightController.Usage("app", "x", List.of(one)), null));
        assertThrows(ApiException.class, () -> controller.usage(new InsightController.Usage("app", DEVICE, Collections.nCopies(51, one)), null));
        verify(usage, never()).save(any(), any(), any(), anyList());
    }

    @Test
    void muitosEnviosSeguidosParam() {
        var body = new InsightController.Timings("site", List.of());
        for (int i = 0; i < 60; i++) controller.timings(body);
        assertThrows(ApiException.class, () -> controller.timings(body));
        controller.newMinute();
        assertDoesNotThrow(() -> controller.timings(body));
    }
}
