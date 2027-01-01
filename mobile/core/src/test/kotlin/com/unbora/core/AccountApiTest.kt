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

class AccountApiTest {
    private val server = MockWebServer()
    private val session = Session("u1", "velho", "Ana", "ana@exemplo.com")
    private lateinit var account: AccountApi
    private lateinit var insight: InsightApi

    @Before fun start() {
        server.start()
        account = AccountApi(OkHttpClient(), server.url("/").toString())
        insight = InsightApi(OkHttpClient(), server.url("/").toString())
    }

    @After fun stop() = server.close()

    private fun reply(body: String, code: Int = 200) = server.enqueue(MockResponse.Builder().code(code).body(body).build())

    @Test fun `cadastra e guarda o token`() = runBlocking {
        reply("""{"id":"u1","name":"Ana","email":"ana@exemplo.com","isGuest":false,"role":"user","token":"abc"}""")
        assertEquals("abc", account.register(" Ana ", "ana@exemplo.com ", "segredo").token)
        val sent = server.takeRequest()
        assertEquals("/users/register", sent.url.encodedPath)
        assertEquals("""{"name":"Ana","email":"ana@exemplo.com","password":"segredo","platform":"android"}""", sent.body?.utf8())
    }

    @Test fun `recusa traz o codigo`() {
        reply("""{"message":"E-mail ou senha inválidos."}""", 401)
        assertEquals(401, assertThrows(Refused::class.java) { runBlocking { account.login("a@b.co", "errada") } }.code)
    }

    @Test fun `renova o token e percebe conta que virou convidado`() = runBlocking {
        reply("""{"id":"u1","name":"Ana","isGuest":false,"token":"novo"}""")
        assertEquals("novo", account.renew(session)?.token)
        assertEquals("Bearer velho", server.takeRequest().headers["Authorization"])
        reply("""{"id":"u1","name":"Ana","isGuest":true,"token":"x"}""")
        assertNull(account.renew(session))
    }

    @Test fun `gosto ignora tipo desconhecido`() = runBlocking {
        reply("""{"BAR":1.0,"NOVO":0.4}""")
        assertEquals(mapOf(Kind.BAR to 1.0), insight.taste("abc"))
    }

    @Test fun `passo vai com lugar, tipo e cidade`() = runBlocking {
        reply("", 204)
        insight.usage("0123456789abcdef", listOf(Trace(Step.SAVE, Place("osm-1", "Buteco", "bar", "Fortaleza", latitude = 0.0, longitude = 0.0))), null)
        val sent = server.takeRequest()
        assertNull(sent.headers["Authorization"])
        assertTrue(sent.body!!.utf8().contains(""""items":[{"event":"SAVE","placeId":"osm-1","kind":"BAR","city":"Fortaleza"}]"""))
    }
}
