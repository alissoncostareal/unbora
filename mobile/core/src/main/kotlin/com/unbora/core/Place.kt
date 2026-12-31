package com.unbora.core

import kotlinx.serialization.Serializable
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class Kind(val label: String, val question: String) {
    RESTAURANT("Restaurante", "Onde comer sem repetir a mesa?"),
    FAST_FOOD("Lanches", "E um lanche em outro balcão?"),
    BAR("Bar", "Em que bar você nunca entrou?"),
    CAFE("Café", "Onde tomar um café diferente?"),
    ICE_CREAM("Sorveteria", "Onde tomar um sorvete hoje?"),
    NIGHT_CLUB("Balada", "Onde dançar em uma pista nova?"),
    MUSEUM("Museu", "Que museu você ainda não viu?"),
    CULTURE("Centro cultural", "Onde ver cultura de perto?"),
    THEATER("Teatro", "E se hoje fosse teatro?"),
    CINEMA("Cinema", "Em que outra sala ver um filme?"),
    GALLERY("Galeria", "Onde ver arte hoje?"),
    PARK("Parque", "Onde respirar um pouco?"),
    BEACH("Praia", "Em que praia pisar hoje?"),
    SIGHT("Ponto turístico", "O que você ainda não viu aqui?"),
    OTHER("Lugar", "Onde você ainda não foi?"),
    ;

    companion object {
        fun of(type: String): Kind = when (type) {
            "restaurant", "food_court" -> RESTAURANT
            "fast_food_restaurant", "fast_food" -> FAST_FOOD
            "bar", "pub", "biergarten" -> BAR
            "cafe", "bakery" -> CAFE
            "ice_cream_shop", "ice_cream" -> ICE_CREAM
            "night_club", "nightclub" -> NIGHT_CLUB
            "museum" -> MUSEUM
            "cultural_center", "arts_centre" -> CULTURE
            "performing_arts_theater", "theatre" -> THEATER
            "movie_theater", "cinema" -> CINEMA
            "art_gallery", "gallery" -> GALLERY
            "park" -> PARK
            "beach" -> BEACH
            "tourist_attraction" -> SIGHT
            else -> OTHER
        }
    }
}

@Serializable
data class Point(val lat: Double, val lng: Double) {
    fun kmTo(other: Point): Double {
        val dLat = Math.toRadians(other.lat - lat)
        val dLng = Math.toRadians(other.lng - lng)
        val a = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) * sin(dLng / 2).let { it * it }
        return 2 * 6371 * asin(sqrt(a))
    }
}

@Serializable
data class Place(
    val id: String,
    val name: String,
    val type: String = "",
    val city: String = "",
    val cuisine: String? = null,
    val address: String? = null,
    val latitude: Double,
    val longitude: Double,
    val openingHours: String? = null,
    val website: String? = null,
    /** Preenchido quando a API já achou uma foto no site do lugar. */
    val photoUrl: String? = null,
) {
    val kind: Kind get() = Kind.of(type)
    val point: Point get() = Point(latitude, longitude)
    val hours: OpeningHours? by lazy { OpeningHours.parse(openingHours) }

    /** Endereços do catálogo vêm como "Rua, número - Bairro - Cidade". */
    val neighborhood: String?
        get() = address?.split(" - ")?.map(String::trim)?.takeIf { it.size >= 3 }?.let { it[it.size - 2] }?.ifEmpty { null }

    /** Só cozinhas com tradução conhecida; o resto não aparece cru na tela. */
    val cuisineLabel: String?
        get() = cuisine?.split(';')?.firstNotNullOfOrNull { CUISINES[it.trim().lowercase()] }

    /** Só http e https: o campo é texto livre de um mapa aberto. */
    val safeWebsite: String?
        get() = website?.trim()?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }

    companion object {
        private val CUISINES = mapOf(
            "regional" to "cozinha regional", "brazilian" to "cozinha brasileira", "barbecue" to "churrasco",
            "steak_house" to "carnes", "pizza" to "pizza", "burger" to "hambúrguer", "italian" to "cozinha italiana",
            "pasta" to "massas", "japanese" to "cozinha japonesa", "sushi" to "sushi", "chinese" to "cozinha chinesa",
            "asian" to "cozinha asiática", "korean" to "cozinha coreana", "thai" to "cozinha tailandesa",
            "indian" to "cozinha indiana", "arab" to "cozinha árabe", "lebanese" to "cozinha libanesa",
            "mexican" to "cozinha mexicana", "peruvian" to "cozinha peruana", "portuguese" to "cozinha portuguesa",
            "french" to "cozinha francesa", "spanish" to "cozinha espanhola", "tapas" to "tapas",
            "mediterranean" to "cozinha mediterrânea", "seafood" to "frutos do mar", "fish" to "peixes",
            "chicken" to "frango", "sandwich" to "sanduíches", "vegetarian" to "comida vegetariana",
            "vegan" to "comida vegana", "coffee_shop" to "cafés", "ice_cream" to "sorvetes", "breakfast" to "café da manhã",
            "tapioca" to "tapioca", "crepe" to "crepes", "international" to "cozinha internacional",
        )
    }
}

@Serializable
data class City(
    val name: String,
    val region: String = "",
    val country: String = "",
    val latitude: Double,
    val longitude: Double,
    /** Fuso da cidade; vazio até [CityClock.zoneFor] responder. */
    val zone: String = "",
) {
    val point: Point get() = Point(latitude, longitude)
    val detail: String get() = listOf(region, country).filter { it.isNotBlank() }.joinToString(", ")
    val key: String get() = "%.2f_%.2f".format(java.util.Locale.ROOT, latitude, longitude)
}

fun distanceLabel(km: Double): String = when {
    km < 0.975 -> "${((km * 1000 / 50).roundToInt() * 50).coerceAtLeast(50)} m"
    km < 10 -> "${((km * 10).roundToInt() / 10.0).toString().replace('.', ',').removeSuffix(",0")} km"
    else -> "${km.roundToInt()} km"
}
