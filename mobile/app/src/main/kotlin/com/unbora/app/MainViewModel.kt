package com.unbora.app

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unbora.app.data.Catalog
import com.unbora.app.data.Choices
import com.unbora.app.data.Kept
import com.unbora.app.data.Languages
import com.unbora.app.data.Locator
import com.unbora.app.ui.Words
import com.unbora.core.Ad
import com.unbora.core.CatalogLoader
import com.unbora.core.City
import com.unbora.core.CityClock
import com.unbora.core.Guide
import com.unbora.core.Kind
import com.unbora.core.KnownCities
import com.unbora.core.Point
import com.unbora.core.Step
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException

enum class Load { LOADING, PREPARING, READY, EMPTY, OFFLINE }

data class AppState(
    /** false até ler do disco a cidade escolhida. */
    val started: Boolean = false,
    val choices: Choices = Choices(),
    val catalog: Catalog = Catalog(),
    val load: Load = Load.LOADING,
    val guide: Guide = Guide.Default,
    val here: Point? = null,
    val taste: Map<Kind, Double> = emptyMap(),
    val ads: List<Ad> = emptyList(),
) {
    val city: City? get() = choices.city
    val known: Set<String> = choices.known.mapTo(HashSet()) { it.place.id }

    /** Longe da cidade escolhida, a distância não ajuda a decidir. */
    val near: Point? get() = here?.takeIf { point -> city?.let { it.point.kmTo(point) < 80 } == true }

    fun isSaved(id: String) = choices.saved.any { it.place.id == id }

    fun find(id: String): Kept? =
        catalog.places.firstOrNull { it.id == id }?.let { place -> city?.let { Kept(place, it) } }
            ?: (choices.saved + choices.known).firstOrNull { it.place.id == id }
}

