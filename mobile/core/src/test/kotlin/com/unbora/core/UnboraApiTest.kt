package com.unbora.core

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class UnboraApiTest {
    private val server = MockWebServer()
    private val city = City("Fortaleza", "Ceará", "Brasil", -3.73, -38.52)
    private lateinit var api: UnboraApi

    @Before fun start() {
        server.start()
        val url = server.url("/").toString()
        api = UnboraApi(OkHttpClient(), url, url)
    }

    @After fun stop() = server.close()

    private fun reply(body: String, code: Int = 200) = server.enqueue(MockResponse.Builder().code(code).body(body).build())

    @Test fun `le lugares e manda a coordenada`() = runBlocking {
        reply("""[{"id":"osm-1","city":"Fortaleza","name":"Buteco","type":"bar","cuisine":null,"latitude":-3.8,"longitude":-38.5,"openingHours":"24/7","novo":1}]""")
        assertEquals("Buteco", api.places(city, "bar").single().name)
        val url = server.takeRequest().url
        assertEquals("/locations/places", url.encodedPath)
        assertEquals("-3.73", url.queryParameter("lat"))
        assertEquals("bar", url.queryParameter("q"))
    }

    @Test fun `busca de cidade cai para a API quando o Photon falha`() = runBlocking {
        reply("", 403)
        reply("""[{"city":"Lisboa","region":"","country":"Portugal","latitude":38.7,"longitude":-9.1},{"city":"Sem ponto","latitude":null}]""")
        assertEquals(listOf("Lisboa"), api.suggest("lisb").map { it.name })
    }

    @Test fun `Photon vem com longitude antes`() = runBlocking {
        reply("""{"features":[{"properties":{"name":"Lisboa","country":"Portugal"},"geometry":{"coordinates":[-9.1,38.7]}}]}""")
        assertEquals(38.7, api.suggest("lisb").single().latitude, 0.0)
    }

    @Test fun `nome em outra escrita vem em ingles para quem digita em letras latinas`() = runBlocking {
        fun feature(id: Int, name: String) = """{"properties":{"osm_type":"R","osm_id":$id,"name":"$name"},"geometry":{"coordinates":[44.8,41.7]}}"""
        reply("""{"features":[${feature(1, "თბილისი")},${feature(2, "Lisboa")}]}""")
        reply("""{"features":[${feature(2, "Lisbon")},${feature(1, "Tbilisi")}]}""")
        assertEquals(listOf("Tbilisi", "Lisboa"), api.suggest("tbi").map { it.name })
        server.takeRequest()
        assertEquals("en", server.takeRequest().url.queryParameter("lang"))
        reply("""{"features":[${feature(3, "東京都")}]}""")
        assertEquals(listOf("東京都"), api.suggest("東京").map { it.name })
    }

    @Test fun `Photon lento nao segura a sugestao da API`() = runBlocking {
        val slow = MockWebServer()
        slow.start()
        slow.enqueue(MockResponse.Builder().headersDelay(5, TimeUnit.SECONDS).body("{}").build())
        val url = server.url("/").toString()
        reply("""[{"city":"Lisboa","latitude":38.7,"longitude":-9.1}]""")
        val started = System.nanoTime()
        assertEquals("Lisboa", UnboraApi(OkHttpClient(), url, slow.url("/").toString()).suggest("lisb", headStartMs = 100).single().name)
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) < 3_000)
        slow.close()
    }

    @Test fun `as duas buscas fora do ar viram erro`() {
        reply("", 500)
        reply("", 500)
        assertThrows(IOException::class.java) { runBlocking { api.suggest("lisb") } }
    }

    @Test fun `cidades conhecidas aparecem sem rede e sem acento`() {
        assertEquals(listOf("São Paulo"), KnownCities.matching("sao pa").map { it.name })
        assertEquals(listOf("Rio de Janeiro"), KnownCities.matching("janei").map { it.name })
        val far = City("São Paulo", "", "Outro", 10.0, 10.0)
        val same = City("Sao Paulo", "", "Brazil", -23.6, -46.6)
        assertEquals(2, KnownCities.merge(KnownCities.matching("sao pa"), listOf(same, far)).size)
    }

    @Test fun `ponto da cidade vem com foto menor e nome limpo`() = runBlocking {
        reply("""[{"name":"Palácio do Bispo (Fortaleza)","description":"x","image":"https://thumb.wikimedia.org/a/1920px-P.JPG","credit":"Porto Neto","page":"https://p","km":0.7}]""")
        val sight = api.sights(city).single()
        assertEquals("Palácio do Bispo", sight.title)
        assertEquals("https://thumb.wikimedia.org/a/960px-P.JPG", sight.phoneImage)
    }

    @Test fun `sem foto e erro do servidor`() {
        reply("", 204)
        assertNull(runBlocking { api.photo(city) })
        reply("", 500)
        assertThrows(IOException::class.java) { runBlocking { api.places(city, "") } }
    }

    @Test fun `link de fotos so do Instagram ou do Facebook`() {
        fun place(social: String?) = Place("1", "Bar", latitude = 0.0, longitude = 0.0, social = social)
        assertEquals("Instagram", place("https://www.instagram.com/bar").photosElsewhere?.first)
        assertEquals("Facebook", place("https://www.facebook.com/123").photosElsewhere?.first)
        assertNull(place("https://instagram.com.golpe.com/bar").photosElsewhere)
        assertNull(place(null).photosElsewhere)
    }

    @Test fun `guia vazio nao substitui o padrao`() = runBlocking {
        reply("""{"moods":[],"company":[],"durations":[],"budget":{}}""")
        assertNull(api.guide())
    }

    @Test fun `foto grande vira tamanho de telefone`() = assertEquals(
        "https://thumb.wikimedia.org/a/1280px-Lisbon.jpg",
        CityPhoto("https://thumb.wikimedia.org/a/3840px-Lisbon.jpg").phoneImage,
    )
}
