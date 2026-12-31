package com.unbora.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTileTest {
    private fun field(number: Int, body: ByteArray) = byteArrayOf((number shl 3 or 2).toByte(), body.size.toByte()) + body
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun layer(name: String, kind: String) = field(
        3,
        // o nome vem depois dos traços de propósito: a ordem dos campos não é garantida
        field(2, field(2, bytes(0, 0)) + bytes(3 shl 3, 2) + field(4, bytes(9, 0, 0, 18, 20, 0, 0, 20))) +
            field(1, name.toByteArray()) + field(3, "class".toByteArray()) + field(4, field(1, kind.toByteArray())) + bytes(5 shl 3, 10),
    )

    @Test fun `le rua e ignora o que nao desenha`() {
        val shapes = MapTile.parse(layer("transportation", "primary") + layer("transportation", "path") + layer("poi", "bar"))
        assertEquals(listOf(Ground.AVENUE), shapes.map { it.ground })
        assertArrayEquals(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f), shapes.single().lines.single(), 0.001f)
    }

    @Test fun `quadro cortado nao derruba o app`() {
        val whole = layer("water", "ocean")
        assertThrows(IllegalArgumentException::class.java) { MapTile.parse(whole.copyOf(whole.size - 3)) }
        assertTrue(MapTile.parse(ByteArray(0)).isEmpty())
    }

    @Test fun `posicao e quadros vizinhos em qualquer lugar do mundo`() {
        val (x, y) = MapTile.position(Point(0.0, 0.0))
        assertEquals(8192.0, x, 1e-6)
        assertEquals(8192.0, y, 1e-6)
        assertEquals(1, MapTile.covering(10.5, 10.5, 0.4, 0.3).size)
        assertEquals(listOf(TileId(9, 10), TileId(10, 10)), MapTile.covering(10.1, 10.5, 0.4, 0.3))
        assertEquals(16383, MapTile.column(-1))
        assertEquals(0, MapTile.column(16384))
        assertTrue(MapTile.covering(5.0, 0.0, 0.4, 0.4).all { it.y == 0 })
    }
}
