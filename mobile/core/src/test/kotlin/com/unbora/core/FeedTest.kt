package com.unbora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedTest {
    private val friday21 = Moment(5, 21 * 60)
    private val sights = List(3) { Sight("Ponto $it", "https://exemplo.com/$it.jpg") }
    private fun place(id: String, type: String = "bar", area: String = "Centro", cuisine: String? = null, hours: String? = "24/7", name: String = id) =
        Place(id, name, type, address = "Rua A, 1 - $area - Cidade", latitude = 0.0, longitude = 0.0, openingHours = hours, cuisine = cuisine)

    private fun build(audience: Audience, places: List<Place>, known: List<Place> = emptyList(), seed: Long = 1) =
        Feed.build(audience, places, sights, known, friday21, seed)

    @Test fun `quem viaja comeca pela cidade e quem mora pelos lugares`() {
        val places = List(8) { place("b$it") } + place("museu", "museum")
        val visitor = build(Audience.VISITOR, places)
        assertTrue(visitor.first() is FeedItem.View)
        assertEquals("museu", visitor.filterIsInstance<FeedItem.Spot>().first().place.id)
        assertTrue(build(Audience.LOCAL, places).first() is FeedItem.Spot)
    }

    @Test fun `cada item aparece uma vez e nada se perde`() {
        val places = List(12) { place("b$it") } + place("sem", hours = null)
        for (audience in Audience.entries) {
            val feed = build(audience, places)
            assertEquals(feed.size, feed.map { it.key }.toSet().size)
            assertEquals(13, feed.count { it is FeedItem.Spot })
            assertEquals(3, feed.count { it is FeedItem.View })
        }
    }

    @Test fun `sem horario nao diz que esta aberto`() {
        val spot = build(Audience.LOCAL, listOf(place("sem", hours = null))).filterIsInstance<FeedItem.Spot>().single()
        assertNull(spot.open)
    }

    @Test fun `bairro sugerido e novo para a pessoa`() {
        val places = List(4) { place("c$it") } + List(4) { place("p$it", area = "Praia") }
        val known = listOf(places.first())
        val feed = build(Audience.LOCAL, places, known)
        assertEquals("Praia", feed.filterIsInstance<FeedItem.Area>().single().name)
        val spots = feed.filterIsInstance<FeedItem.Spot>()
        assertFalse(spots.any { it.place.id == "c0" })
        assertTrue(spots.all { (it.note != null) == (it.place.neighborhood == "Praia") })
    }

    @Test fun `busca ignora acento e entende tipo e bairro`() {
        val places = listOf(place("1", "cafe", name = "São Pão"), place("2", area = "Aldeota", name = "Bar do Zé"), place("3", "museum", name = "Museu"))
        val words = mapOf(Kind.CAFE to "Café", Kind.BAR to "Bar", Kind.MUSEUM to "Museu")
        fun ids(query: String) = PlaceSearch.find(places, query) { "${words[it.kind]} ${it.neighborhood}" }.map { it.id }
        assertEquals(listOf("1"), ids("sao pao"))
        assertEquals(listOf("2"), ids("bar aldeota"))
        assertEquals(listOf("1"), ids("CAFÉ"))
        assertEquals(emptyList<String>(), ids("  "))
    }

    @Test fun `praca aberta a noite vai para o fim e de dia nao`() {
        val places = List(3) { place("p$it", "park") } + List(3) { place("b$it") }
        fun order(at: Moment) = Feed.build(Audience.LOCAL, places, sights, emptyList(), at, 1).filterIsInstance<FeedItem.Spot>().map { it.place.kind }
        assertEquals(List(3) { Kind.BAR } + List(3) { Kind.PARK }, order(Moment(5, 23 * 60)))
        assertTrue(order(Moment(6, 10 * 60)).take(2).contains(Kind.PARK))
    }

    @Test fun `cozinha da regiao so quando e a principal`() {
        val places = listOf(place("sertao", "restaurant", cuisine = "regional;pizza"), place("lanche", "fast_food", cuisine = "regional"), place("pizza", "restaurant", cuisine = "pizza;regional"))
        val noted = build(Audience.VISITOR, places).filterIsInstance<FeedItem.Spot>().filter { it.note != null }.map { it.place.id }
        assertEquals(listOf("sertao"), noted)
    }

    @Test fun `o gosto sobe o tipo preferido sem esconder os outros`() {
        val places = List(10) { place("b$it") } + List(10) { place("c$it", "cafe") }
        fun cafes(taste: Map<Kind, Double>) = Feed.build(Audience.LOCAL, places, emptyList(), emptyList(), friday21, 1, taste)
            .filterIsInstance<FeedItem.Spot>().also { assertEquals(20, it.size) }.take(10)
        val liked = cafes(mapOf(Kind.CAFE to 1.0))
        assertTrue(liked.count { it.place.kind == Kind.CAFE } > cafes(emptyMap()).count { it.place.kind == Kind.CAFE })
        assertTrue(liked.any { it.place.kind == Kind.BAR })
        assertEquals(3, liked.count { it.note == Note.LIKED })
    }

    @Test fun `anuncio entra uma vez e depois dos primeiros lugares`() {
        val feed = Feed.build(Audience.LOCAL, List(8) { place("b$it") }, emptyList(), emptyList(), friday21, 1, ads = listOf(Ad("1", "Casa", "bar")))
        assertTrue(feed[2] is FeedItem.Sponsored)
        assertEquals(1, feed.count { it is FeedItem.Sponsored })
    }
}
