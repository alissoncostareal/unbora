package com.unbora.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.unbora.app.R
import com.unbora.core.City
import com.unbora.core.CityClock
import com.unbora.core.Moment
import com.unbora.core.Place
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

/** Hora no relógio da cidade, atualizada a cada virada de minuto enquanto a tela está visível. */
@Composable
fun rememberNow(city: City): Moment {
    val owner = LocalLifecycleOwner.current
    val now by produceState(CityClock.momentAt(city.zone, Instant.now()), city.zone, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = CityClock.momentAt(city.zone, Instant.now())
                delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
            }
        }
    }
    return now
}

/** A ordem dos lugares muda uma vez por dia, no calendário da cidade. */
fun daySeed(city: City): Long =
    Instant.now().atZone(runCatching { ZoneId.of(city.zone) }.getOrDefault(ZoneId.systemDefault())).toLocalDate().toEpochDay()

private val WIDTHS = listOf(100, 88, 75, 62)
private val SIZES = listOf(40, 34, 28, 24)

/** Título que estreita a letra para caber na linha; só depois quebra ou diminui. */
@Composable
fun FitTitle(text: String, modifier: Modifier = Modifier, largest: Int = SIZES.first(), isHeading: Boolean = true) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val max = constraints.maxWidth
        val scale = LocalDensity.current.fontScale
        val style = remember(text, max, scale, largest) {
            fun style(width: Int, size: Int) =
                TextStyle(fontFamily = archivo(width), fontSize = size.sp, lineHeight = (size * 1.06f).sp)
            fun widthOf(value: String, style: TextStyle) =
                measurer.measure(value, style, softWrap = false, maxLines = 1).size.width

            WIDTHS.map { style(it, largest) }.firstOrNull { widthOf(text, it) <= max }
                ?: SIZES.filter { it <= largest }.firstNotNullOfOrNull { size ->
                    WIDTHS.drop(1).map { style(it, size) }.firstOrNull { candidate ->
                        text.split(' ').all { widthOf(it, candidate) <= max } &&
                            measurer.measure(text, candidate, constraints = Constraints(maxWidth = max)).lineCount <= 3
                    }
                }
                ?: style(62, SIZES.last())
        }
        Text(text, style = style, color = Snow, modifier = if (isHeading) Modifier.semantics { heading() } else Modifier)
    }
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Button(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled, shape = Square,
        colors = ButtonDefaults.buttonColors(containerColor = Snow, contentColor = Ground),
    ) { ButtonLabel(text, icon) }
}

@Composable
fun LineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, mark: (@Composable () -> Unit)? = null) {
    OutlinedButton(
        onClick, modifier.heightIn(min = 52.dp), shape = Square, border = BorderStroke(1.dp, Snow.copy(alpha = 0.28f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Snow),
    ) {
        if (mark != null) {
            mark()
            Spacer(Modifier.width(8.dp))
        }
        ButtonLabel(text, icon)
    }
}

/** Aviso de que o lugar entrou em Já fui, com o convite para o story e a volta atrás. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnownNotice(message: String, onStory: () -> Unit, onUndo: () -> Unit) =
    Column(Modifier.padding(12.dp).fillMaxWidth().background(Raised).padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Snow)
        FlowRow {
            QuietButton(LocalWords.current(R.string.post_story), Icons.Story, onStory, Modifier.offset(x = (-12).dp))
            TextButton(onUndo, Modifier.heightIn(min = 48.dp), shape = Square, colors = ButtonDefaults.textButtonColors(contentColor = Mist)) {
                ButtonLabel(LocalWords.current(R.string.undo), null)
            }
        }
    }

/** Ação secundária, sem contorno. */
@Composable
fun QuietButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) =
    TextButton(onClick, modifier.heightIn(min = 48.dp), shape = Square, colors = ButtonDefaults.textButtonColors(contentColor = Snow)) {
        ButtonLabel(text, icon)
    }

@Composable
private fun ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge)
}

/** Fim de uma página da lista: quanto já apareceu e o botão para as próximas. */
@Composable
fun MoreButton(shown: Int, total: Int, page: Int, onMore: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally,
) {
    val words = LocalWords.current
    Text(words(R.string.shown_of, shown, total), style = MaterialTheme.typography.bodyMedium, color = Mist)
    LineButton(words(R.string.show_more, minOf(page, total - shown)), onMore, Modifier.fillMaxWidth())
}

/** Linha tocável com fio embaixo: opções, cidades e lugares salvos. */
@Composable
fun Line(title: String, detail: String?, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!detail.isNullOrBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = Mist)
            }
            trailing()
        }
        HorizontalDivider(color = Hairline)
    }
}

@Composable
fun Notice(title: String, body: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Mist)
        action()
    }
}

/** Ocupa também a margem lateral da coluna em que está. */
fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val placed = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placed.height) { placed.place(-extra / 2, 0) }
}

fun Context.open(uri: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))

fun Context.route(place: Place) {
    val at = "${place.latitude},${place.longitude}"
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$at?q=$at(${Uri.encode(place.name)})"))
    if (geo.resolveActivity(packageManager) != null) launch(geo)
    else open("https://www.openstreetmap.org/?mlat=${place.latitude}&mlon=${place.longitude}#map=17/${place.latitude}/${place.longitude}")
}

fun Context.share(place: Place) {
    val text = listOfNotNull(
        place.name, place.address, place.safeWebsite,
        "https://www.openstreetmap.org/?mlat=${place.latitude}&mlon=${place.longitude}#map=17/${place.latitude}/${place.longitude}",
    ).joinToString("\n")
    launch(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
}

fun Context.launch(intent: Intent) = try {
    startActivity(intent)
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
}
