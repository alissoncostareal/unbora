package com.unbora.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.unbora.app.AppState
import com.unbora.app.Load
import com.unbora.app.data.Kept
import com.unbora.core.Audience
import com.unbora.core.City
import com.unbora.core.CityPhoto
import com.unbora.core.Deck
import com.unbora.core.Feed
import com.unbora.core.FeedItem
import com.unbora.core.Kind
import com.unbora.core.Option
import com.unbora.core.Sight
import com.unbora.core.clockLabel
import com.unbora.core.distanceLabel

private val DAY_NAMES = listOf("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")
private const val VISIBLE_IN_AREA = 8

/** Início: um feed com o que está aberto. A ordem muda todo dia, e quando a pessoa puxa a tela. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    state: AppState,
    city: City,
    list: LazyListState,
    onCity: () -> Unit,
    onPlace: (String) -> Unit,
    onMood: (String) -> Unit,
    onKind: (Kind) -> Unit,
    onArea: (String) -> Unit,
    onVisiting: (Boolean) -> Unit,
    onSave: (Kept, Boolean) -> Unit,
    onKnown: (Kept) -> Unit,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val places = state.catalog.places
    val now = rememberNow(city)
    val today = daySeed(city)
    var shuffle by rememberSaveable(city.key, today) { mutableIntStateOf(0) }
    val visiting = city.key in state.choices.visiting
    val known = remember(state.choices.known, city.key) { state.choices.known.filter { it.city.key == city.key }.map { it.place } }
    // a cada meia hora muda o que está aberto; a cada minuto, a tela ficaria pulando
    val at = remember(now.day, now.minute / 30) { now }
    val feed = remember(places, state.catalog.sights, known, at, today, shuffle, visiting) {
        Feed.build(if (visiting) Audience.VISITOR else Audience.LOCAL, places, state.catalog.sights, known, at, today + shuffle * 1_000L)
    }
    val open = remember(places, state.known, at) { Deck.at(places, state.known, at, 0) }
    val kinds = remember(open) { open.groupingBy { it.place.kind }.eachCount().toList().sortedWith(compareByDescending<Pair<Kind, Int>> { Feed.suits(it.first, at) }.thenByDescending { it.second }) }
    var shownShuffle by rememberSaveable(city.key) { mutableIntStateOf(shuffle) }
    var shownMode by rememberSaveable(city.key) { mutableStateOf(visiting) }
    LaunchedEffect(visiting, shuffle) {
        if (shownMode != visiting || shuffle != shownShuffle) list.scrollToItem(0)
        shownMode = visiting
        shownShuffle = shuffle
    }
    LaunchedEffect(feed) { findPhotos(context, feed.filterIsInstance<FeedItem.Spot>().map { it.place }) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = "Trocar cidade", role = Role.Button, onClick = onCity)
                .heightIn(min = 52.dp).padding(horizontal = 16.dp),
            Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
        ) {
            Text(city.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Down, "Trocar cidade", Modifier.size(20.dp))
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            Half("Moro aqui", !visiting) { onVisiting(false) }
            Half("De passagem", visiting) { onVisiting(true) }
        }
        HorizontalDivider(color = Hairline)
        PullToRefreshBox(
            state.load == Load.LOADING && places.isNotEmpty(),
            {
                shuffle++
                if (state.load == Load.OFFLINE) onRetry()
            },
            Modifier.fillMaxSize(),
        ) {
            LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 24.dp)) {
                if (places.isEmpty()) {
                    item(key = "aviso") { CatalogNotice(state.load, city, onRetry, Modifier.padding(20.dp)) }
                } else {
                    item(key = "agora") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text("${DAY_NAMES[now.day]}, ${clockLabel(now.minute)}. ${countLabel(open.size).replaceFirstChar(Char::uppercase)}.", style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    state.load == Load.OFFLINE -> "Sem rede. Estes são os lugares guardados no aparelho."
                                    visiting -> "Pontos conhecidos e cozinha da região primeiro."
                                    known.isEmpty() -> "Marque onde você já foi: o feed passa a mostrar só novidade."
                                    else -> "Só lugares em que você ainda não foi."
                                },
                                style = MaterialTheme.typography.bodyMedium, color = Mist,
                            )
                        }
                    }
                    if (kinds.isNotEmpty()) item(key = "tipos") { Kinds(kinds, onKind) }
                }
                val photo = state.catalog.photo
                if (photo != null && state.catalog.sights.isEmpty()) item(key = "cidade") { CityPost(city, photo) }
                items(feed, key = { it.key }, contentType = { it::class }) { item ->
                    when (item) {
                        is FeedItem.Spot -> {
                            val place = item.place
                            val saved = state.isSaved(place.id)
                            PlacePost(
                                place, item.label, state.near?.let { distanceLabel(place.point.kmTo(it)) }, item.note, saved,
                                { onPlace(place.id) }, { onSave(Kept(place, city), !saved) }, { onKnown(Kept(place, city)) },
                                Modifier.animateItem(),
                            )
                        }
                        is FeedItem.View -> SightPost(item.sight, city)
                        is FeedItem.Area -> AreaPost(item, onPlace, onArea)
                        FeedItem.Moods -> MoodPost(state.guide.moods, onMood)
                    }
                }
                if (feed.isNotEmpty()) item(key = "fim") {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Você viu tudo por agora.", style = MaterialTheme.typography.titleMedium)
                        Text("A ordem muda amanhã. Puxe a tela para embaralhar já.", style = MaterialTheme.typography.bodyMedium, color = Mist)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Half(text: String, selected: Boolean, onClick: () -> Unit) = Column(
    Modifier.weight(1f).selectable(selected, role = Role.Tab, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.heightIn(min = 46.dp), Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = if (selected) Snow else Mist)
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(if (selected) Snow else Color.Transparent))
}

/** Atalhos do que está aberto agora: um toque leva para Explorar já filtrado. */
@Composable
private fun Kinds(kinds: List<Pair<Kind, Int>>, onKind: (Kind) -> Unit) = Column {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(kinds, key = { it.first }) { (kind, count) ->
            Column(
                Modifier.width(84.dp).clickable(role = Role.Button) { onKind(kind) }.padding(bottom = 14.dp),
                Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(64.dp).background(Raised), Alignment.Center) { Icon(Icons.of(kind), null, Modifier.size(26.dp)) }
                Text(kind.label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (count == 1) "1 aberto" else "$count abertos", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = Mist)
            }
        }
    }
    HorizontalDivider(color = Hairline)
}

