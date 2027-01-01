package com.unbora.api.domain.insight.check;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackupCheckTest {

    private final Instant now = Instant.parse("2027-01-02T12:00:00Z");

    @Test
    void backupVelhoOuComFalhaAparece() {
        assertEquals(SystemCheck.State.OK, BackupCheck.judge(true, "diario, 1 MB", now.minus(Duration.ofHours(8)), now).state());
        assertEquals(SystemCheck.State.DOWN, BackupCheck.judge(true, "diario, 1 MB", now.minus(Duration.ofHours(31)), now).state());
        assertEquals(SystemCheck.State.DOWN, BackupCheck.judge(false, "falhou", now.minus(Duration.ofHours(1)), now).state());
    }
}
