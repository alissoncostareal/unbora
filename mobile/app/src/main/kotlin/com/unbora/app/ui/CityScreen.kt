package com.unbora.app.ui

import android.Manifest
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.unbora.app.CitySearch
import com.unbora.core.City

@Composable
fun CityScreen(
    search: CitySearch,
    current: City?,
    locationAllowed: () -> Boolean,
    onType: (String) -> Unit,
    onHere: () -> Unit,
    onDenied: () -> Unit,
    onChoose: (City) -> Unit,
    onBack: () -> Unit,
) {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) onHere() else onDenied() }
    val locate = { if (locationAllowed()) onHere() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
    // o texto mora na tela: esperar a volta do ViewModel perde letras de quem digita rápido
    var text by rememberSaveable { mutableStateOf(search.query) }
    val type = { value: String ->
        text = value
        onType(value)
    }
    val typing = text.isNotEmpty()
    val screen = LocalConfiguration.current
    BackHandler(typing) { type("") }

    if (screen.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.42f).fillMaxHeight()) { WorldWall(onChoose, Modifier.fillMaxSize()) }
            LazyColumn(Modifier.weight(0.58f).safeDrawingPadding().imePadding().padding(horizontal = 24.dp)) {
                item { Brand(current, onBack) }
                item { Question(search, text, type, onChoose, locate) }
                if (typing) results(search, onChoose)
            }
        }
        return
    }

    // o campo fica sempre no mesmo ponto da árvore: se fosse recriado ao digitar, perderia o foco
    Column(Modifier.fillMaxSize().imePadding()) {
        if (typing) {
            Brand(current, onBack, Modifier.statusBarsPadding().padding(horizontal = 20.dp))
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                WorldWall(onChoose, Modifier.fillMaxSize())
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0f to Ground.copy(alpha = 0.8f), 0.22f to Color.Transparent, 0.7f to Color.Transparent, 1f to Ground),
                    ),
                )
                Brand(current, onBack, Modifier.statusBarsPadding().padding(horizontal = 20.dp))
            }
        }
        Column(
            Modifier.heightIn(max = (screen.screenHeightDp * 0.7f).dp).verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp),
        ) { Question(search, text, type, onChoose, locate) }
        if (typing) {
            LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp)) { results(search, onChoose) }
        }
    }
}

private fun LazyListScope.results(search: CitySearch, onChoose: (City) -> Unit) {
    items(search.results) { city ->
        Line(city.name, city.detail, { onChoose(city) }) { Icon(Icons.Right, null, Modifier.size(20.dp), tint = Sand) }
    }
}

@Composable
private fun Brand(current: City?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (current != null) BackButton(onBack)
        Text("unbora.", style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun Question(search: CitySearch, text: String, onType: (String) -> Unit, onChoose: (City) -> Unit, onLocate: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Em que cidade você vai sair hoje?", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        TextField(
            text, onType, Modifier.fillMaxWidth().heightIn(min = 60.dp),
            placeholder = { Text("Nome da cidade") }, singleLine = true, shape = Square,
            textStyle = MaterialTheme.typography.titleMedium,
            leadingIcon = { Icon(Icons.Search, null, Modifier.size(22.dp)) },
            trailingIcon = if (text.isEmpty()) null else ({
                IconButton({ onType("") }) { Icon(Icons.Close, "Limpar", Modifier.size(22.dp)) }
            }),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { search.results.firstOrNull()?.let(onChoose) }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Linen, unfocusedContainerColor = Linen,
                focusedTextColor = Ground, unfocusedTextColor = Ground, cursorColor = Terracotta,
                focusedPlaceholderColor = PaperMuted, unfocusedPlaceholderColor = PaperMuted,
                focusedLeadingIconColor = DeepTerracotta, unfocusedLeadingIconColor = DeepTerracotta,
                focusedTrailingIconColor = Ground, unfocusedTrailingIconColor = Ground,
                focusedIndicatorColor = Terracotta, unfocusedIndicatorColor = Color.Transparent,
            ),
        )
        if (search.busy) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Coral, trackColor = Hairline)
                Text(
                    if (text.isEmpty()) "Lendo sua posição" else if (search.results.isEmpty()) "Procurando" else "Procurando mais cidades",
                    style = MaterialTheme.typography.bodyMedium, color = Sand,
                )
            }
        }
        search.message?.let {
            Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Coral, style = MaterialTheme.typography.bodyMedium)
        }
        if (text.isEmpty()) {
            TextButton(onLocate, Modifier.heightIn(min = 48.dp), shape = Square, enabled = !search.busy) {
                Icon(Icons.Locate, null, Modifier.size(20.dp), tint = Linen)
                Spacer(Modifier.width(10.dp))
                Text("Usar minha localização aproximada", style = MaterialTheme.typography.labelLarge, color = Linen)
            }
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onBack, modifier) { Icon(Icons.Back, "Voltar") }
}
