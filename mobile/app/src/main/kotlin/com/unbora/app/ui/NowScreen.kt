package com.unbora.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.unbora.app.AppState
import com.unbora.app.Load
import com.unbora.app.data.Kept
import com.unbora.core.City
import com.unbora.core.CityPhoto
import com.unbora.core.Deck
import com.unbora.core.Kind
import com.unbora.core.OpenPlace
import com.unbora.core.Option
import com.unbora.core.Sight
import com.unbora.core.clockLabel
import com.unbora.core.distanceLabel

private const val PICKS = 10

/** Início: capa da cidade, hora da saída, sugestões, humor, pontos da cidade e a lista do que está aberto. */
@Composable
fun NowScreen(
    state: AppState,
    city: City,
    onCity: () -> Unit,
    onPlace: (String) -> Unit,
    onMood: (String) -> Unit,
    onSave: (Kept, Boolean) -> Unit,
    onKnown: (Kept) -> Unit,
    onRetry: () -> Unit,
) {
    val places = state.catalog.places
    val now = rememberNow(city)
    val seed = daySeed(city)
    var slot by rememberSaveable(city.key) { mutableIntStateOf(0) }
    var filter by rememberSaveable(city.key) { mutableStateOf<Kind?>(null) }
    val offsets = remember(now) { Deck.slots(now) }
    val times = remember(now) { offsets.map { (now + it).minute } }
    val counts = remember(places, state.known, now) { offsets.map { Deck.count(places, state.known, now + it) } }
    val deck = remember(places, state.known, now, slot, seed) { Deck.at(places, state.known, now + offsets[slot], seed) }
    val kinds = remember(deck) { deck.groupingBy { it.place.kind }.eachCount().toList().sortedByDescending { it.second } }
    val picked = filter?.takeIf { kind -> kinds.any { it.first == kind } }
    val listed = remember(deck, picked) { if (picked == null) deck else deck.filter { it.place.kind == picked } }
    val list = rememberLazyListState()
    val hero = (LocalConfiguration.current.screenHeightDp * 0.38f).dp.coerceIn(220.dp, 360.dp)
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

    fun distance(item: OpenPlace) = state.near?.let { distanceLabel(item.place.point.kmTo(it)) }
    fun save(item: OpenPlace) = onSave(Kept(item.place, city), !state.isSaved(item.place.id))

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 32.dp)) {
            item(key = "capa") {
                Hero(
                    city, state.catalog.photo, hero,
                    if (places.isEmpty()) null else "${countLabel(counts[0])} agora, às ${clockLabel(now.minute)}",
                    scrolled = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f },
                )
            }
            if (places.isEmpty()) {
                item(key = "aviso") { CatalogNotice(state.load, city, onRetry, Modifier.windowInsetsPadding(sides).padding(20.dp)) }
            } else {
                if (state.load == Load.OFFLINE) item(key = "rede") {
                    Text(
                        "Sem rede. Estes são os lugares guardados no aparelho.",
                        Modifier.windowInsetsPadding(sides).padding(start = 20.dp, end = 20.dp, top = 12.dp),
                        style = MaterialTheme.typography.bodyMedium, color = Coral,
                    )
                }
                item(key = "hora") {
                    Column(Modifier.windowInsetsPadding(sides).padding(horizontal = 20.dp).padding(top = 20.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Heading("Que horas você sai?", Modifier.weight(1f).alignByBaseline())
                            Text(
                                if (slot == 0) "Agora" else clockLabel(times[slot]),
                                Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineSmall, color = Coral,
                            )
                        }
                        Text("Arraste para ver o que abre mais tarde.", style = MaterialTheme.typography.bodyMedium, color = Sand)
                        NightRuler(times, counts, slot, { slot = it }, Modifier.padding(top = 6.dp))
                    }
                }
                if (deck.isEmpty()) {
                    item(key = "vazio") {
                        val next = counts.indices.firstOrNull { it > slot && counts[it] > 0 } ?: counts.indices.firstOrNull { counts[it] > 0 }
                        Notice(
                            "Nada aberto nessa hora",
                            if (next != null) "Só entram lugares com horário conhecido." else "Nenhum lugar com horário conhecido abre nas próximas 12 horas.",
                            Modifier.windowInsetsPadding(sides).padding(20.dp),
                        ) { if (next != null) MainButton("Ver ${timeLabel(times, next).lowercase()}", { slot = next }) }
                    }
                } else {
                    item(key = "sugestoes") {
                        Column(Modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Heading("Sugestões para hoje", Modifier.windowInsetsPadding(sides).padding(horizontal = 20.dp))
                            Picks(deck.take(PICKS), slot, ::distance, state, onPlace, ::save) { onKnown(Kept(it.place, city)) }
                        }
                    }
                }
                item(key = "humor") { Moods(state.guide.moods, onMood, Modifier.padding(top = 32.dp)) }
            }
            if (state.catalog.sights.isNotEmpty()) {
                item(key = "pontos") { Sights(city, state.catalog.sights, Modifier.padding(top = 32.dp)) }
            }
            if (deck.isNotEmpty()) {
                item(key = "filtros") {
                    Column(Modifier.padding(top = 32.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Heading(
                            if (slot == 0) "Tudo que está aberto" else "Aberto às ${clockLabel(times[slot])}",
                            Modifier.windowInsetsPadding(sides).padding(horizontal = 20.dp),
                        )
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).windowInsetsPadding(sides).padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Chip("Todos, ${deck.size}", picked == null) { filter = null }
                            kinds.forEach { (kind, count) -> Chip("${kind.label}, $count", picked == kind) { filter = kind } }
                        }
                    }
                }
                items(listed, key = { it.place.id }) { item ->
                    PlaceRow(
                        item.place,
                        listOfNotNull(item.place.summary(), distance(item)).joinToString(", "),
                        { onPlace(item.place.id) },
                        Modifier.animateItem().windowInsetsPadding(sides),
                        status = { Text(item.label, style = MaterialTheme.typography.labelMedium, color = OpenGreen) },
                    ) { SaveButton(state.isSaved(item.place.id), { save(item) }) }
                }
            }
        }
        TopBar(city, onCity) { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > hero.value }
    }
}

