package com.unbora.core

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.tan

enum class Ground { WATER, GREEN, BUILDING, STREET, AVENUE, HIGHWAY }

/** Traço ou área do mapa. [lines] traz pares x, y de 0 a 1 dentro do quadro. */
class MapShape(val ground: Ground, val lines: List<FloatArray>)

data class TileId(val x: Int, val y: Int)

/** Lê só o que o cartão desenha de um quadro no formato Mapbox Vector Tile: água, verde, prédios e ruas. */
object MapTile {
    const val ZOOM = 14
    private const val COUNT = 1 shl ZOOM

    /** Posição no mapa do mundo, em quadros. A parte inteira diz o quadro; a fração, o ponto dentro dele. */
    fun position(point: Point): Pair<Double, Double> {
        val lat = Math.toRadians(point.lat.coerceIn(-85.0, 85.0))
        return (point.lng + 180) / 360 * COUNT to (1 - asinh(tan(lat)) / PI) / 2 * COUNT
    }

    /** Quadros que aparecem numa janela com centro em [x], [y]. */
    fun covering(x: Double, y: Double, width: Double, height: Double): List<TileId> =
        (floor(y - height / 2).toInt()..floor(y + height / 2).toInt()).filter { it in 0 until COUNT }.flatMap { row ->
            (floor(x - width / 2).toInt()..floor(x + width / 2).toInt()).map { TileId(it, row) }
        }

    /** O mundo dá a volta: depois da última coluna vem a primeira. */
    fun column(x: Int): Int = Math.floorMod(x, COUNT)

    fun parse(bytes: ByteArray): List<MapShape> {
        val shapes = ArrayList<MapShape>()
        Reader(bytes, 0, bytes.size).fields { field, reader -> if (field == 3) layer(reader.message(), shapes) else reader.skip() }
        return shapes
    }

    private fun layer(layer: Reader, out: MutableList<MapShape>) {
        var name = ""
        var extent = 4096
        val keys = ArrayList<String>()
        val values = ArrayList<String>()
        val features = ArrayList<Reader>()
        layer.fields { field, reader ->
            when (field) {
                1 -> name = reader.message().text()
                2 -> features += reader.message()
                3 -> keys += reader.message().text()
                4 -> values += value(reader.message())
                5 -> extent = reader.varint().toInt()
                else -> reader.skip()
            }
        }
        if (name !in LAYERS || extent <= 0) return
        for (feature in features) {
            var tags = LongArray(0)
            var geometry = LongArray(0)
            feature.fields { field, reader ->
                when (field) {
                    2 -> tags = reader.message().varints()
                    4 -> geometry = reader.message().varints()
                    else -> reader.skip()
                }
            }
            var kind = ""
            for (i in 0 until tags.size - 1 step 2) {
                if (keys.getOrNull(tags[i].toInt()) == "class") kind = values.getOrNull(tags[i + 1].toInt()).orEmpty()
            }
            val ground = ground(name, kind) ?: continue
            lines(geometry, extent.toFloat()).takeIf { it.isNotEmpty() }?.let { out += MapShape(ground, it) }
        }
    }

    private fun ground(layer: String, kind: String): Ground? = when (layer) {
        "water" -> Ground.WATER
        "park" -> Ground.GREEN
        "landcover" -> if (kind == "grass" || kind == "wood") Ground.GREEN else null
        "building" -> Ground.BUILDING
        else -> when (kind) {
            "motorway", "trunk" -> Ground.HIGHWAY
            "primary", "secondary" -> Ground.AVENUE
            "tertiary", "minor", "busway" -> Ground.STREET
            else -> null
        }
    }

    private fun value(message: Reader): String {
        var text = ""
        message.fields { field, reader -> if (field == 1) text = reader.message().text() else reader.skip() }
        return text
    }

    private fun lines(commands: LongArray, extent: Float): List<FloatArray> {
        val lines = ArrayList<FloatArray>()
        val line = ArrayList<Float>()
        fun close() {
            if (line.size >= 4) lines += line.toFloatArray()
            line.clear()
        }
        var x = 0L
        var y = 0L
        var i = 0
        while (i < commands.size) {
            val command = (commands[i] and 7).toInt()
            val times = (commands[i] ushr 3).toInt()
            i++
            if (command != MOVE && command != LINE) continue
            repeat(times) {
                if (i + 1 >= commands.size) return@repeat
                x += zigzag(commands[i])
                y += zigzag(commands[i + 1])
                i += 2
                if (command == MOVE) close()
                line += x / extent
                line += y / extent
            }
        }
        close()
        return lines
    }

    private fun zigzag(value: Long) = (value ushr 1) xor -(value and 1)

    private const val MOVE = 1
    private const val LINE = 2
    private val LAYERS = setOf("water", "park", "landcover", "building", "transportation")

    /** Leitor mínimo de protobuf sobre um trecho do arquivo. */
    private class Reader(private val bytes: ByteArray, private var at: Int, private val end: Int) {
        private var wire = 0

        inline fun fields(read: (Int, Reader) -> Unit) {
            while (more()) read(next(), this)
        }

        fun more() = at < end

        fun next(): Int {
            val key = varint()
            wire = (key and 7).toInt()
            return (key ushr 3).toInt()
        }

        fun varint(): Long {
            var value = 0L
            var shift = 0
            while (shift < 64) {
                require(at < end) { "quadro cortado" }
                val byte = bytes[at++].toInt()
                value = value or ((byte and 0x7f).toLong() shl shift)
                if (byte and 0x80 == 0) return value
                shift += 7
            }
            throw IllegalArgumentException("numero invalido")
        }

        fun message(): Reader {
            require(wire == 2) { "campo inesperado" }
            val size = varint()
            require(size in 0..(end - at).toLong()) { "quadro cortado" }
            return Reader(bytes, at, at + size.toInt()).also { at += size.toInt() }
        }

        fun skip() {
            when (wire) {
                0 -> varint()
                1 -> at += 8
                2 -> message()
                5 -> at += 4
                else -> throw IllegalArgumentException("campo inesperado")
            }
        }

        fun text() = String(bytes, at, end - at, Charsets.UTF_8)

        fun varints(): LongArray {
            val out = ArrayList<Long>()
            while (more()) out += varint()
            return out.toLongArray()
        }
    }
}
