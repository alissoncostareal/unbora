package com.unbora.app.ui

import com.unbora.core.Kind
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.unbora.app.R

val Ground = Color(0xFF0B0B0C)
val Raised = Color(0xFF1C1C1E)
val Snow = Color(0xFFF7F7F8)
val Mist = Color(0xFFADAEB3)
val BarIdle = Color(0xFF55565B)
val Hairline = Color(0xFF2C2C2F)

/** Verde só para "aberto". */
val OpenGreen = Color(0xFF6FE09A)

private val Eat = Color(0xFFB5402A)
private val Drink = Color(0xFF8E2F5B)
private val Culture = Color(0xFF3457B2)
private val Outside = Color(0xFF1F6F78)
private val Plain = Color(0xFF4A4C52)

/** A cor diz o tipo de programa: comer, beber, ver ou andar ao ar livre. Texto claro lê bem em todas. */
val Kind.tone: Color
    get() = when (this) {
        Kind.RESTAURANT, Kind.FAST_FOOD, Kind.ICE_CREAM -> Eat
        Kind.BAR, Kind.CAFE, Kind.NIGHT_CLUB -> Drink
        Kind.MUSEUM, Kind.CULTURE, Kind.THEATER, Kind.CINEMA, Kind.GALLERY, Kind.SIGHT -> Culture
        Kind.PARK, Kind.BEACH -> Outside
        Kind.OTHER -> Plain
    }

/** Texto secundário sobre fundo claro, nas telas escuras. */
val PaperMuted = Color(0xFF5D6473)

@OptIn(ExperimentalTextApi::class)
private fun figtree(weight: Int) =
    Font(R.font.figtree, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val Figtree = FontFamily(figtree(400), figtree(500), figtree(600))

/** A largura da letra vai de 62 a 125 no eixo `wdth` da Archivo. */
private val archivo = HashMap<Int, FontFamily>()

@OptIn(ExperimentalTextApi::class)
fun archivo(width: Int): FontFamily = archivo.getOrPut(width) {
    FontFamily(
        Font(
            R.font.archivo, FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(800), FontVariation.width(width.toFloat())),
        ),
    )
}

private fun text(size: Int, line: Int, weight: Int = 400) =
    TextStyle(fontFamily = Figtree, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

private fun title(size: Int, line: Int) =
    TextStyle(fontFamily = archivo(100), fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = line.sp)

private val type = Typography(
    headlineLarge = title(32, 36), headlineMedium = title(26, 31), headlineSmall = title(22, 27),
    titleLarge = title(20, 25), titleMedium = text(17, 23, 600), titleSmall = text(15, 20, 600),
    bodyLarge = text(17, 25), bodyMedium = text(15, 22), bodySmall = text(13, 18),
    labelLarge = text(15, 20, 600), labelMedium = text(13, 17, 500), labelSmall = text(12, 16, 500),
)

private val scheme = darkColorScheme().copy(
    primary = Snow, onPrimary = Ground, primaryContainer = Raised, onPrimaryContainer = Snow,
    secondaryContainer = Raised, onSecondaryContainer = Snow,
    background = Ground, onBackground = Snow, surface = Ground, onSurface = Snow, onSurfaceVariant = Mist, surfaceTint = Ground,
    surfaceContainer = Ground, surfaceContainerLow = Ground, surfaceContainerHigh = Raised, surfaceContainerHighest = Raised,
    outline = Hairline, outlineVariant = Hairline, inverseSurface = Snow, inverseOnSurface = Ground, inversePrimary = Ground,
)

private val square = RoundedCornerShape(0.dp)

@Composable
fun UnboraTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Snow) {
        MaterialTheme(scheme, Shapes(square, square, square, square, square), type, content)
    }
}

val Square = RectangleShape
