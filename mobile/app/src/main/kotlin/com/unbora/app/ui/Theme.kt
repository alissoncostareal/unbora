package com.unbora.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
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

/**
 * Tudo é cinza neutro: cor, só nas fotos. As telas de uso são claras; a escolha da cidade é escura,
 * porque ali as fotos são o conteúdo.
 */
class Palette(
    val ground: Color, val raised: Color, val ink: Color, val muted: Color, val hairline: Color, val idle: Color, val open: Color,
)

private val Light = Palette(
    ground = Color(0xFFFFFFFF), raised = Color(0xFFF1F1F2), ink = Color(0xFF111113), muted = Color(0xFF63656A),
    hairline = Color(0xFFE3E3E5), idle = Color(0xFFC6C7CA), open = Color(0xFF0F7A3B),
)
private val Dark = Palette(
    ground = Color(0xFF0B0B0C), raised = Color(0xFF1C1C1E), ink = Color(0xFFF7F7F8), muted = Color(0xFFADAEB3),
    hairline = Color(0xFF2C2C2F), idle = Color(0xFF55565B), open = Color(0xFF6FE09A),
)

private val LocalPalette = staticCompositionLocalOf { Light }

val Ground: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ground
val Raised: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.raised
val Snow: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
val Mist: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val BarIdle: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.idle
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.hairline

/** Verde só para "aberto". */
val OpenGreen: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.open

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

private fun Palette.scheme() = (if (this === Dark) darkColorScheme() else lightColorScheme()).copy(
    primary = ink, onPrimary = ground, primaryContainer = raised, onPrimaryContainer = ink,
    secondaryContainer = raised, onSecondaryContainer = ink,
    background = ground, onBackground = ink, surface = ground, onSurface = ink, onSurfaceVariant = muted, surfaceTint = ground,
    surfaceContainer = ground, surfaceContainerLow = ground, surfaceContainerHigh = raised, surfaceContainerHighest = raised,
    outline = hairline, outlineVariant = hairline, inverseSurface = ink, inverseOnSurface = ground, inversePrimary = ground,
)

private val lightScheme = Light.scheme()
private val darkScheme = Dark.scheme()

private val square = RoundedCornerShape(0.dp)

@Composable
fun UnboraTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (dark) Dark else Light
    CompositionLocalProvider(LocalPalette provides palette, LocalContentColor provides palette.ink) {
        MaterialTheme(if (dark) darkScheme else lightScheme, Shapes(square, square, square, square, square), type, content)
    }
}

val Square = RectangleShape
