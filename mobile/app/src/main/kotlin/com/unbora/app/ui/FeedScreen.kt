package com.unbora.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.app.AppState
import com.unbora.app.Load
import com.unbora.app.R
import com.unbora.app.data.Kept
import com.unbora.core.Ad
import com.unbora.core.Audience
import com.unbora.core.City
import com.unbora.core.CityPhoto
import com.unbora.core.Deck
import com.unbora.core.Feed
import com.unbora.core.FeedItem
import com.unbora.core.Kind
import com.unbora.core.Option
import com.unbora.core.Sight

private const val VISIBLE_IN_AREA = 8
private const val PAGE = 15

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
    onAd: (Ad) -> Unit,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val words = LocalWords.current
    val places = state.catalog.places
    val now = rememberNow(city)
    val today = daySeed(city)
    var shuffle by rememberSaveable(city.key, today) { mutableIntStateOf(0) }
    val visiting = city.key in state.choices.visiting
    val known = remember(state.choices.known, city.key) { state.choices.known.filter { it.city.key == city.key }.map { it.place } }
    // a cada meia hora muda o que está aberto; a cada minuto, a tela ficaria pulando
    val at = remember(now.day, now.minute / 30) { now }
    val feed = remember(places, state.catalog.sights, known, at, today, shuffle, visiting, state.ads) {
        // o gosto novo entra na próxima ordem, e não no meio da leitura: por isso não é chave do remember
        Feed.build(
            if (visiting) Audience.VISITOR else Audience.LOCAL, places, state.catalog.sights, known, at, today + shuffle * 1_000L, state.taste, state.ads,
        )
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
    var shown by rememberSaveable(city.key, today, shuffle, visiting) { mutableIntStateOf(PAGE) }
    LaunchedEffect(feed, shown) { findPhotos(context, feed.take(shown).takeLast(PAGE).filterIsInstance<FeedItem.Spot>().map { it.place }) }
    val heroSlack = with(LocalDensity.current) { 140.dp.toPx() }
    val underBar by remember(list, heroSlack) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > heroSlack } }
    val barShade by animateFloatAsState(if (underBar) 0.92f else 0f, tween(140), label = "barra")

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        PullToRefreshBox(
            state.load == Load.LOADING && places.isNotEmpty(),
            {
                shuffle++
                if (state.load == Load.OFFLINE) onRetry()
            },
            Modifier.fillMaxSize(),
        ) {
            LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 24.dp)) {
                item(key = "cidade") {
                    CityHero(city, state.catalog.photo, if (places.isEmpty()) null else words(R.string.hero_now, words.capital(words.day(now.day)), words.time(now.minute), words.capital(words.openCount(open.size))), onCity)
                }
                item(key = "modo") {
                    Row(Modifier.fillMaxWidth().selectableGroup()) {
                        Half(words(R.string.live_here), !visiting) { onVisiting(false) }
                        Half(words(R.string.passing), visiting) { onVisiting(true) }
                    }
                    HorizontalDivider(color = Hairline)
                }
                if (places.isEmpty()) {
                    item(key = "aviso") { CatalogNotice(state.load, city, onRetry, Modifier.padding(20.dp)) }
                } else {
                    item(key = "agora") {
                        Text(
                            words(when {
                                state.load == Load.OFFLINE -> R.string.hint_offline
                                visiting -> R.string.hint_visitor
                                known.isEmpty() -> R.string.hint_mark
                                else -> R.string.hint_new
                            }),
                            style = MaterialTheme.typography.bodyMedium, color = Mist,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                    if (kinds.isNotEmpty()) item(key = "tipos") { Kinds(kinds, onKind) }
                }
                items(feed.take(shown), key = { it.key }, contentType = { it::class }) { item ->
                    when (item) {
                        is FeedItem.Spot -> {
                            val place = item.place
                            val saved = state.isSaved(place.id)
                            PlacePost(
                                place, item.open, state.near?.let { place.point.kmTo(it) }, item.note, saved,
                                { onPlace(place.id) }, { onSave(Kept(place, city), !saved) }, { onKnown(Kept(place, city)) },
                                Modifier.animateItem(),
                            )
                        }
                        is FeedItem.Sponsored -> AdPost(item.ad, city, onAd)
                        is FeedItem.View -> SightPost(item.sight, city)
                        is FeedItem.Area -> AreaPost(item, onPlace, onArea)
                        FeedItem.Moods -> MoodPost(state.guide.moods.map(words::option), onMood)
                    }
                }
                if (feed.size > shown) item(key = "mais") { MoreButton(shown, feed.size, PAGE) { shown += PAGE } }
                else if (feed.isNotEmpty()) item(key = "fim") {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(words(R.string.feed_end_title), style = MaterialTheme.typography.titleMedium)
                        Text(words(R.string.feed_end_body), style = MaterialTheme.typography.bodyMedium, color = Mist)
                    }
                }
            }
        }
        // o conteúdo passa por baixo da hora e da bateria, que continuam legíveis
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).drawBehind { drawRect(Ground, alpha = barShade) })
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
    val words = LocalWords.current
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(kinds, key = { it.first }) { (kind, count) ->
            Column(
                Modifier.width(84.dp).clickable(role = Role.Button) { onKind(kind) }.padding(bottom = 14.dp),
                Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(72.dp).background(kind.tone), Alignment.Center) { Icon(Icons.of(kind), null, Modifier.size(30.dp)) }
                Text(words.kind(kind), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(words.plural(R.plurals.open_short, count), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = Mist)
            }
        }
    }
    HorizontalDivider(color = Hairline)
}

