package com.unbora.core

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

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

    @Test fun `sem foto e erro do servidor`() {
        reply("", 204)
        assertNull(runBlocking { api.photo(city) })
        reply("", 500)
        assertThrows(IOException::class.java) { runBlocking { api.places(city, "") } }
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
