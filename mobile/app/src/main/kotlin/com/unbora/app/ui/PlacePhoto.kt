package com.unbora.app.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import android.content.Context
import androidx.compose.runtime.Composable
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import coil3.compose.AsyncImage
import coil3.network.HttpException
import com.unbora.app.BuildConfig
import com.unbora.app.R
import com.unbora.app.UnboraApp
import com.unbora.core.GooglePhoto
import com.unbora.core.Place
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/** A API acha a foto no site do lugar quando alguém o vê; quem não tem site nem pergunta. */
class PlacePhotoState(url: String?, known: Boolean) {
    var url by mutableStateOf(url)

    /** Preenchida quando a foto é do Google Maps, que pede crédito próprio e não deixa guardar a imagem. */
    var google by mutableStateOf<GooglePhoto?>(null)

    /** Já se sabe que a foto existe: a tela pode guardar o espaço dela. */
    var expected by mutableStateOf(url != null && known)
    var shown by mutableStateOf(false)
    var settled by mutableStateOf(false)
}

/** Fotos que já chegaram, e lugares que a API disse não ter; valem até fechar o app. */
private val with = ConcurrentHashMap.newKeySet<String>()
private val without = ConcurrentHashMap.newKeySet<String>()

/** Respostas do Google desta vez que o app foi aberto: voltar à página não gasta outra foto do limite. */
private val fromGoogle = ConcurrentHashMap<String, Optional<GooglePhoto>>()

@Composable
fun rememberPlacePhoto(place: Place): PlacePhotoState = remember(place.id) {
    val url = photoUrl(place)
    PlacePhotoState(url.takeIf { mayHavePhoto(place) && it !in without }, place.photoUrl != null || url in with)
}

/** Endereço da foto que já se sabe existir; null quando o lugar não tem ou ninguém perguntou ainda. */
fun knownPhoto(place: Place): String? =
    photoUrl(place).takeIf { mayHavePhoto(place) && it !in without && (place.photoUrl != null || it in with) }

/** Na página do lugar: pergunta pela foto e só então abre o espaço dela. */
@Composable
fun askForPhoto(place: Place): PlacePhotoState {
    val context = LocalContext.current
    val photo = rememberPlacePhoto(place)
    LaunchedEffect(place.id) {
        if (photo.url != null && !photo.expected) {
            findPhotos(context, listOf(place))
            photo.expected = photo.url in with
        }
        if (!photo.expected) {
            val found = fromGoogle[place.id] ?: try {
                Optional.ofNullable((context.applicationContext as UnboraApp).api.googlePhoto(place.id)).also { fromGoogle[place.id] = it }
            } catch (_: IOException) {
                Optional.empty()
            }
            found.ifPresent {
                photo.google = it
                photo.url = it.url
                photo.expected = true
            }
        }
    }
    return photo
}

/** Aparece por cima do mapa ou do desenho do tipo só depois de carregar. */
@Composable
fun PlacePhoto(state: PlacePhotoState, modifier: Modifier) {
    val url = state.url ?: return
    val scope = rememberCoroutineScope()
    SteadyImage(
        url, null, modifier, store = state.google == null,
        onSuccess = {
            with += url
            state.shown = true
            scope.launch {
                delay(FADE_MS)
                state.settled = true
            }
        },
        onGone = { missing ->
            if (missing) without += url
            state.expected = false
        },
    )
}

/**
 * Foto que insiste: rede ruim perde a consulta de DNS, e sem nova tentativa o espaço ficaria vazio até sair da tela.
 * [onGone] vem quando a foto não existe (true) ou quando acabaram as tentativas.
 */
@Composable
fun SteadyImage(url: String, description: String?, modifier: Modifier, store: Boolean = true, onSuccess: () -> Unit = {}, onGone: (missing: Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val image = remember(url, store) {
        ImageRequest.Builder(context).data(url).apply { if (!store) diskCachePolicy(CachePolicy.DISABLED) }.build()
    }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url, failed) {
        if (failed) {
            delay(RETRY_MS[attempt])
            attempt++
            failed = false
        }
    }
    key(url, attempt) {
        AsyncImage(
            image, description, modifier, contentScale = ContentScale.Crop,
            onSuccess = { onSuccess() },
            onError = {
                val missing = (it.result.throwable as? HttpException)?.response?.code == 404
                if (!missing && attempt < RETRY_MS.size) failed = true else onGone(missing)
            },
        )
    }
}

/** Pergunta pelas fotos dos primeiros lugares da lista, duas por vez, antes de eles chegarem à tela. */
suspend fun findPhotos(context: Context, places: List<Place>) = coroutineScope {
    val gate = Semaphore(2)
    places.filter { it.safeWebsite != null && it.photoUrl == null }.take(AHEAD).forEach { place ->
        val url = photoUrl(place)
        if (url in with || url in without) return@forEach
        launch {
            gate.withPermit {
                val result = SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(url).size(1080).build())
                if (result is SuccessResult) with += url
                else if (((result as? ErrorResult)?.throwable as? HttpException)?.response?.code == 404) without += url
            }
        }
    }
}

private fun mayHavePhoto(place: Place) = place.safeWebsite != null || place.photoUrl != null

/** De quem é a foto: o autor, na Wikimedia, ou o site do lugar. */
fun Words.photoCredit(place: Place): String =
    place.photoCredit?.let { this(R.string.photo_credit, it) } ?: this(R.string.photo_from_site)

/** Endereço já conhecido vai direto ao site; a API só entra para procurar, e essa busca pode levar segundos. */
private fun photoUrl(place: Place) = place.photoUrl?.takeIf { it.startsWith("https://") } ?: "${BuildConfig.API_URL.trimEnd('/')}/locations/places/${place.id}/photo"

private const val AHEAD = 16

/** Espera antes de cada nova tentativa. */
private val RETRY_MS = longArrayOf(2_000, 5_000, 15_000, 30_000)

/** Tempo da entrada da foto no Coil: o mapa só sai depois que ela cobre tudo. */
private const val FADE_MS = 300L
