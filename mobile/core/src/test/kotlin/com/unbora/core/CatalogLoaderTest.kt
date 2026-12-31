package com.unbora.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CatalogLoaderTest {
    private val city = City("Lisboa", "", "Portugal", 38.7, -9.13)
    private fun place(id: String) = Place(id, id, "bar", latitude = 0.0, longitude = 0.0, openingHours = "24/7")

    @Test fun `junta as buscas sem repetir lugar`() = runBlocking {
        val result = CatalogLoader { _, query -> listOf(place("comum"), place("q-$query")) }.load(city)
        assertEquals(CatalogLoader.QUERIES.size + 1, result.places.size)
        assertTrue(result.complete)
    }

    @Test fun `cidade nova avisa e tenta de novo`() = runBlocking {
        var calls = 0
        var warned = 0
        val loader = CatalogLoader { _, _ -> if (++calls <= 2) emptyList() else listOf(place("a")) }
        assertEquals(1, loader.load(city, waitMs = 1) { warned++ }.places.size)
        assertEquals(2, warned)
    }

    @Test fun `cidade sem lugares termina vazia`() = runBlocking {
        assertTrue(CatalogLoader { _, _ -> emptyList() }.load(city, attempts = 3, waitMs = 1).places.isEmpty())
    }

    @Test fun `busca que falha deixa o resultado incompleto`() = runBlocking {
        val result = CatalogLoader { _, query -> if (query == "bar") throw IOException() else listOf(place("a")) }.load(city)
        assertEquals(1, result.places.size)
        assertFalse(result.complete)
    }

    @Test fun `sem rede vira erro`() {
        assertThrows(IOException::class.java) { runBlocking { CatalogLoader { _, _ -> throw IOException() }.load(city) } }
    }

    @Test fun `contagem bate com o baralho`() {
        val places = listOf(place("a"), place("b"), place("c").copy(openingHours = "10:00-12:00"))
        val at = Moment(5, 21 * 60)
        assertEquals(Deck.at(places, setOf("a"), at, 1).size, Deck.count(places, setOf("a"), at))
    }
}