/** Ponto conhecido: foto real, nome e autor. */
@Composable
private fun SightPost(sight: Sight, city: City) {
    val words = LocalWords.current
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clickable(enabled = sight.page.startsWith("https://"), onClickLabel = words(R.string.read_wikipedia), role = Role.Button) { context.open(sight.page) },
    ) {
        Box(Modifier.fillMaxWidth().heightIn(max = 420.dp).aspectRatio(1f).background(Kind.SIGHT.tone).clipToBounds()) {
            Icon(Icons.of(Kind.SIGHT), null, Modifier.align(Alignment.Center).size(196.dp), tint = Snow.copy(alpha = 0.2f))
            SteadyImage(sight.phoneImage, words(R.string.photo_of, sight.title), Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Ground.copy(alpha = 0.88f))))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                FitTitle(sight.title, largest = 34, isHeading = false)
                Text(words(R.string.to_see_in, words.name(city)), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(sight.credit, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sight.page.startsWith("https://")) Text(words(R.string.read_story), style = MaterialTheme.typography.labelLarge)
        }
        HorizontalDivider(color = Hairline)
    }
}

/** Abre o app com a cidade: a foto que já vem no app, ou a da API, com o autor. */
@Composable
private fun CityHero(city: City, photo: CityPhoto?, now: String?, onCity: () -> Unit) {
    val words = LocalWords.current
    val bundled = remember(city.key) { bundledPhoto(city) }
    val credit = bundled?.second ?: photo?.credit.orEmpty()
    Box(
        Modifier.fillMaxWidth().heightIn(min = minOf(340, LocalConfiguration.current.screenHeightDp / 2).dp).background(Raised)
            .clickable(onClickLabel = words(R.string.change_city), role = Role.Button, onClick = onCity),
    ) {
        if (bundled != null) Image(painterResource(bundled.first), words(R.string.photo_of, words.name(city)), Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        else if (photo != null) SteadyImage(photo.phoneImage, words(R.string.photo_of, words.name(city)), Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Ground.copy(alpha = 0.6f), 0.28f to Color.Transparent)))
        // o escuro acompanha a altura do texto, então a leitura não depende da foto nem do tamanho da letra
        Column(
            Modifier.align(Alignment.BottomStart).padding(top = 40.dp).fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.4f to Ground.copy(alpha = 0.62f), 1f to Ground))
                .padding(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 12.dp),
            Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FitTitle(words.name(city), Modifier.weight(1f))
                Icon(Icons.Down, null, Modifier.size(28.dp))
            }
            if (now != null) Text(now, style = MaterialTheme.typography.titleMedium)
            if (credit.isNotBlank()) Text(words(R.string.photo_credit, credit), style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AreaPost(area: FeedItem.Area, onPlace: (String) -> Unit, onArea: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val words = LocalWords.current
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(words(R.string.area_today, area.name), style = MaterialTheme.typography.titleLarge)
        Text(
            words(R.string.area_none, words.capital(words.openCount(area.places.size))),
            style = MaterialTheme.typography.bodyMedium, color = Mist,
        )
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(area.places.take(VISIBLE_IN_AREA), key = { it.id }) { place ->
            Column(
                Modifier.width(148.dp).height(128.dp).background(place.kind.tone).clickable(role = Role.Button) { onPlace(place.id) }.padding(12.dp),
                Arrangement.SpaceBetween,
            ) {
                Icon(Icons.of(place.kind), null, Modifier.size(26.dp))
                Column {
                    Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(words.kind(place.kind), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
    QuietButton(words(R.string.see_all_in, area.name), Icons.Search, { onArea(area.name) }, Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
    HorizontalDivider(color = Hairline)
}

@Composable
private fun MoodPost(moods: List<Option>, onMood: (String) -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
    val words = LocalWords.current
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(words(R.string.q_mood), style = MaterialTheme.typography.titleLarge)
        Text(words(R.string.mood_hint), style = MaterialTheme.typography.bodyMedium, color = Mist)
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
    val words = LocalWords.current
    val name = words.name(city)
    val live = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (load) {
        Load.LOADING, Load.READY -> Notice(words(R.string.loading_title), words(R.string.loading_body, name), live) { Spinner() }
        Load.PREPARING -> Notice(
            words(R.string.preparing_title, name),
            words(R.string.preparing_body), live,
        ) { Spinner() }
        Load.EMPTY -> Notice(words(R.string.empty_title), words(R.string.empty_body, name), live) {
            MainButton(words(R.string.retry), onRetry)
        }
        Load.OFFLINE -> Notice(words(R.string.offline_title), words(R.string.offline_body), live) { MainButton(words(R.string.retry), onRetry) }
    }
}

@Composable
private fun Spinner() = CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
