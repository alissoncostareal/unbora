package com.unbora.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
import com.unbora.core.Kind

/** Neutros frios. O azul cobre os blocos; o coral marca só o que está escolhido. */
val Ground = Color(0xFF090A0D)
val Raised = Color(0xFF171A21)
val Snow = Color(0xFFF6F7FA)
val Mist = Color(0xFFA9B0BF)
/** Texto secundário sobre fundo claro. */
val PaperMuted = Color(0xFF5D6473)
val BarIdle = Color(0xFF4A5264)
val Hairline = Color(0xFF2A2F3A)
val Cobalt = Color(0xFF2342D1)
val DeepCobalt = Color(0xFF1B2F96)
val Coral = Color(0xFFFF7A66)

/** Cada família de lugar tem um tom de fundo; o texto claro passa de 5:1 em todos. */
fun tone(kind: Kind): Color = when (kind) {
    Kind.RESTAURANT, Kind.FAST_FOOD -> Color(0xFFC22745)
    Kind.BAR, Kind.NIGHT_CLUB -> Color(0xFF6A2BC0)
    Kind.CAFE, Kind.ICE_CREAM -> Color(0xFFA82470)
    Kind.PARK, Kind.BEACH -> Color(0xFF08708A)
    else -> Cobalt
}

/** Verde só para "aberto". */
val OpenGreen = Color(0xFF6FE09A)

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

private val colors = darkColorScheme(
    primary = Coral, onPrimary = Ground,
    primaryContainer = Cobalt, onPrimaryContainer = Snow,
    secondaryContainer = Cobalt, onSecondaryContainer = Snow,
    background = Ground, onBackground = Snow,
    surface = Ground, onSurface = Snow, onSurfaceVariant = Mist,
    surfaceContainer = Ground, surfaceContainerLow = Ground, surfaceContainerHigh = Raised, surfaceContainerHighest = Raised,
    outline = Hairline, outlineVariant = Hairline,
    inverseSurface = Snow, inverseOnSurface = Ground, inversePrimary = Cobalt,
)

private val square = RoundedCornerShape(0.dp)

@Composable
fun UnboraTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = colors,
    typography = type,
    shapes = Shapes(square, square, square, square, square),
    content = content,
)

val Square = RectangleShape
