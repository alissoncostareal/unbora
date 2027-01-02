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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unbora.app.AppState
import com.unbora.app.R
import com.unbora.app.data.Kept
import com.unbora.core.DAY_MINUTES
import com.unbora.core.MapTiles
import com.unbora.core.Moment
import com.unbora.core.OpeningHours
import com.unbora.core.Step
import com.unbora.core.Span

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
    val words = LocalWords.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) onLocate() }
    val story = rememberStory()
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(scroll)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    ) {
        val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp)
        val item = state.find(id)
        if (item == null) {
            Column(sides) {
                BackButton(onBack)
                Notice(words(R.string.gone_title), words(R.string.gone_body))
            }
            return@Column
        }
        val place = item.place
        val now = rememberNow(item.city)
        val distance = state.here?.let { place.point.kmTo(it) }?.takeIf { it < 80 }
        val saved = state.isSaved(id)
        val known = id in state.known

        val photo = askForPhoto(place)
        val steps = LocalSteps.current
        LaunchedEffect(place.id) { steps.add(Step.PLACE_VIEW, place) }
        fun did(step: Step, act: () -> Unit) {
            steps.add(step, place)
            act()
        }
        Row(Modifier.fillMaxWidth().then(sides), Arrangement.SpaceBetween) {
            BackButton(onBack, Modifier.offset(x = (-12).dp))
            SaveButton(saved, { onSave(item, !saved) }, Modifier.offset(x = 12.dp))
        }
        PlacePoster(place, photo, titled = false)
        Column(sides.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FitTitle(place.name, largest = 34)
            Text(words.summary(place), style = MaterialTheme.typography.bodyLarge, color = Mist)
            place.hours?.let { OpenLabel(it, now, Snow) }
        }
        Column(sides.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MainButton(words(R.string.route), { did(Step.DIRECTIONS) { context.route(place) } }, icon = Icons.Route)
            LineButton(words(if (known) R.string.suggest_again else R.string.been), { onKnown(item, !known) }, icon = if (known) Icons.Close else Icons.Check)
            place.safeWebsite?.let { LineButton(words(R.string.website), { did(Step.WEBSITE) { context.open(it) } }, icon = Icons.Globe) }
            place.photosElsewhere?.let { (site, link) -> LineButton(words(R.string.photos_on, site), { did(Step.SOCIAL) { context.open(link) } }, icon = Icons.Globe) }
            LineButton(words(R.string.post_story), { did(Step.SHARE) { story(item, known) } }, icon = Icons.Story)
            LineButton(words(R.string.share), { did(Step.SHARE) { context.share(place) } }, icon = Icons.Share)
        }

        Section(words(R.string.where))
        Text(place.address ?: words(R.string.no_address), style = MaterialTheme.typography.bodyLarge)
        when {
            distance != null -> Text(words(R.string.distance_line, words.distance(distance)), style = MaterialTheme.typography.bodyMedium, color = Mist)
            state.here == null -> LineButton(
                words(R.string.see_distance),
                { if (locationAllowed()) onLocate() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                icon = Icons.Locate,
            )
        }

        BlockMap(place, Modifier.fillMaxWidth().height(180.dp))

        Section(words(R.string.hours))
        val hours = place.hours
        if (hours == null) Text(words(R.string.no_hours), style = MaterialTheme.typography.bodyLarge) else Week(hours, now)
        val page = place.photoPage?.takeIf { photo.sent == null }?.takeIf { it.startsWith("https://") }
        if (photo.shown && page != null) Text(
            words.photoCredit(place, photo),
            Modifier.fillMaxWidth().clickable { context.open(page) }.heightIn(min = 48.dp).padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodySmall, color = Mist,
        )
        Text(
            listOfNotNull(if (photo.shown && page == null) words.photoCredit(place, photo) + "." else null, "${MapTiles.CREDIT}.", words(R.string.osm_note)).joinToString(" "),
            Modifier.fillMaxWidth().clickable(onClickLabel = words(R.string.see_license)) { context.open("https://www.openstreetmap.org/copyright") }
                .heightIn(min = 48.dp).padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodySmall, color = Mist,
        )
        }
    }
}

@Composable
private fun Section(title: String) =
    Text(title, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun OpenLabel(hours: OpeningHours, now: Moment, closed: Color = Mist, style: TextStyle = MaterialTheme.typography.titleMedium) {
    val words = LocalWords.current
    val closes = hours.closesIn(now)
    if (closes != null) {
        Text(words.openUntil(closes, now), style = style, color = OpenGreen)
        return
    }
    Text(words.closed(hours.opensIn(now), now), style = style, color = closed)
}

/** Cada dia é uma faixa de 24 horas. O risco é a hora de agora; o verde, o turno aberto neste momento. */
@Composable
private fun Week(hours: OpeningHours, now: Moment) = Column {
    val words = LocalWords.current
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
                Text(if (today) words(R.string.today) else words.capital(words.day(day)), Modifier.weight(1f), style = style, color = color)
                Text(words.shifts(hours.week[day]), Modifier.weight(1.6f), style = style, color = color, textAlign = TextAlign.End)
            }
            val (ink, green, empty, paper) = listOf(Snow, OpenGreen, Raised, Ground)
            Canvas(Modifier.fillMaxWidth().height(if (today) 14.dp else 6.dp)) {
                fun x(minute: Int) = size.width * minute.coerceIn(0, DAY_MINUTES) / DAY_MINUTES
                fun band(start: Int, end: Int, late: Boolean) {
                    val current = today && open && now.minute + (if (late) DAY_MINUTES else 0) in start until end
                    val shift = if (late) DAY_MINUTES else 0
                    drawRect(
                        if (current) green else color.copy(alpha = if (today) 0.9f else 0.6f),
                        Offset(x(start - shift), 0f), Size(x(end - shift) - x(start - shift), size.height),
                    )
                }
                drawRect(empty)
                // o turno da véspera que passou da meia-noite começa este dia
                hours.week[(day + 6) % 7].filter { it.end > DAY_MINUTES }.forEach { band(it.start, it.end, late = true) }
                hours.week[day].forEach { band(it.start, it.end, late = false) }
                if (today) {
                    // a borda separa o risco da faixa
                    drawRect(paper, Offset(x(now.minute) - 4.dp.toPx(), 0f), Size(8.dp.toPx(), size.height))
                    drawRect(ink, Offset(x(now.minute) - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
                }
            }
        }
    }
}

private fun Words.shifts(spans: List<Span>): String = when {
    spans.isEmpty() -> this(R.string.closed)
    spans.any { it.end - it.start >= DAY_MINUTES } -> this(R.string.hours_24)
    else -> spans.joinToString("\n") { this(R.string.span, time(it.start), time(it.end)) }
}