/** Transparente sobre a capa; ganha fundo quando a capa sai. */
@Composable
private fun TopBar(city: City, onCity: () -> Unit, covered: () -> Boolean) {
    val solid by remember { derivedStateOf(covered) }
    Row(
        Modifier.fillMaxWidth().background(if (solid) Ground else Color.Transparent)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 20.dp, end = 8.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Text(
            if (solid) city.name else "unbora.", Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        QuietButton("Trocar cidade", Icons.Pin, onCity)
    }
}

/** Capa: rola junto com a tela, mais devagar que o resto. */
@Composable
private fun Hero(city: City, photo: CityPhoto?, height: Dp, status: String?, scrolled: () -> Float) {
    val context = LocalContext.current
    Box(Modifier.fillMaxWidth().heightIn(min = height).clipToBounds().background(DeepTerracotta)) {
        if (photo != null) {
            AsyncImage(
                photo.phoneImage, "Foto de ${city.name}",
                Modifier.matchParentSize().graphicsLayer { translationY = scrolled() * 0.45f }, contentScale = ContentScale.Crop,
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Ground.copy(alpha = 0.78f), 0.38f to Color.Transparent, 0.5f to Ground.copy(alpha = 0.15f), 1f to Ground),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(start = 20.dp, end = 20.dp, top = 120.dp),
        ) {
            FitTitle(city.name)
            if (status != null) Text(status, style = MaterialTheme.typography.titleMedium)
            if (photo != null && photo.credit.isNotBlank()) {
                Text(
                    "Foto: ${photo.credit}",
                    Modifier.clickable(enabled = photo.page.startsWith("https://"), onClickLabel = "Ver a página da foto") { context.open(photo.page) }
                        .padding(vertical = 8.dp),
                    style = MaterialTheme.typography.labelSmall, color = Sand, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Picks(
    picks: List<OpenPlace>,
    slot: Int,
    distance: (OpenPlace) -> String?,
    state: AppState,
    onPlace: (String) -> Unit,
    onSave: (OpenPlace) -> Unit,
    onKnown: (OpenPlace) -> Unit,
) {
    val pager = rememberPagerState { picks.size }
    LaunchedEffect(slot) { pager.scrollToPage(0) }
    HorizontalPager(
        pager, contentPadding = PaddingValues(horizontal = 20.dp), pageSpacing = 10.dp, verticalAlignment = Alignment.Top,
        // o próximo cartão aparece na borda: dá para ver que a lista corre para o lado
        pageSize = object : PageSize {
            override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int) =
                (availableSpace * 0.9f).toInt().coerceAtMost(360.dp.roundToPx())
        },
        key = { picks[it].place.id },
    ) { page ->
        val item = picks[page]
        PlaceCard(item, distance(item), state.isSaved(item.place.id), { onPlace(item.place.id) }, { onSave(item) }, onKnown = { onKnown(item) })
    }
}

@Composable
private fun Moods(moods: List<Option>, onMood: (String) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().background(DeepTerracotta).padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Heading("Não sabe o que quer?")
            Text("Diga como quer se sentir e receba três lugares.", style = MaterialTheme.typography.bodyLarge)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(moods, key = { it.key }) { mood ->
                Box(
                    Modifier.background(Linen).clickable(role = Role.Button) { onMood(mood.key) }
                        .heightIn(min = 56.dp).widthIn(min = 96.dp).padding(horizontal = 18.dp),
                    Alignment.Center,
                ) { Text(mood.label, style = MaterialTheme.typography.titleLarge, color = Ground) }
            }
        }
    }
}

/** Pontos conhecidos, sempre com o nome de verdade e o autor da foto. */
@Composable
private fun Sights(city: City, sights: List<Sight>, modifier: Modifier) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Para conhecer em ${city.name}", Modifier.padding(horizontal = 20.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(sights) { sight ->
                Box(
                    Modifier.width(232.dp).height(290.dp).background(Raised)
                        .clickable(enabled = sight.page.startsWith("https://"), onClickLabel = "Ler na Wikipedia", role = Role.Button) { context.open(sight.page) },
                ) {
                    AsyncImage(sight.phoneImage, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Ground.copy(alpha = 0.92f))))
                    Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                        Text(sight.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(sight.credit, style = MaterialTheme.typography.labelSmall, color = Sand, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) = FilterChip(
    selected, onClick, { Text(text, style = MaterialTheme.typography.labelLarge) }, Modifier.heightIn(min = 40.dp), shape = Square,
    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Linen, selectedLabelColor = Ground, labelColor = Linen),
)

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