/** Ponto conhecido: foto real, nome e autor. */
@Composable
private fun SightPost(sight: Sight, city: City) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clickable(enabled = sight.page.startsWith("https://"), onClickLabel = "Ler na Wikipedia", role = Role.Button) { context.open(sight.page) },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(sight.title, style = MaterialTheme.typography.titleMedium)
            Text("Para conhecer em ${city.name}", style = MaterialTheme.typography.bodyMedium, color = Mist)
        }
        AsyncImage(sight.phoneImage, "Foto de ${sight.title}", Modifier.fillMaxWidth().aspectRatio(1f).background(Raised), contentScale = ContentScale.Crop)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(sight.credit, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sight.page.startsWith("https://")) Text("Ler a história", style = MaterialTheme.typography.labelLarge)
        }
        HorizontalDivider(color = Hairline)
    }
}

/** Cidade sem pontos fotografados abre com a foto dela mesma. */
@Composable
private fun CityPost(city: City, photo: CityPhoto) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        AsyncImage(photo.phoneImage, "Foto de ${city.name}", Modifier.fillMaxWidth().aspectRatio(3f / 2f).background(Raised), contentScale = ContentScale.Crop)
        if (photo.credit.isNotBlank()) Text(
            "${city.name}. Foto: ${photo.credit}",
            Modifier.fillMaxWidth().clickable(enabled = photo.page.startsWith("https://"), onClickLabel = "Ver a página da foto") { context.open(photo.page) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        HorizontalDivider(color = Hairline)
    }
}

@Composable
private fun AreaPost(area: FeedItem.Area, onPlace: (String) -> Unit, onArea: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text("O bairro de hoje é ${area.name}", style = MaterialTheme.typography.titleLarge)
        Text(
            "${countLabel(area.places.size).replaceFirstChar(Char::uppercase)}, e você ainda não marcou nenhum.",
            style = MaterialTheme.typography.bodyMedium, color = Mist,
        )
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(area.places.take(VISIBLE_IN_AREA), key = { it.id }) { place ->
            Column(
                Modifier.width(148.dp).height(128.dp).border(1.dp, Hairline).clickable(role = Role.Button) { onPlace(place.id) }.padding(12.dp),
                Arrangement.SpaceBetween,
            ) {
                Icon(Icons.of(place.kind), null, Modifier.size(22.dp), tint = Mist)
                Column {
                    Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(place.kind.label, style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1)
                }
            }
        }
    }
    QuietButton("Ver todos em ${area.name}", Icons.Search, { onArea(area.name) }, Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
    HorizontalDivider(color = Hairline)
}

@Composable
private fun MoodPost(moods: List<Option>, onMood: (String) -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("Como você quer se sentir?", style = MaterialTheme.typography.titleLarge)
        Text("Responda e receba três lugares.", style = MaterialTheme.typography.bodyMedium, color = Mist)
    }
    LazyRow(Modifier.padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(moods, key = { it.key }) { mood ->
            Box(
                Modifier.background(Raised).clickable(role = Role.Button) { onMood(mood.key) }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                Alignment.Center,
            ) { Text(mood.label, style = MaterialTheme.typography.titleSmall) }
        }
    }
}

/** O que dizer enquanto não há lugares: carregando, preparando a cidade, vazio ou sem rede. */
@Composable
fun CatalogNotice(load: Load, city: City, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val live = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (load) {
        Load.LOADING, Load.READY -> Notice("Buscando lugares", "Vendo o que existe em ${city.name}.", live) { Spinner() }
        Load.PREPARING -> Notice(
            "Preparando ${city.name}",
            "É a primeira vez desta cidade por aqui. Leva alguns minutos, e os lugares aparecem sozinhos.", live,
        ) { Spinner() }
        Load.EMPTY -> Notice("Ainda sem lugares", "Não chegou nenhum lugar de ${city.name}. Tente de novo mais tarde.", live) {
            MainButton("Tentar de novo", onRetry)
        }
        Load.OFFLINE -> Notice("Sem resposta da rede", "Confira a conexão e tente de novo.", live) { MainButton("Tentar de novo", onRetry) }
    }
}

@Composable
private fun Spinner() = CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
