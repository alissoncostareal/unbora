package com.unbora.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.unbora.app.R
import kotlin.math.roundToInt

/**
 * Régua das próximas 12 horas. Cada barra é um horário e a altura diz quantos lugares estão abertos.
 */
@Composable
fun NightRuler(
    minutes: List<Int>,
    counts: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = LocalWords.current
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState<(Int) -> Unit> { next ->
        val slot = next.coerceIn(minutes.indices)
        if (slot != current) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            onSelect(slot)
        }
    }
    val ink = Snow
    val idle = BarIdle
    val most = counts.maxOrNull()?.coerceAtLeast(1) ?: 1

    // a hora corre da esquerda para a direita em qualquer idioma, como o desenho e o toque
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(64.dp)
                .systemGestureExclusion()
                .semantics {
                    contentDescription = words(R.string.departure)
                    stateDescription = words.list(words.slot(minutes, selected), words.openCount(counts[selected]))
                    progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..minutes.lastIndex.toFloat(), minutes.size - 2)
                    setProgress { value ->
                        val slot = value.roundToInt().coerceIn(minutes.indices)
                        (slot != current).also { if (it) select(slot) }
                    }
                }
                .focusable()
                .pointerInput(minutes.size) {
                    detectTapGestures { select((it.x / size.width * minutes.size).toInt()) }
                }
                .pointerInput(minutes.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        select((change.position.x / size.width * minutes.size).toInt())
                    }
                },
        ) {
            val step = size.width / minutes.size
            val bar = step * 0.5f
            val base = size.height - 6.dp.toPx()
            minutes.indices.forEach { slot ->
                val tall = (base - 8.dp.toPx()) * counts[slot] / most + 3.dp.toPx()
                val left = step * slot + (step - bar) / 2
                drawRect(
                    if (slot == selected) ink else idle,
                    Offset(left, base - tall), Size(bar, tall),
                )
            }
            // a hora escolhida é marcada também pela forma, não só pela cor
            drawRect(ink, Offset(step * selected, size.height - 3.dp.toPx()), Size(step, 3.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(words(R.string.now), style = MaterialTheme.typography.labelMedium, color = Mist)
            Text(words(R.string.more_12h), style = MaterialTheme.typography.labelMedium, color = Mist)
        }
    } }
}

/** [minutes] são minutos do dia, já no relógio da cidade. */
private fun Words.slot(minutes: List<Int>, slot: Int) = this(if (slot == 0) R.string.now_at else R.string.at_time, time(minutes[slot]))
