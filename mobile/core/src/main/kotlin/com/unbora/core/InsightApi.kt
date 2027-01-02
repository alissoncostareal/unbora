package com.unbora.core

import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient

/** O que a pessoa fez no app. Os nomes são os que a API aceita. */
enum class Step { OPEN, KIND, PLACE_VIEW, SOCIAL, WEBSITE, SAVE, UNSAVE, SHARE, DIRECTIONS, VISITED, SPONSORED_VIEW, SPONSORED_CLICK }

@Serializable
data class Trace(val event: String, val placeId: String? = null, val kind: String? = null, val city: String? = null) {
    constructor(step: Step, place: Place) : this(step.name, place.id, place.kind.name, place.city.ifBlank { null })
}

@Serializable
data class ScreenTime(val page: String, val metric: String, val ms: Double)

/** Passos, tempo de tela e o gosto que a API calcula a partir deles. */
class InsightApi(client: OkHttpClient, baseUrl: String) {
    private val http = JsonHttp(client, baseUrl)

    @Serializable private data class Usage(val source: String, val device: String, val items: List<Trace>)
    @Serializable private data class Timings(val source: String, val items: List<ScreenTime>)

    suspend fun usage(device: String, items: List<Trace>, token: String?) = http.tell("api/insights/usage", Usage(SOURCE, device, items), token)

    suspend fun timings(items: List<ScreenTime>) = http.tell("api/insights/timings", Timings(SOURCE, items))

    /** Gosto por tipo de lugar, de 0 a 1. */
    suspend fun taste(token: String): Map<Kind, Double> =
        http.get<Map<String, Double>>(http.url("api/insights/taste"), token).orEmpty()
            .mapNotNull { (name, weight) -> Kind.entries.firstOrNull { it.name == name }?.let { it to weight } }.toMap()

    suspend fun forget(token: String) = http.delete("api/insights/usage", token)

    companion object {
        /** A API recusa envios maiores. */
        const val MAX_ITEMS = 50
        private const val SOURCE = "app"
    }
}
