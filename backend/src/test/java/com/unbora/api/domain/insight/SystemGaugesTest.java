package com.unbora.api.domain.insight;

import com.unbora.api.domain.insight.check.SystemCheck.State;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SystemGaugesTest {

    @Test
    void acompanhaAMudancaEIgnoraOQueNaoFoiConfigurado() {
        SystemStatus status = mock(SystemStatus.class);
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        SystemGauges gauges = new SystemGauges(status, meters);
        when(status.parts()).thenReturn(List.of(new SystemStatus.Part("Banco", State.OK, "", 1), new SystemStatus.Part("E-mail", State.OFF, "", 1)));
        gauges.refresh();
        assertEquals(1, meters.get("unbora.part.up").tag("part", "Banco").gauge().value());
        assertNull(meters.find("unbora.part.up").tag("part", "E-mail").gauge());

        when(status.parts()).thenReturn(List.of(new SystemStatus.Part("Banco", State.DOWN, "", 1)));
        gauges.refresh();
        assertEquals(0, meters.get("unbora.part.up").tag("part", "Banco").gauge().value());
    }
}
