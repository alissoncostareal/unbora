package com.unbora.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync
import java.io.IOException

@Serializable
data class CityPhoto(val image: String, val credit: String = "", val page: String = "") {
    /** A Wikipedia manda até 3840 px; 1280 basta para a tela e economiza dados. */
    val phoneImage: String
        get() = if ("wikimedia.org" in image) image.replace(Regex("/(1920|2560|3840)px-"), "/1280px-") else image
}

/** Ponto conhecido da cidade, com foto real da Wikipedia e o autor. */
@Serializable
data class Sight(
    val name: String,
    val image: String,
    val credit: String = "",
    val page: String = "",
) {
    val title: String get() = name.replace(Regex(""" \(.*\)$"""), "")
    val phoneImage: String get() = image.replace(Regex("/(1280|1920|2560|3840)px-"), "/960px-")
}

@Serializable
data class Option(
    val key: String,
    val label: String,
    val note: String = "",
    val line: String = "",
    val active: Boolean = true,
)

@Serializable
data class Guide(val moods: List<Option>, val company: List<Option>, val durations: List<Option>) {
    fun usable(): Guide? = Guide(
        moods.filter { it.active && it.label.isNotBlank() },
        company.filter { it.active && it.label.isNotBlank() },
        durations.filter { it.active && (it.key.toIntOrNull() ?: 0) > 0 },
    ).takeIf { it.moods.isNotEmpty() && it.company.isNotEmpty() && it.durations.isNotEmpty() }

    companion object {
        val Default = Guide(
            moods = listOf(
                Option("relaxar", "Relaxar", "Pausas lentas, sombra, café.", "Seu momento pede algo mais tranquilo."),
                Option("animado", "Animado", "Vozes altas, som, balcão vivo.", "Seu momento pede algo mais leve."),
                Option("rotina", "Sair da rotina", "Conceitos fora do padrão.", "Seu momento pede uma quebra de rotina."),
                Option("encontro", "Encontro", "Lugar para conversar.", "Seu momento pede um encontro."),
                Option("curioso", "Curioso", "Galerias, museus, cardápios autorais.", "Seu momento pede algo que você ainda não conhece."),
                Option("paz", "Em paz", "Pouca gente, silêncio.", "Seu momento pede um tempo só seu."),
            ),
            company = listOf(
                Option("sozinho", "Sozinho"), Option("dois", "A dois"), Option("amigos", "Com amigos"),
                Option("familia", "Com família"), Option("pessoas", "Conhecendo pessoas"),
            ),
            durations = listOf(Option("30", "30 min"), Option("60", "1h"), Option("120", "2h"), Option("180", "3h+")),
        )
    }
}

private fun hasOtherScript(text: String): Boolean =
    text.codePoints().anyMatch { Character.isLetter(it) && Character.UnicodeScript.of(it) != Character.UnicodeScript.LATIN && Character.UnicodeScript.of(it) != Character.UnicodeScript.COMMON }

/** O Google exige o autor, o nome "Google Maps" e o endereço da foto original. */
@Serializable
data class GooglePhoto(val url: String, val credit: String, val page: String? = null)

