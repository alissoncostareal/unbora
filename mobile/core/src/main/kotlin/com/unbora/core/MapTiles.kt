package com.unbora.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync
import java.io.IOException

/** Mapa do mundo do OpenFreeMap: aberto, sem chave e sem cobrança. Pede o crédito [CREDIT]. */
class MapTiles(private val client: OkHttpClient, private val source: String = "https://tiles.openfreemap.org/planet") {
    @Serializable
    private data class Source(val tiles: List<String> = emptyList())

    private val opening = Mutex()
    private var template: String? = null
    private val recent = object : LinkedHashMap<TileId, List<MapShape>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<TileId, List<MapShape>>) = size > KEPT
    }

    /** null quando não há rede ou o quadro não existe. */
    suspend fun tile(id: TileId): List<MapShape>? = withContext(Dispatchers.IO) {
        val key = TileId(MapTile.column(id.x), id.y)
        synchronized(recent) { recent[key] }?.let { return@withContext it }
        try {
            val url = template().replace("{z}", "${MapTile.ZOOM}").replace("{x}", "${key.x}").replace("{y}", "${key.y}")
            MapTile.parse(get(url)).also { synchronized(recent) { recent[key] = it } }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            // resposta que não é um quadro de mapa
            null
        }
    }

    // o endereço muda a cada atualização do mapa
    private suspend fun template(): String = opening.withLock {
        template ?: UnboraApi.json.decodeFromString<Source>(get(source).decodeToString()).tiles.firstOrNull()
            ?.also { template = it } ?: throw IOException("mapa sem endereço")
    }

    private suspend fun get(url: String): ByteArray =
        client.newCall(Request.Builder().url(url).build()).executeAsync().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.bytes()
        }

    companion object {
        const val CREDIT = "Mapa: OpenFreeMap, © OpenMapTiles, dados do OpenStreetMap e Overture Maps"
        private const val KEPT = 12
    }
}