data class CitySearch(
    val query: String = "",
    val results: List<City> = emptyList(),
    val busy: Boolean = false,
    @StringRes val message: Int? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val unbora = app as UnboraApp
    private val locator = Locator(app)

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()
    private val _search = MutableStateFlow(CitySearch())
    val search: StateFlow<CitySearch> = _search.asStateFlow()

    private var loading: Job? = null
    private var searching: Job? = null

    init {
        viewModelScope.launch {
            unbora.store.choices.collect { choices -> _state.update { it.copy(started = true, choices = choices) } }
        }
        viewModelScope.launch {
            unbora.store.choices.distinctUntilChangedBy { it.city }.collect { it.city?.let(::load) }
        }
        viewModelScope.launch {
            unbora.sessions.member.collect { member -> _state.update { it.copy(taste = member.taste) } }
        }
        viewModelScope.launch {
            quietly { unbora.api.guide() }?.let { guide -> _state.update { it.copy(guide = guide) } }
        }
    }

    fun retry() {
        state.value.city?.let(::load)
    }

    /** Ao voltar para o app: tenta de novo se faltou rede, ou se o catálogo envelheceu. */
    fun refreshIfOld() {
        if (loading?.isActive == true) return
        val now = state.value
        if (now.city != null && (now.load == Load.OFFLINE || isOld(now.catalog))) retry()
    }

    private fun isOld(catalog: Catalog) = System.currentTimeMillis() - catalog.updatedAt > MAX_AGE_MS

    private fun load(city: City) {
        loading?.cancel()
        _state.update { if (it.city?.key == city.key && it.catalog.places.isNotEmpty()) it.copy(load = Load.LOADING) else it.copy(load = Load.LOADING, catalog = Catalog(), ads = emptyList()) }
        loading = viewModelScope.launch {
            launch { quietly { unbora.api.ads(city) }?.let { found -> _state.update { it.copy(ads = found) } } }
            val cached = unbora.catalogs.read(city)?.takeIf { it.places.isNotEmpty() }
            if (cached != null) show(cached, Load.READY)
            if (cached != null && !isOld(cached) && cached.photo != null) return@launch

            val photo = async { quietly { unbora.api.photo(city) } ?: cached?.photo }
            val sights = async { quietly { unbora.api.sights(city) } ?: cached?.sights.orEmpty() }
            if (cached == null) {
                launch { sights.await().let { found -> _state.update { it.copy(catalog = it.catalog.copy(sights = found)) } } }
                launch { photo.await()?.let { found -> _state.update { it.copy(catalog = it.catalog.copy(photo = found)) } } }
            }
            try {
                val result = CatalogLoader(unbora.api::places).load(
                    city,
                    // com lista guardada, vazio é falha da API, não cidade nova
                    attempts = if (cached == null) 20 else 1,
                    onPreparing = { _state.update { it.copy(load = Load.PREPARING) } },
                )
                when {
                    result.places.isEmpty() -> if (cached == null) _state.update { it.copy(load = Load.EMPTY) }
                    cached != null && !result.complete -> Unit
                    else -> {
                        // lista incompleta serve agora, mas é buscada de novo na próxima abertura
                        val fresh = Catalog(result.places, photo.await(), sights.await(), if (result.complete) System.currentTimeMillis() else 0)
                        show(fresh, Load.READY)
                        unbora.catalogs.write(city, fresh)
                    }
                }
            } catch (_: IOException) {
                _state.update { it.copy(load = Load.OFFLINE) }
            } catch (_: SerializationException) {
                _state.update { it.copy(load = Load.OFFLINE) }
            }
        }
    }

    private suspend fun show(catalog: Catalog, load: Load) {
        // lê os horários fora da thread da tela; o resultado fica guardado em cada lugar
        withContext(Dispatchers.Default) { catalog.places.forEach { it.hours } }
        _state.update { it.copy(catalog = catalog, load = load) }
    }

    fun setSaved(item: Kept, on: Boolean) {
        unbora.steps.add(if (on) Step.SAVE else Step.UNSAVE, item.place)
        viewModelScope.launch { unbora.store.setSaved(item, on) }
    }

    fun setKnown(item: Kept, on: Boolean) {
        if (on) unbora.steps.add(Step.VISITED, item.place)
        viewModelScope.launch { unbora.store.setKnown(item, on) }
    }

    fun setVisiting(city: City, on: Boolean) {
        viewModelScope.launch { unbora.store.setVisiting(city, on) }
    }

    fun type(query: String) {
        searching?.cancel()
        val term = query.trim()
        val nameOf = Words(Languages.wrap(getApplication()))::name
        val known = KnownCities.matching(term, nameOf)
        _search.value = CitySearch(query, known, busy = term.length >= 2)
        if (term.length < 2) return
        searching = viewModelScope.launch {
            delay(300)
            val found = try {
                withTimeoutOrNull(12_000) { unbora.api.suggest(term) }
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            }
            val all = KnownCities.merge(known, found.orEmpty(), nameOf)
            _search.value = CitySearch(
                query, all,
                message = when {
                    found == null -> R.string.msg_network
                    all.isEmpty() -> R.string.msg_no_city
                    else -> null
                },
            )
        }
    }

    fun adOpened(ad: Ad) {
        viewModelScope.launch { quietly { unbora.api.adOpened(ad) } }
    }

    fun clearSearch() {
        searching?.cancel()
        _search.value = CitySearch()
    }

    fun choose(city: City, done: () -> Unit) {
        viewModelScope.launch {
            val zone = withContext(Dispatchers.Default) { CityClock.zoneFor(city.point, city.country) }
            unbora.store.setCity(city.copy(zone = zone))
            done()
        }
    }

    fun locationAllowed() = locator.allowed()

    /** Só a posição, para mostrar distância. */
    fun locate() {
        viewModelScope.launch { locator.find()?.let { point -> _state.update { it.copy(here = point) } } }
    }

    fun chooseHere(done: () -> Unit) {
        searching?.cancel()
        _search.value = CitySearch(busy = true)
        searching = viewModelScope.launch {
            val point = locator.find()
            val city = point?.let { quietly { unbora.api.here(it) } }
            if (city == null) {
                _search.value = CitySearch(message = R.string.msg_no_position)
                return@launch
            }
            _state.update { it.copy(here = point) }
            choose(city, done)
        }
    }

    fun locationDenied() {
        _search.update { it.copy(message = R.string.msg_denied) }
    }

    /** Para dados que têm reserva: falha de rede vira null. */
    private suspend fun <T> quietly(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    private companion object {
        const val MAX_AGE_MS = 24 * 60 * 60 * 1000L
    }
}
