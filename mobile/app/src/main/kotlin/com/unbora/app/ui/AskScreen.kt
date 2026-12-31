package com.unbora.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.unbora.app.AppState
import com.unbora.app.R
import com.unbora.app.data.Kept
import com.unbora.core.Advisor
import com.unbora.core.Ask
import com.unbora.core.City
import com.unbora.core.Option

private const val PAGE = 3

/** Humor, companhia e tempo: uma pergunta por tela. A escolha é feita no aparelho. */
@Composable
fun AskScreen(
    state: AppState,
    city: City,
    mood: String,
    onMood: (String) -> Unit,
    onPlace: (String) -> Unit,
    onSave: (Kept, Boolean) -> Unit,
    onKnown: (Kept) -> Unit,
    onRetry: () -> Unit,
) {
    val words = LocalWords.current
    var company by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableIntStateOf(0) }
    val step = if (mood.isEmpty()) 0 else if (company.isEmpty()) 1 else if (minutes == 0) 2 else 3
    val back = {
        when (step) {
            1 -> onMood("")
            2 -> company = ""
            else -> minutes = 0
        }
    }
    BackHandler(step > 0) { back() }

    // cada pergunta começa no topo
    key(step) {
        Column(
            Modifier.fillMaxSize().background(Ground)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) BackButton(back)
                if (step < 3) Text(words(R.string.question_of, step + 1), style = MaterialTheme.typography.titleSmall)
            }
            when (step) {
                0 -> Question(words(R.string.q_mood), state.guide.moods.map(words::option)) { onMood(it) }
                1 -> Question(words(R.string.q_company), state.guide.company.map(words::option)) { company = it }
                2 -> Question(words(R.string.q_time), state.guide.durations.map(words::option)) { minutes = it.toInt() }
                else -> if (state.catalog.places.isEmpty()) {
                    CatalogNotice(state.load, city, onRetry)
                } else {
                    Answer(state, city, Ask(mood, company, minutes), onPlace, onSave, onKnown) {
                        onMood("")
                        company = ""
                        minutes = 0
                    }
                }
            }
        }
    }
}

@Composable
private fun Question(title: String, options: List<Option>, onPick: (String) -> Unit) {
    Text(title, Modifier.padding(vertical = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    Column {
        options.forEach { option ->
            HorizontalDivider(color = Hairline)
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(option.key) }.heightIn(min = 72.dp).padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(option.label, style = MaterialTheme.typography.titleLarge)
                    if (option.note.isNotBlank()) Text(option.note, style = MaterialTheme.typography.bodyMedium, color = Mist)
                }
                Icon(Icons.Right, null, Modifier.size(20.dp), tint = Mist)
            }
        }
    }
}

@Composable
private fun Answer(state: AppState, city: City, ask: Ask, onPlace: (String) -> Unit, onSave: (Kept, Boolean) -> Unit, onKnown: (Kept) -> Unit, onRestart: () -> Unit) {
    val words = LocalWords.current
    val now = rememberNow(city)
    val seed = daySeed(city)
    var ahead by rememberSaveable(ask.mood, ask.company, ask.minutes) { mutableIntStateOf(0) }
    var shown by rememberSaveable(ask.mood, ask.company, ask.minutes, ahead) { mutableIntStateOf(PAGE) }
    val at = now + ahead
    val places = state.catalog.places
    val advice = remember(places, state.known, ask, at, seed, state.near, shown) {
        // um a mais, só para saber se há outra página
        Advisor.advise(places, state.known, ask, at, seed, state.near, shown + 1)
    }
    if (advice.picks.isEmpty()) {
        val next = advice.nextIn
        Notice(
            words(R.string.nothing_fits),
            if (next != null) words(R.string.nothing_fits_next, words.time((at + next).minute))
            else words(R.string.nothing_fits_none),
        ) { if (next != null) MainButton(words(R.string.see_at, words.time((at + next).minute)), { ahead += next }) }
    } else {
        val line = state.guide.moods.firstOrNull { it.key == ask.mood }?.let(words::option)?.line.orEmpty()
        Text(
            line.ifBlank { words(R.string.leave_now) },
            style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() },
        )
        if (ahead > 0) Text(words(R.string.leave_at, words.time(at.minute)), color = Mist)
        advice.picks.take(shown).forEach { pick ->
            val place = pick.place
            val saved = state.isSaved(place.id)
            PlacePost(
                place, pick, state.near?.let { place.point.kmTo(it) }, null, saved,
                { onPlace(place.id) }, { onSave(Kept(place, city), !saved) }, { onKnown(Kept(place, city)) },
                Modifier.bleed(20.dp), why = words.why(pick, ask, state.near),
            )
        }
        if (advice.picks.size > shown) MainButton(words(R.string.more_options), { shown += PAGE }, Modifier.fillMaxWidth())
        else Text(words(R.string.no_more_options), style = MaterialTheme.typography.bodyMedium, color = Mist)
    }
    LineButton(words(R.string.ask_again), onRestart)
}
