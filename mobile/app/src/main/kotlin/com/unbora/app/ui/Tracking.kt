package com.unbora.app.ui

import android.os.Process
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import com.unbora.app.data.Steps

/** Onde as telas anotam o que a pessoa fez. */
val LocalSteps = staticCompositionLocalOf<Steps> { error("sem registro de passos") }

/** Mede quanto a tela levou, do toque que a abriu até o segundo quadro desenhado. */
class ScreenTimer(private val steps: Steps) {
    private var asked = 0L
    private var coldStart = true

    fun navigating() {
        asked = SystemClock.uptimeMillis()
    }

    fun drawn(page: String) {
        val now = SystemClock.uptimeMillis()
        if (coldStart) {
            coldStart = false
            val sinceStart = now - Process.getStartUptimeMillis()
            // processo acordado antes pelo sistema não diz quanto a abertura levou
            if (sinceStart < 30_000) steps.time("/abrir", "CARGA", sinceStart)
        } else if (asked > 0) {
            steps.time(page, "TROCA", now - asked)
        }
        asked = 0
    }
}

@Composable
fun TimeScreen(timer: ScreenTimer, page: String?) = LaunchedEffect(page) {
    if (page == null) return@LaunchedEffect
    repeat(2) { withFrameNanos { } }
    timer.drawn(page)
}
