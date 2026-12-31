package com.unbora.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.app.AppState
import com.unbora.app.data.Kept
import com.unbora.core.City
import com.unbora.core.Deck
import com.unbora.core.Feed
import com.unbora.core.Kind
import com.unbora.core.Place
import com.unbora.core.PlaceSearch
import com.unbora.core.clockLabel
import com.unbora.core.distanceLabel

private const val PAGE = 20

/** Explorar: busca, hora da saída, filtro por tipo e a lista inteira. */
@Composable
fun ExploreScreen(
    state: AppState,
    city: City,
    query: String,
    onQuery: (String) -> Unit,
    filter: Kind?,
    onFilter: (Kind?) -> Unit,
    onPlace: (String) -> Unit,
    onSave: (Kept, Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val places = state.catalog.places
    val now = rememberNow(city)
    val seed = daySeed(city)
    var slot by rememberSaveable(city.key) { mutableIntStateOf(0) }
    val offsets = remember(now) { Deck.slots(now) }
    val times = remember(now) { offsets.map { (now + it).minute } }
    val counts = remember(places, state.known, now) { offsets.map { Deck.count(places, state.known, now + it) } }
    val deck = remember(places, state.known, now, slot, seed) { Deck.at(places, state.known, now + offsets[slot], seed) }
    val unknown = remember(places, state.known, seed) { Deck.withoutHours(places, state.known, seed) }
    val kinds = remember(deck) { val at = now + offsets[slot]; deck.groupingBy { it.place.kind }.eachCount().toList().sortedWith(compareByDescending<Pair<Kind, Int>> { Feed.suits(it.first, at) }.thenByDescending { it.second }) }
    val picked = filter?.takeIf { kind -> kinds.any { it.first == kind } }
    val listed = remember(deck, picked) { if (picked == null) deck else deck.filter { it.place.kind == picked } }
    val unlisted = remember(unknown, picked) { if (picked == null) unknown else unknown.filter { it.kind == picked } }
    val found = remember(places, query) { PlaceSearch.find(places, query) }
    var shown by rememberSaveable(city.key, slot, picked, query) { mutableIntStateOf(PAGE) }
    var shownUnlisted by rememberSaveable(city.key, slot, picked) { mutableIntStateOf(PAGE) }
    BackHandler(query.isNotEmpty()) { onQuery("") }

    fun detail(place: Place) = listOfNotNull(place.summary(), state.near?.let { distanceLabel(place.point.kmTo(it)) }).joinToString(", ")
    val save: @Composable (Place) -> Unit = { place ->
        val saved = state.isSaved(place.id)
        SaveButton(saved, { onSave(Kept(place, city), !saved) })
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        TextField(
            query, onQuery, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            placeholder = { Text("Nome, tipo ou bairro em ${city.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Search, null, Modifier.size(20.dp)) },
            trailingIcon = if (query.isEmpty()) null else {
                { IconButton({ onQuery("") }) { Icon(Icons.Close, "Limpar busca", Modifier.size(20.dp)) } }
            },
            singleLine = true, shape = Square,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { focus.clearFocus() },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Raised, unfocusedContainerColor = Raised, cursorColor = Snow,
                focusedIndicatorColor = Snow, unfocusedIndicatorColor = Color.Transparent,
                focusedPlaceholderColor = Mist, unfocusedPlaceholderColor = Mist,
                focusedLeadingIconColor = Snow, unfocusedLeadingIconColor = Mist,
            ),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (places.isEmpty()) {
                item(key = "aviso") { CatalogNotice(state.load, city, onRetry, Modifier.padding(20.dp)) }
                return@LazyColumn
            }
            if (query.isNotBlank()) {
                if (found.isEmpty()) item(key = "nada") {
                    Notice("Nada com esse nome", "Tente o tipo do lugar ou o bairro.", Modifier.padding(20.dp))
                }
                items(found.take(shown), key = { "f" + it.id }) { place ->
                    PlaceRow(place, detail(place), { onPlace(place.id) }, status = {
                        place.hours?.let { OpenLabel(it, now, style = MaterialTheme.typography.labelMedium) }
                    }) { save(place) }
                }
                if (found.size > shown) item(key = "mais") { MoreButton(shown, found.size, PAGE) { shown += PAGE } }
                return@LazyColumn
            }
            item(key = "hora") {
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Heading("Que horas você sai?", Modifier.weight(1f).alignByBaseline())
                        Text(if (slot == 0) "Agora" else clockLabel(times[slot]), Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineSmall)
                    }
                    Text("Arraste para ver o que abre mais tarde.", style = MaterialTheme.typography.bodyMedium, color = Mist)
                    NightRuler(times, counts, slot, { slot = it }, Modifier.padding(top = 6.dp))
                }
            }
            if (deck.isEmpty()) item(key = "vazio") {
                val next = counts.indices.firstOrNull { it > slot && counts[it] > 0 } ?: counts.indices.firstOrNull { counts[it] > 0 }
                Notice(
                    "Nada aberto nessa hora",
                    if (unknown.isNotEmpty()) "Veja abaixo os lugares sem horário informado." else "Nenhum lugar com horário conhecido abre nessa hora.",
                    Modifier.padding(20.dp),
                ) { if (next != null) MainButton("Ver ${timeLabel(times, next).lowercase()}", { slot = next }) }
            } else item(key = "filtros") {
                Column(Modifier.padding(top = 24.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading(if (slot == 0) "Aberto agora" else "Aberto às ${clockLabel(times[slot])}", Modifier.padding(horizontal = 16.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
                        Chip("Todos, ${deck.size}", picked == null) { onFilter(null) }
                        kinds.forEach { (kind, count) -> Chip("${kind.label}, $count", picked == kind) { onFilter(kind) } }
                    }
                }
            }
            items(listed.take(shown), key = { it.place.id }) { item ->
                PlaceRow(
                    item.place, detail(item.place), { onPlace(item.place.id) }, Modifier.animateItem(),
                    status = { Text(item.label, style = MaterialTheme.typography.labelMedium, color = OpenGreen) },
                ) { save(item.place) }
            }
            if (listed.size > shown) item(key = "mais") { MoreButton(shown, listed.size, PAGE) { shown += PAGE } }
            if (unlisted.isNotEmpty()) {
                item(key = "sem-horario") {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 8.dp)) {
                        Heading("Sem horário informado")
                        Text("Confirme se está aberto antes de sair.", style = MaterialTheme.typography.bodyMedium, color = Mist)
                    }
                }
                items(unlisted.take(shownUnlisted), key = { "s" + it.id }) { place ->
                    PlaceRow(place, detail(place), { onPlace(place.id) }, Modifier.animateItem()) { save(place) }
                }
                if (unlisted.size > shownUnlisted) item(key = "mais-sem-horario") {
                    MoreButton(shownUnlisted, unlisted.size, PAGE) { shownUnlisted += PAGE }
                }
            }
        }
    }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) = FilterChip(
    selected, onClick, { Text(text, style = MaterialTheme.typography.labelLarge) }, Modifier.heightIn(min = 40.dp), shape = Square,
    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Snow, selectedLabelColor = Ground, labelColor = Snow),
)

