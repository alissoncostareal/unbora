package com.unbora.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unbora.app.AppState
import com.unbora.app.data.Kept
import com.unbora.core.DAY_MINUTES
import com.unbora.core.Moment
import com.unbora.core.OpeningHours
import com.unbora.core.Span
import com.unbora.core.clockLabel
import com.unbora.core.distanceLabel

private val DAYS = listOf("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceScreen(
    state: AppState,
    id: String,
    locationAllowed: () -> Boolean,
    onLocate: () -> Unit,
    onSave: (Kept, Boolean) -> Unit,
    onKnown: (Kept, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) onLocate() }
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().statusBarShade(scroll).verticalScroll(scroll)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    ) {
        val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp)
        val item = state.find(id)
        if (item == null) {
            Column(sides.statusBarsPadding()) {
                BackButton(onBack)
                Notice("Lugar fora da lista", "Ele não está mais entre os lugares guardados no aparelho.")
            }
            return@Column
        }
        val place = item.place
        val now = rememberNow(item.city)
        val distance = state.here?.let { place.point.kmTo(it) }?.takeIf { it < 80 }
        val saved = state.isSaved(id)
        val known = id in state.known

        val photo = rememberPlacePhoto(place)
        Box(Modifier.fillMaxWidth().background(tone(place.kind)).clipToBounds()) {
            if (!photo.shown) BigIcon(place.kind, Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = 20.dp).size(260.dp))
            PlacePhoto(photo, Modifier.matchParentSize())
            Column(
                Modifier.fillMaxWidth().statusBarsPadding().then(sides).padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    BackButton(onBack, Modifier.offset(x = (-12).dp))
                    SaveButton(saved, { onSave(item, !saved) }, Modifier.offset(x = 12.dp))
                }
                FitTitle(place.name, Modifier.padding(top = 150.dp))
                Text(place.summary(), style = MaterialTheme.typography.bodyLarge)
                if (photo.shown) Text("Foto: site do lugar", style = MaterialTheme.typography.labelSmall)
            }
        }
        place.hours?.let {
            Box(Modifier.fillMaxWidth().background(Raised).then(sides).padding(vertical = 16.dp)) { OpenLabel(it, now, Snow) }
        }
        Column(sides.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MainButton("Rota", { context.route(place) }, icon = Icons.Route)
            LineButton(if (known) "Voltar a indicar" else "Já conheço", { onKnown(item, !known) }, icon = if (known) Icons.Close else Icons.Check)
            place.safeWebsite?.let { LineButton("Site", { context.open(it) }, icon = Icons.Globe) }
            LineButton("Compartilhar", { context.share(place) }, icon = Icons.Share)
        }

        Section("Onde fica")
        Text(place.address ?: "Endereço não informado. A rota usa o ponto no mapa.", style = MaterialTheme.typography.bodyLarge)
        when {
            distance != null -> Text("A ${distanceLabel(distance)} de você, em linha reta.", style = MaterialTheme.typography.bodyMedium, color = Mist)
            state.here == null -> LineButton(
                "Ver distância",
                { if (locationAllowed()) onLocate() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                icon = Icons.Locate,
            )
        }

        Section("Horários")
        val hours = place.hours
        if (hours == null) Text("Horário não informado.", style = MaterialTheme.typography.bodyLarge) else Week(hours, now)
        Text(
            "Dados de colaboradores do OpenStreetMap. Os horários podem mudar.",
            Modifier.fillMaxWidth().clickable(onClickLabel = "Ver a licença") { context.open("https://www.openstreetmap.org/copyright") }
                .heightIn(min = 48.dp).padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodySmall, color = Mist,
        )
        }
    }
}

/** Depois de rolar, o conteúdo não aparece por trás da hora e da bateria. */
@Composable
private fun Modifier.statusBarShade(scroll: ScrollState): Modifier {
    val height = WindowInsets.statusBars.getTop(LocalDensity.current)
    return drawWithContent {
        drawContent()
        if (scroll.value > 0) drawRect(Ground, size = Size(size.width, height.toFloat()))
    }
}

@Composable
private fun Section(title: String) =
    Text(title, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun OpenLabel(hours: OpeningHours, now: Moment, closed: Color = Mist, style: TextStyle = MaterialTheme.typography.titleMedium) {
    val closes = hours.closesIn(now)
    if (closes != null) {
        val text = if (closes == OpeningHours.ALWAYS) "Aberto 24 horas" else "Aberto até ${clockLabel(now.minute + closes)}"
        Text(text, style = style, color = OpenGreen)
        return
    }
    val opens = hours.opensIn(now)
    val text = if (opens == null) "Fechado" else {
        val then = now + opens
        val day = when ((now.minute + opens) / DAY_MINUTES) {
            0 -> ""
            1 -> "amanhã "
            else -> "${DAYS[then.day].lowercase()} "
        }
        "Fechado. Abre ${day}às ${clockLabel(then.minute)}"
    }
    Text(text, style = style, color = closed)
}

/** Cada dia é uma faixa de 24 horas. O risco coral é a hora de agora; o verde, o turno aberto neste momento. */
@Composable
private fun Week(hours: OpeningHours, now: Moment) = Column {
    val open = hours.isOpen(now)
    repeat(7) { ahead ->
        val day = (now.day + ahead) % 7
        val today = ahead == 0
        val color = if (today) Snow else Mist
        val style = if (today) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
        Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(if (today) "Hoje" else DAYS[day], Modifier.weight(1f), style = style, color = color)
                Text(hours.week[day].label(), Modifier.weight(1.6f), style = style, color = color, textAlign = TextAlign.End)
            }
            Canvas(Modifier.fillMaxWidth().height(if (today) 14.dp else 6.dp)) {
                fun x(minute: Int) = size.width * minute.coerceIn(0, DAY_MINUTES) / DAY_MINUTES
                fun band(start: Int, end: Int, late: Boolean) {
                    val current = today && open && now.minute + (if (late) DAY_MINUTES else 0) in start until end
                    val shift = if (late) DAY_MINUTES else 0
                    drawRect(
                        if (current) OpenGreen else color.copy(alpha = if (today) 0.9f else 0.6f),
                        Offset(x(start - shift), 0f), Size(x(end - shift) - x(start - shift), size.height),
                    )
                }
                drawRect(Raised)
                // o turno da véspera que passou da meia-noite começa este dia
                hours.week[(day + 6) % 7].filter { it.end > DAY_MINUTES }.forEach { band(it.start, it.end, late = true) }
                hours.week[day].forEach { band(it.start, it.end, late = false) }
                if (today) drawRect(Coral, Offset(x(now.minute) - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
            }
        }
    }
}

private fun List<Span>.label(): String = when {
    isEmpty() -> "Fechado"
    any { it.end - it.start >= DAY_MINUTES } -> "24 horas"
    else -> joinToString("\n") { "${clockLabel(it.start)} às ${clockLabel(it.end)}" }
}
