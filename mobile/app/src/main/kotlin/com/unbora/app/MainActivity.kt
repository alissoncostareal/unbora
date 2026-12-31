package com.unbora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.EaseOutQuint
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.unbora.app.data.Kept
import com.unbora.app.ui.AskScreen
import com.unbora.app.ui.CityScreen
import com.unbora.app.ui.Icons
import com.unbora.app.ui.Snow
import com.unbora.app.ui.FeedScreen
import com.unbora.app.ui.ExploreScreen
import com.unbora.core.Kind
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import com.unbora.app.ui.PlaceScreen
import com.unbora.app.ui.Raised
import com.unbora.app.ui.Mist
import com.unbora.app.ui.YouScreen
import com.unbora.app.ui.UnboraTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object NowRoute
@Serializable object ExploreRoute
@Serializable object AskRoute
@Serializable object SavedRoute
@Serializable object CityRoute
@Serializable data class PlaceRoute(val id: String)

private class Tab(val route: Any, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab(NowRoute, "Início", Icons.Home), Tab(ExploreRoute, "Explorar", Icons.Search),
    Tab(AskRoute, "Pedir", Icons.Compass), Tab(SavedRoute, "Você", Icons.User),
)

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !model.state.value.started }
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { UnboraTheme { Surface(Modifier.fillMaxSize()) { Unbora(model) } } }
    }
}

@Composable
private fun Unbora(model: MainViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val search by model.search.collectAsStateWithLifecycle()
    if (!state.started) return
    LifecycleStartEffect(model) {
        model.refreshIfOld()
        onStopOrDispose {}
    }

    val city = state.city
    if (city == null) {
        BarIcons(light = true)
        UnboraTheme(dark = true) { Surface(Modifier.fillMaxSize()) { CityScreen(
            search, null, model::locationAllowed, model::type, { model.chooseHere(model::clearSearch) },
            model::locationDenied, { model.choose(it, model::clearSearch) }, {},
        ) } }
        return
    }

    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val onTab = destination == null || TABS.any { destination.hasRoute(it.route::class) }
    BarIcons(light = destination?.hasRoute(CityRoute::class) == true)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var mood by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable(city.key) { mutableStateOf("") }
    var kind by rememberSaveable(city.key) { mutableStateOf<Kind?>(null) }
    val feed = rememberSaveable(city.key, saver = LazyListState.Saver) { LazyListState() }

    fun openTab(route: Any) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    fun openPlace(id: String) = nav.navigate(PlaceRoute(id)) { launchSingleTop = true }
    fun markKnown(item: Kept) {
        model.setKnown(item, true)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val answer = snackbar.showSnackbar("${item.place.name} entrou em Já fui.", "Desfazer", duration = SnackbarDuration.Short)
            if (answer == SnackbarResult.ActionPerformed) model.setKnown(item, false)
        }
    }

    val barColors = NavigationBarItemDefaults.colors(
        selectedIconColor = Snow, selectedTextColor = Snow, indicatorColor = Color.Transparent, unselectedIconColor = Mist, unselectedTextColor = Mist,
    )
    val railColors = NavigationRailItemDefaults.colors(
        selectedIconColor = Snow, selectedTextColor = Snow, indicatorColor = Color.Transparent, unselectedIconColor = Mist, unselectedTextColor = Mist,
    )
    val itemColors = NavigationSuiteDefaults.itemColors(navigationBarItemColors = barColors, navigationRailItemColors = railColors)
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TABS.forEach { tab ->
                val selected = destination?.hasRoute(tab.route::class) == true
                item(
                    selected = selected,
                    onClick = {
                        // tocar de novo na aba aberta volta ao começo do feed
                        if (selected && tab.route == NowRoute) scope.launch { feed.animateScrollToItem(0) } else openTab(tab.route)
                    },
                    icon = {
                        // o marcador do Material é uma pílula; aqui os cantos são retos
                        Box(Modifier.size(56.dp, 32.dp).background(if (selected) Raised else Color.Transparent), Alignment.Center) {
                            Icon(tab.icon, null, Modifier.size(24.dp))
                        }
                    },
                    label = { Text(tab.label) },
                    colors = itemColors,
                )
            }
        },
        layoutType = if (onTab) NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfoV2()) else NavigationSuiteType.None,
    ) {
        Box(Modifier.fillMaxSize()) {
            // curto e só no que muda de nível: trocar de aba acontece o tempo todo
            NavHost(nav, NowRoute, enterTransition = { fadeIn(tween(160)) }, exitTransition = { fadeOut(tween(110)) }) {
                composable<NowRoute> {
                    FeedScreen(
                        state, city, feed, { nav.navigate(CityRoute) { launchSingleTop = true } }, ::openPlace,
                        onMood = {
                            mood = it
                            openTab(AskRoute)
                        },
                        onKind = {
                            query = ""
                            kind = it
                            openTab(ExploreRoute)
                        },
                        onArea = {
                            query = it
                            openTab(ExploreRoute)
                        },
                        onVisiting = { model.setVisiting(city, it) }, onSave = model::setSaved, onKnown = ::markKnown, onRetry = model::retry,
                    )
                }
                composable<ExploreRoute> {
                    ExploreScreen(state, city, query, { query = it }, kind, { kind = it }, ::openPlace, model::setSaved, model::retry)
                }
                composable<AskRoute> { AskScreen(state, city, mood, { mood = it }, ::openPlace, model::setSaved, ::markKnown, model::retry) }
                composable<SavedRoute> {
                    YouScreen(state, city, ::openPlace, { model.setSaved(it, false) }, { model.setKnown(it, false) })
                }
                composable<CityRoute> {
                    val done = {
                        model.clearSearch()
                        nav.popBackStack(NowRoute, inclusive = false)
                        Unit
                    }
                    UnboraTheme(dark = true) { Surface(Modifier.fillMaxSize()) { CityScreen(
                        search, city, model::locationAllowed, model::type, { model.chooseHere(done) },
                        model::locationDenied, { model.choose(it, done) }, done,
                    ) } }
                }
                composable<PlaceRoute>(
                    enterTransition = { fadeIn(tween(200)) + slideInVertically(tween(260, easing = EaseOutQuint)) { it / 14 } },
                    popExitTransition = { fadeOut(tween(140)) + slideOutVertically(tween(180, easing = EaseOutQuint)) { it / 14 } },
                ) { stack ->
                    PlaceScreen(
                        state, stack.toRoute<PlaceRoute>().id, model::locationAllowed, model::locate, model::setSaved, model::setKnown,
                    ) { nav.popBackStack() }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
        }
    }
}

/** A hora e a bateria: claras sobre a tela escura da cidade, escuras no resto. */
@Composable
private fun BarIcons(light: Boolean) {
    val activity = LocalActivity.current ?: return
    LaunchedEffect(light) {
        val bars = if (light) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        (activity as ComponentActivity).enableEdgeToEdge(bars, bars)
    }
}
