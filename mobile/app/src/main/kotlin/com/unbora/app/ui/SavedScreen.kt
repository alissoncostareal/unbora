package com.unbora.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.unbora.app.data.Choices
import com.unbora.app.data.Kept

@Composable
fun SavedScreen(choices: Choices, onPlace: (String) -> Unit, onUnsave: (Kept) -> Unit, onUnknown: (Kept) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
        item { Title("Salvos") }
        if (choices.saved.isEmpty()) item { Hint("Toque em Salvar em um lugar para guardar aqui. Funciona sem rede.") }
        items(choices.saved, key = { "s" + it.place.id }) { Item(it, "Remover", onPlace, onUnsave) }
        item { Title("Já conheço") }
        if (choices.known.isEmpty()) item { Hint("Os lugares que você já conhece saem das indicações e ficam aqui.") }
        items(choices.known, key = { "k" + it.place.id }) { Item(it, "Voltar a indicar", onPlace, onUnknown) }
    }
}

@Composable
private fun Title(text: String) = Text(
    text, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineLarge,
)

@Composable
private fun Hint(text: String) = Text(text, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyLarge, color = Mist)

@Composable
private fun Item(item: Kept, action: String, onPlace: (String) -> Unit, onAction: (Kept) -> Unit) = PlaceRow(
    item.place, "${item.place.summary()}, ${item.city.name}", { onPlace(item.place.id) },
    status = { item.place.hours?.let { OpenLabel(it, rememberNow(item.city), style = MaterialTheme.typography.labelMedium) } },
) {
    IconButton({ onAction(item) }, Modifier.size(48.dp)) { Icon(Icons.Close, "$action: ${item.place.name}", Modifier.size(20.dp), tint = Mist) }
}
