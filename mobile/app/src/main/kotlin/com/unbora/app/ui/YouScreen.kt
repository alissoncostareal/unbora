package com.unbora.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.unbora.app.AppState
import com.unbora.app.R
import com.unbora.app.data.Kept
import com.unbora.core.City

/** Você: quanto da cidade já conhece, o que guardou e onde já foi. */
@Composable
fun YouScreen(state: AppState, city: City, onSettings: () -> Unit, onPlace: (String) -> Unit, onUnsave: (Kept) -> Unit, onUnknown: (Kept) -> Unit) {
    val words = LocalWords.current
    val choices = state.choices
    val here = choices.known.filter { it.city.key == city.key }
    val areas = here.mapNotNull { it.place.neighborhood }.distinct().size
    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.Bottom) {
                Title(words(R.string.you_in, words.name(city)), Modifier.weight(1f))
                IconButton(onSettings, Modifier.size(48.dp)) { Icon(Icons.Settings, words(R.string.settings), Modifier.size(24.dp)) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Number(here.size, words.plural(R.plurals.known_places, here.size))
                Number(areas, words.plural(R.plurals.areas, areas))
                Number(choices.saved.count { it.city.key == city.key }, words(R.string.to_go))
            }
        }
        val total = state.catalog.places.size
        if (total > 0) item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val ink = Snow
                val empty = Raised
                Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    drawRect(empty)
                    drawRect(ink, size = Size(size.width * here.size / total.coerceAtLeast(here.size), size.height))
                }
                Text(words(R.string.known_of_total, here.size, total), style = MaterialTheme.typography.bodyMedium, color = Mist)
            }
        }
        item { Title(words(R.string.to_go_title)) }
        if (choices.saved.isEmpty()) item { Hint(words(R.string.hint_save)) }
        items(choices.saved, key = { "s" + it.place.id }) { Item(it, words(R.string.remove), onPlace, onUnsave) }
        item { Title(words(R.string.been_title)) }
        if (choices.known.isEmpty()) item { Hint(words(R.string.hint_been)) }
        items(choices.known, key = { "k" + it.place.id }) { Item(it, words(R.string.suggest_again), onPlace, onUnknown) }
    }
}

@Composable
private fun RowScope.Number(value: Int, label: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
    Text("$value", style = MaterialTheme.typography.headlineMedium)
    Text(label, style = MaterialTheme.typography.bodySmall, color = Mist)
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
)

@Composable
private fun Hint(text: String) = Text(text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyLarge, color = Mist)

@Composable
private fun Item(item: Kept, action: String, onPlace: (String) -> Unit, onAction: (Kept) -> Unit) = PlaceRow(
    item.place, LocalWords.current.detail(item), { onPlace(item.place.id) },
    status = { item.place.hours?.let { OpenLabel(it, rememberNow(item.city), style = MaterialTheme.typography.labelMedium) } },
) {
    IconButton({ onAction(item) }, Modifier.size(48.dp)) { Icon(Icons.Close, "$action: ${item.place.name}", Modifier.size(20.dp), tint = Mist) }
}