class UnboraApi(
    private val client: OkHttpClient,
    baseUrl: String,
    photonUrl: String = "https://photon.komoot.io",
) {
    private val base = baseUrl.toHttpUrl()
    private val photon = photonUrl.toHttpUrl()

    @Serializable
    private data class Suggestion(
        val city: String = "",
        val region: String? = null,
        val country: String? = null,
        val latitude: Double? = null,
        val longitude: Double? = null,
    ) {
        fun toCity(): City? =
            if (city.isBlank() || latitude == null || longitude == null) null
            else City(city, region.orEmpty(), country.orEmpty(), latitude, longitude)
    }

    @Serializable private data class Photon(val features: List<Feature> = emptyList())
    @Serializable private data class Feature(val properties: Properties = Properties(), val geometry: Geometry = Geometry())
    @Serializable private data class Properties(
        @SerialName("osm_type") val type: String = "", @SerialName("osm_id") val id: Long = 0,
        val name: String = "", val state: String = "", val country: String = "",
    ) {
        /** Escrito em letras que quem digitou em letras latinas pode não ler. */
        val otherScript get() = hasOtherScript("$name $state $country")
    }
    @Serializable private data class Geometry(val coordinates: List<Double> = emptyList())

    /**
     * Photon direto do aparelho, como no site: ele recusa o endereço do servidor. Se falhar ou passar de
     * [headStartMs], a API entra junto e vale a primeira resposta com cidades.
     */
    suspend fun suggest(query: String, headStartMs: Long = 1_500): List<City> {
        var failure: IOException? = null
        val found = channelFlow {
            val direct = launch {
                try {
                    send(photonCities(query))
                } catch (_: IOException) {
                } catch (_: IllegalArgumentException) {
                }
            }
            withTimeoutOrNull(headStartMs) { direct.join() }
            try {
                send(get<List<Suggestion>>(url("locations/suggest", "q" to query)).orEmpty().mapNotNull { it.toCity() })
            } catch (e: IOException) {
                failure = e
            }
        }.firstOrNull { it.isNotEmpty() }
        return found ?: failure?.let { throw it } ?: emptyList()
    }

    private suspend fun photonCities(query: String): List<City> {
        val local = photonFeatures(query)
        // o mapa dá o nome local ("თბილისი"): quem digitou em letras latinas recebe o nome em inglês
        val english = if (hasOtherScript(query) || local.none { it.properties.otherScript }) emptyMap()
        else try {
            photonFeatures(query, "en").associateBy { it.properties.type to it.properties.id }
        } catch (_: IOException) {
            emptyMap()
        }
        return local.map { if (it.properties.otherScript) english[it.properties.type to it.properties.id] ?: it else it }.mapNotNull { feature ->
            // GeoJSON vem como [longitude, latitude]
            val (lng, lat) = feature.geometry.coordinates.takeIf { it.size >= 2 } ?: return@mapNotNull null
            feature.properties.takeIf { it.name.isNotBlank() }?.let { City(it.name, it.state, it.country, lat, lng) }
        }.distinctBy { Triple(it.name, it.region, it.country) }.take(8)
    }

    private suspend fun photonFeatures(query: String, lang: String? = null): List<Feature> {
        val url = photon.newBuilder().addPathSegments("api/")
            .addQueryParameter("q", query).addQueryParameter("layer", "city").addQueryParameter("limit", "12")
            .apply { if (lang != null) addQueryParameter("lang", lang) }.build()
        return get<Photon>(url)?.features.orEmpty()
    }

    suspend fun here(point: Point): City? =
        get<Suggestion>(url("locations/here", "lat" to point.lat.toString(), "lng" to point.lng.toString()))?.toCity()

    suspend fun places(city: City, query: String): List<Place> =
        get<List<Place>>(url("locations/places", *where(city), "q" to query)).orEmpty()

    suspend fun photo(city: City): CityPhoto? =
        get(url("locations/photo", *where(city), "region" to city.region))

    /** Foto do Google Maps para um lugar sem foto própria. Cada uma conta no limite do mês: só na página do lugar. */
    suspend fun googlePhoto(placeId: String): GooglePhoto? =
        get<GooglePhoto>(url("locations/places/$placeId/photo/google"))?.takeIf { it.url.startsWith("https://") }

    suspend fun sights(city: City): List<Sight> =
        get<List<Sight>>(url("locations/sights", "lat" to city.latitude.toString(), "lng" to city.longitude.toString())).orEmpty()

    suspend fun guide(): Guide? = get<Guide>(url("guide"))?.usable()

    private fun where(city: City) = arrayOf(
        "city" to city.name, "country" to city.country,
        "lat" to city.latitude.toString(), "lng" to city.longitude.toString(),
    )

    private fun url(path: String, vararg query: Pair<String, String>): HttpUrl =
        base.newBuilder().addPathSegments(path)
            .apply { query.forEach { (key, value) -> if (value.isNotBlank()) addQueryParameter(key, value) } }
            .build()

    /** null quando a API responde que não há nada (204 ou 404). */
    private suspend inline fun <reified T> get(url: HttpUrl): T? = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).executeAsync().use { response ->
            if (response.code == 204 || response.code == 404) return@use null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            json.decodeFromString<T>(response.body.string())
        }
    }

    companion object {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    }
}
