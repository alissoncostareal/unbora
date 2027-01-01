package com.unbora.api.domain.insight;

import com.unbora.api.domain.insight.check.SystemCheck;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SystemStatusTest {

    private static SystemCheck check(String name, java.util.concurrent.Callable<SystemCheck.Result> body) {
        return new SystemCheck() {
            public String name() { return name; }
            public Result check() throws Exception { return body.call(); }
        };
    }

    @Test
    void parteQuebradaNaoDerrubaAsOutras() {
        var parts = new SystemStatus(List.of(
                check("boa", () -> SystemCheck.Result.ok("certo")),
                check("quebrada", () -> { throw new IllegalStateException("senha no texto do erro"); }),
                check("desligada", () -> SystemCheck.Result.off("sem chave")))).parts();
        assertEquals(List.of(SystemCheck.State.OK, SystemCheck.State.DOWN, SystemCheck.State.OFF), parts.stream().map(SystemStatus.Part::state).toList());
        assertEquals("não respondeu", parts.get(1).detail());
    }
}
