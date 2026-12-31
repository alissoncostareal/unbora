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

/** O mesmo preto-tinta do site. */
val Ground = Color(0xFF0B0A0A)
val Raised = Color(0xFF1C1917)
val Linen = Color(0xFFFAF8F5)
val Sand = Color(0xFFC9BDB1)
/** Texto secundário sobre fundo claro. */
val PaperMuted = Color(0xFF6F6A63)
val BarIdle = Color(0xFF75695F)
val Hairline = Color(0xFF3A332E)
val Terracotta = Color(0xFF9A4632)
val DeepTerracotta = Color(0xFF7C2F1D)
val Coral = Color(0xFFE59A82)

/** Cada família de lugar tem um tom de fundo; o texto claro passa de 5:1 em todos. */
fun tone(kind: Kind): Color = when (kind) {
    Kind.RESTAURANT, Kind.FAST_FOOD -> Terracotta
    Kind.BAR, Kind.NIGHT_CLUB -> Color(0xFF6E2440)
    Kind.CAFE, Kind.ICE_CREAM -> Color(0xFF6B4632)
    Kind.PARK, Kind.BEACH -> Color(0xFF1F5566)
    else -> Color(0xFF3E3A66)
}

/** Verde só para "aberto". */
val OpenGreen = Color(0xFF86C99A)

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
    primaryContainer = Terracotta, onPrimaryContainer = Linen,
    secondaryContainer = Terracotta, onSecondaryContainer = Linen,
    background = Ground, onBackground = Linen,
    surface = Ground, onSurface = Linen, onSurfaceVariant = Sand,
    surfaceContainer = Ground, surfaceContainerLow = Ground, surfaceContainerHigh = Raised, surfaceContainerHighest = Raised,
    outline = Hairline, outlineVariant = Hairline,
    inverseSurface = Linen, inverseOnSurface = Ground, inversePrimary = Terracotta,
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
