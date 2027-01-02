package com.unbora.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.app.R
import com.unbora.core.City
import com.unbora.core.KnownCities

/** Cidade no nome de quem mora nela. As fotos vão no app: a primeira tela não depende da rede. */
private class Shot(val local: String, known: String, @DrawableRes val image: Int, val credit: String) {
    val city: City = KnownCities.all.first { it.name == known }
}

private val SHOTS by lazy {
    listOf(
        Shot("Fortaleza", "Fortaleza", R.drawable.city_fortaleza, "ME/Portal da Copa, CC BY-SA 3.0"),
        Shot("Lisboa", "Lisboa", R.drawable.city_lisboa, "Deensel, CC BY 2.0"),
        Shot("İstanbul", "Istambul", R.drawable.city_istambul, "Hunanuk, CC0"),
        Shot("Rio de Janeiro", "Rio de Janeiro", R.drawable.city_rio, "Rafael Rabello de Barros, CC BY-SA 3.0"),
        Shot("القاهرة", "Cairo", R.drawable.city_cairo, "Wael El Sisi, CC BY-SA 3.0"),
        Shot("Paris", "Paris", R.drawable.city_paris, "Jeremy Segrott, CC BY 2.0"),
        Shot("Buenos Aires", "Buenos Aires", R.drawable.city_buenosaires, "Deensel, CC BY 2.0"),
        Shot("서울", "Seul", R.drawable.city_seul, "Seoul Metropolitan Fire & Disaster HQ, CC BY-SA 4.0"),
    )
}

/** Foto que já vem no app para esta cidade: aparece na hora, mesmo sem rede. */
fun bundledPhoto(city: City): Pair<Int, String>? =
    SHOTS.firstOrNull { it.city.point.kmTo(city.point) < 25 }?.let { it.image to it.credit }

private val GAP = 6.dp

/** Parede de cidades reais: duas colunas que correm devagar em sentidos opostos. Com [onChoose], tocar numa foto abre a cidade. */
@Composable
fun WorldWall(onChoose: ((City) -> Unit)?, modifier: Modifier = Modifier) {
    val drift = rememberInfiniteTransition(label = "parede")
    val turn by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(70_000, easing = LinearEasing)), label = "volta")
    Row(modifier.clipToBounds(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
        repeat(2) { column ->
            val shots = SHOTS.filterIndexed { index, _ -> index % 2 == column }
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).graphicsLayer {
                        // a lista vem duas vezes, então andar metade da altura fecha a volta sem salto
                        val half = (size.height + GAP.toPx()) / 2
                        translationY = -half * if (column == 0) turn else 1f - turn
                    },
                    verticalArrangement = Arrangement.spacedBy(GAP),
                ) {
                    repeat(2) { copy -> shots.forEach { Tile(it, copy == 0, onChoose) } }
                }
            }
        }
    }
}

@Composable
private fun Tile(shot: Shot, spoken: Boolean, onChoose: ((City) -> Unit)?) {
    val words = LocalWords.current
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.78f).background(Raised)
            .then(if (spoken) Modifier else Modifier.clearAndSetSemantics {})
            .then(
                if (onChoose == null) Modifier
                else Modifier.clickable(onClickLabel = words(R.string.choose_city, words.name(shot.city)), role = Role.Button) { onChoose(shot.city) },
            ),
    ) {
        Image(painterResource(shot.image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Ground.copy(alpha = 0.9f))))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(shot.local, style = MaterialTheme.typography.titleLarge, color = Snow)
            Text(words.list(words.name(shot.city), words.country(shot.city)), style = MaterialTheme.typography.labelMedium, color = Snow)
            Text(shot.credit, style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
