package com.unbora.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync
import java.io.IOException

/** A API respondeu, mas recusou o pedido. */
class Refused(val code: Int) : IOException("HTTP $code")

/** Pedidos à API do Unbora: monta o endereço, leva o token e lê a resposta. */
internal class JsonHttp(private val client: OkHttpClient, baseUrl: String) {
    private val base = baseUrl.toHttpUrl()

    fun url(path: String, vararg query: Pair<String, String>): HttpUrl =
        base.newBuilder().addPathSegments(path)
            .apply { query.forEach { (key, value) -> if (value.isNotBlank()) addQueryParameter(key, value) } }
            .build()

    /** null quando a API responde que não há nada (204 ou 404). */
    suspend inline fun <reified T> get(url: HttpUrl, token: String? = null): T? =
        call(Request.Builder().url(url), token, emptyIs = setOf(204, 404))?.let { json.decodeFromString<T>(it) }

    suspend inline fun <reified B, reified T> post(path: String, body: B, token: String? = null): T? =
        send(path, json.encodeToString(body), token)?.let { json.decodeFromString<T>(it) }

    /** Envia sem esperar conteúdo de volta. */
    suspend inline fun <reified B> tell(path: String, body: B, token: String? = null) {
        send(path, json.encodeToString(body), token)
    }

    suspend fun delete(path: String, token: String) {
        call(Request.Builder().url(url(path)).delete(), token)
    }

    suspend fun send(path: String, body: String, token: String?): String? =
        call(Request.Builder().url(url(path)).post(body.toRequestBody(JSON)), token)

    suspend fun call(request: Request.Builder, token: String?, emptyIs: Set<Int> = setOf(204)): String? = withContext(Dispatchers.IO) {
        if (token != null) request.header("Authorization", "Bearer $token")
        client.newCall(request.build()).executeAsync().use { response ->
            when {
                response.code in emptyIs -> null
                !response.isSuccessful -> throw Refused(response.code)
                else -> response.body.string()
            }
        }
    }

    companion object {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        private val JSON = "application/json".toMediaType()
    }
}
