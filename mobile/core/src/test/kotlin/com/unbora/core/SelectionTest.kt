package com.unbora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SelectionTest {
    private val friday21 = Moment(5, 21 * 60)
    private fun place(id: String, type: String, hours: String? = "24/7", lat: Double = 0.0) =
        Place(id, id, type, latitude = lat, longitude = 0.0, openingHours = hours)

    @Test fun `baralho so tem lugar aberto e desconhecido`() {
        val places = listOf(
            place("aberto", "bar"), place("fechado", "bar", "Mo 10:00-12:00"), place("sem-horario", "bar", null),
            place("conhecido", "bar"), place("fechando", "bar", "10:00-21:10"),
        )
        assertEquals(listOf("aberto"), Deck.at(places, setOf("conhecido"), friday21, 1).map { it.place.id })
    }

    @Test fun `ordem nao muda com a hora e alterna tipos`() {
        val places = List(4) { place("b$it", "bar") } + List(4) { place("r$it", "restaurant") }
        val deck = Deck.at(places, emptySet(), friday21, 7).map { it.place }
        assertEquals(deck, Deck.at(places, emptySet(), friday21 + 90, 7).map { it.place })
        assertTrue(deck.zipWithNext().all { (a, b) -> a.kind != b.kind })
    }

    @Test fun `lugar sem horario aparece a parte`() {
        val places = listOf(place("aberto", "bar"), place("sem", "bar", null), place("ilegivel", "bar", "quando der"), place("visto", "bar", null))
        assertEquals(setOf("sem", "ilegivel"), Deck.withoutHours(places, setOf("visto"), 1).map { it.id }.toSet())
    }

    @Test fun `regua comeca agora e segue nas meias horas`() {
        val slots = Deck.slots(Moment(5, 21 * 60 + 10))
        assertEquals(listOf(0, 20, 50), slots.take(3))
        assertEquals(25, slots.size)
        assertEquals(30, Deck.slots(friday21)[1])
    }

    @Test fun `indicacao respeita tempo e familia`() {
        val places = listOf(place("bar", "bar"), place("curto", "restaurant", "10:00-22:00"), place("longo", "restaurant"))
        val advice = Advisor.advise(places, emptySet(), Ask("encontro", "familia", 120), friday21, 1, null)
        assertEquals(listOf("longo"), advice.picks.map { it.place.id })
    }

    @Test fun `sem nada agora diz quando tem`() {
        val places = listOf(place("cafe", "cafe", "08:00-12:00"))
        val ask = Ask("paz", "sozinho", 60)
        val advice = Advisor.advise(places, emptySet(), ask, friday21, 1, null)
        assertTrue(advice.picks.isEmpty())
        assertEquals(11 * 60, advice.nextIn)
        assertNull(Advisor.advise(emptyList(), emptySet(), ask, friday21, 1, null).nextIn)
    }

    @Test fun `humor criado no admin ainda indica`() =
        assertEquals(1, Advisor.advise(listOf(place("x", "bar")), emptySet(), Ask("novo", "nova", 60), friday21, 1, null).picks.size)

    @Test fun `fuso vem da cidade`() {
        fun zone(lat: Double, lng: Double, country: String) = CityClock.zoneFor(Point(lat, lng), country)
        assertEquals("America/Fortaleza", zone(-3.73, -38.52, "Brasil"))
        assertEquals("America/Recife", zone(-8.05, -34.9, "Brasil"))
        assertEquals("America/Sao_Paulo", zone(-23.55, -46.63, "Brazil"))
        // Munique cai em Europe/Busingen, enclave com o mesmo relógio de Berlim: o que importa é a hora
        for (instant in listOf("2026-01-15T12:00:00Z", "2026-07-15T12:00:00Z").map(Instant::parse)) {
            assertEquals(CityClock.momentAt("Europe/Berlin", instant), CityClock.momentAt(zone(48.14, 11.58, "Deutschland"), instant))
        }
        assertEquals("Asia/Tokyo", zone(34.69, 135.5, "日本"))
        assertEquals("Europe/Lisbon", zone(38.7, -9.13, "pais desconhecido"))
        // 31/12/2026 01:00 UTC ainda é quarta em Fortaleza
        assertEquals(Moment(3, 22 * 60), CityClock.momentAt("America/Fortaleza", Instant.parse("2026-12-31T01:00:00Z")))
    }

    @Test fun `dados do lugar`() {
        val bar = place("x", "bar").copy(address = "Avenida Heróis do Acre, 716 - Passaré - Fortaleza", cuisine = "x;regional")
        assertEquals("Passaré", bar.neighborhood)
        assertNull(bar.copy(address = "Rua Thomas Edson, 239 - Fortaleza").neighborhood)
        assertEquals("regional", bar.knownCuisine)
        assertNull(bar.copy(website = "javascript:alert(1)").safeWebsite)
        assertEquals(Distance(350.0, false), readableDistance(0.34))
        assertEquals(Distance(1.0, true), readableDistance(0.98))
        assertEquals(Distance(1.1, true), readableDistance(1.12))
        assertEquals(Distance(12.0, true), readableDistance(12.4))
        assertFalse(Kind.of("qualquer") == Kind.BAR)
    }

    @Test fun `proxima pagina do Pedir continua a anterior`() {
        val places = List(5) { place("b$it", "bar") } + List(3) { place("r$it", "restaurant") } + place("n", "night_club")
        fun ids(count: Int) = Advisor.advise(places, emptySet(), Ask("animado", "amigos", 60), friday21, 1, null, count).picks.map { it.place.id }
        for (count in listOf(3, 4, 6, 7)) assertEquals(ids(9).take(count), ids(count))
    }

    @Test fun `lugar com foto vem antes entre os do mesmo tipo`() {
        val places = List(20) { place("b$it", "bar") } + place("foto", "bar").copy(photoUrl = "https://exemplo.com/a.jpg")
        for (seed in 1L..30L) assertEquals("foto", Deck.at(places, emptySet(), friday21, seed).first().place.id)
    }

    @Test fun `pais de cidade conhecida tem codigo e nome achado em outro idioma`() {
        for (city in KnownCities.all) assertEquals(2, CityClock.countryCode(city.country)?.length)
        assertEquals("DE", CityClock.countryCode("Deutschland"))
        assertEquals(CityClock.countryCode("Japan"), CityClock.countryCode("Japão"))
        val english = { city: City -> if (city.name == "Tóquio") "Tokyo" else city.name }
        assertEquals(listOf("Tóquio"), KnownCities.matching("toky", english).map { it.name })
        val tokyo = KnownCities.all.filter { it.name == "Tóquio" }
        assertEquals(tokyo, KnownCities.merge(tokyo, listOf(City("Tokyo", "", "日本", 35.68, 139.76)), english))
    }
}
