package com.unbora.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.network.HttpException
import com.unbora.app.BuildConfig
import com.unbora.core.Place
import java.util.concurrent.ConcurrentHashMap

/** A API acha a foto no site do lugar quando alguém o vê; quem não tem site nem pergunta. */
class PlacePhotoState(val url: String?) {
    var shown by mutableStateOf(false)
}

/** Lugares que a API já disse não ter foto; vale até fechar o app. */
private val without = ConcurrentHashMap.newKeySet<String>()

@Composable
fun rememberPlacePhoto(place: Place): PlacePhotoState = remember(place.id) {
    val url = "${BuildConfig.API_URL.trimEnd('/')}/locations/places/${place.id}/photo"
    PlacePhotoState(url.takeIf { place.safeWebsite != null && it !in without })
}

/** Aparece por cima da cor do tipo só depois de carregar. [shade] escurece onde fica o texto. */
@Composable
fun PlacePhoto(state: PlacePhotoState, modifier: Modifier, shade: Boolean = true) {
    val url = state.url ?: return
    Box(modifier) {
        AsyncImage(
            url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            onSuccess = { state.shown = true },
            onError = { if ((it.result.throwable as? HttpException)?.response?.code == 404) without += url },
        )
        if (shade && state.shown) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Ground.copy(alpha = 0.6f), 0.35f to Ground.copy(alpha = 0.25f), 0.6f to Ground.copy(alpha = 0.6f), 1f to Ground.copy(alpha = 0.92f),
                    ),
                ),
            )
        }
    }
}
