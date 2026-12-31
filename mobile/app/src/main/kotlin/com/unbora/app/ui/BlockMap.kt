package com.unbora.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.unbora.app.UnboraApp
import com.unbora.core.Ground as Terrain
import com.unbora.core.MapShape
import com.unbora.core.MapTile
import com.unbora.core.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

private val Land = Color(0xFF1A1B1E)
private val COLORS = mapOf(
    Terrain.GREEN to Color(0xFF1D2B24), Terrain.WATER to Color(0xFF17303A), Terrain.BUILDING to Color(0xFF25262A),
    Terrain.STREET to Color(0xFF3A3C42), Terrain.AVENUE to Color(0xFF50535B), Terrain.HIGHWAY to Color(0xFF676B75),
)
private val WIDTHS = mapOf(Terrain.STREET to 2.5.dp, Terrain.AVENUE to 4.5.dp, Terrain.HIGHWAY to 6.dp)

/** Parte do quadro que cabe na largura do cartão: perto de 800 m no equador. */
private const val SPAN = 0.32

/** O quarteirão de verdade, em tons escuros, com o lugar no centro. Sem rede fica o fundo e o desenho do tipo. */
@Composable
fun BlockMap(place: Place, modifier: Modifier) {
    val tiles = (LocalContext.current.applicationContext as UnboraApp).tiles
    BoxWithConstraints(modifier.background(Land).clipToBounds(), Alignment.Center) {
        val ratio = (maxHeight / maxWidth).toDouble()
        val (x, y) = MapTile.position(place.point)
        val paths by produceState<Map<Terrain, Path>?>(null, place.id, ratio) {
            value = coroutineScope {
                MapTile.covering(x, y, SPAN, SPAN * ratio).map { id -> async { tiles.tile(id)?.let { id to it } } }.awaitAll()
            }.filterNotNull().takeIf { it.isNotEmpty() }?.let { found ->
                withContext(Dispatchers.Default) {
                    Terrain.entries.associateWith { ground ->
                        Path().apply {
                            fillType = PathFillType.EvenOdd
                            found.forEach { (id, shapes) -> add(shapes, ground, (id.x - x).toFloat(), (id.y - y).toFloat()) }
                        }
                    }
                }
            }
        }
        val shown by animateFloatAsState(if (paths == null) 0f else 1f, tween(220), label = "mapa")
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
            val scale = (size.width / SPAN).toFloat()
            withTransform({
                translate(size.width / 2, size.height / 2)
                scale(scale, scale, androidx.compose.ui.geometry.Offset.Zero)
            }) {
                // a ordem do enum é a ordem do desenho: ruas por cima de prédios
                paths?.forEach { (ground, path) ->
                    val width = WIDTHS[ground]
                    drawPath(
                        path, COLORS.getValue(ground),
                        style = if (width == null) Fill else Stroke(width.toPx() / scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
        Box(Modifier.size(44.dp).background(place.kind.tone), Alignment.Center) {
            Icon(Icons.of(place.kind), null, Modifier.size(24.dp), tint = Snow)
        }
    }
}

private fun Path.add(shapes: List<MapShape>, ground: Terrain, left: Float, top: Float) {
    for (shape in shapes) {
        if (shape.ground != ground) continue
        for (line in shape.lines) {
            moveTo(left + line[0], top + line[1])
            for (i in 2 until line.size step 2) lineTo(left + line[i], top + line[i + 1])
            if (ground !in WIDTHS) close()
        }
    }
}
