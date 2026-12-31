package com.unbora.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color.Companion.Transparent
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
import com.unbora.app.ui.Coral
import com.unbora.app.ui.Icons
import com.unbora.app.ui.Linen
import com.unbora.app.ui.NowScreen
import com.unbora.app.ui.PlaceScreen
import com.unbora.app.ui.Sand
import com.unbora.app.ui.SavedScreen
import com.unbora.app.ui.UnboraTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object NowRoute
@Serializable object AskRoute
@Serializable object SavedRoute
@Serializable object CityRoute
@Serializable data class PlaceRoute(val id: String)

private class Tab(val route: Any, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab(NowRoute, "Início", Icons.Clock), Tab(AskRoute, "Pedir", Icons.Compass), Tab(SavedRoute, "Salvos", Icons.Bookmark),
)

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !model.state.value.started }
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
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
        CityScreen(
            search, null, model::locationAllowed, model::type, { model.chooseHere(model::clearSearch) },
            model::locationDenied, { model.choose(it, model::clearSearch) }, {},
        )
        return
    }

    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val onTab = destination == null || TABS.any { destination.hasRoute(it.route::class) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var mood by rememberSaveable { mutableStateOf("") }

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
            val answer = snackbar.showSnackbar("${item.place.name} saiu das indicações.", "Desfazer", duration = SnackbarDuration.Short)
            if (answer == SnackbarResult.ActionPerformed) model.setKnown(item, false)
        }
    }

    val barColors = NavigationBarItemDefaults.colors(
        selectedIconColor = Coral, selectedTextColor = Linen, indicatorColor = Transparent, unselectedIconColor = Sand, unselectedTextColor = Sand,
    )
    val railColors = NavigationRailItemDefaults.colors(
        selectedIconColor = Coral, selectedTextColor = Linen, indicatorColor = Transparent, unselectedIconColor = Sand, unselectedTextColor = Sand,
    )
    val itemColors = NavigationSuiteDefaults.itemColors(navigationBarItemColors = barColors, navigationRailItemColors = railColors)
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TABS.forEach { tab ->
                item(
                    selected = destination?.hasRoute(tab.route::class) == true,
                    onClick = {
                        openTab(tab.route)
                    },
                    icon = { Icon(tab.icon, null, Modifier.size(24.dp)) },
                    label = { Text(tab.label) },
                    colors = itemColors,
                )
            }
        },
        layoutType = if (onTab) NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfoV2()) else NavigationSuiteType.None,
    ) {
        Box(Modifier.fillMaxSize()) {
            NavHost(nav, NowRoute) {
                composable<NowRoute> {
                    NowScreen(
                        state, city, { nav.navigate(CityRoute) { launchSingleTop = true } }, ::openPlace,
                        {
                            mood = it
                            openTab(AskRoute)
                        },
                        model::setSaved, ::markKnown, model::retry,
                    )
                }
                composable<AskRoute> { AskScreen(state, city, mood, { mood = it }, ::openPlace, model::setSaved, model::retry) }
                composable<SavedRoute> {
                    SavedScreen(state.choices, ::openPlace, { model.setSaved(it, false) }, { model.setKnown(it, false) })
                }
                composable<CityRoute> {
                    val done = {
                        model.clearSearch()
                        nav.popBackStack(NowRoute, inclusive = false)
                        Unit
                    }
                    CityScreen(
                        search, city, model::locationAllowed, model::type, { model.chooseHere(done) },
                        model::locationDenied, { model.choose(it, done) }, done,
                    )
                }
                composable<PlaceRoute> { stack ->
                    PlaceScreen(
                        state, stack.toRoute<PlaceRoute>().id, model::locationAllowed, model::locate, model::setSaved, model::setKnown,
                    ) { nav.popBackStack() }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
        }
    }
}
