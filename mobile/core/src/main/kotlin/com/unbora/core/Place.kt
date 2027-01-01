package com.unbora.core

import kotlinx.serialization.Serializable
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class Kind {
    RESTAURANT,
    FAST_FOOD,
    BAR,
    CAFE,
    ICE_CREAM,
    NIGHT_CLUB,
    MUSEUM,
    CULTURE,
    THEATER,
    CINEMA,
    GALLERY,
    PARK,
    BEACH,
    SIGHT,
    OTHER,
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
    /** Preenchido quando a API já achou uma foto do lugar. */
    val photoUrl: String? = null,
    /** Autor e licença, quando a foto é da Wikimedia; nulo quando veio do site do lugar. */
    val photoCredit: String? = null,
    val photoPage: String? = null,
    /** Página no Instagram ou no Facebook, onde o lugar publica as próprias fotos. */
    val social: String? = null,
) {
    val kind: Kind get() = Kind.of(type)
    val point: Point get() = Point(latitude, longitude)
    val hours: OpeningHours? by lazy { OpeningHours.parse(openingHours) }

    /** Endereços do catálogo vêm como "Rua, número - Bairro - Cidade". */
    val neighborhood: String?
        get() = address?.split(" - ")?.map(String::trim)?.takeIf { it.size >= 3 }?.let { it[it.size - 2] }?.ifEmpty { null }

    /** Só cozinhas que o app sabe dizer; o resto não aparece cru na tela. */
    val knownCuisine: String?
        get() = cuisine?.split(';')?.map { it.trim().lowercase() }?.firstOrNull { it in CUISINES }

    /** Só http e https: o campo é texto livre de um mapa aberto. */
    val safeWebsite: String?
        get() = website?.trim()?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }

    /** Nome da rede e endereço, só quando é mesmo uma das duas. */
    val photosElsewhere: Pair<String, String>?
        get() = social?.let { link ->
            SOCIAL.matchEntire(link)?.let { (if (it.groupValues[1].equals("instagram", true)) "Instagram" else "Facebook") to link }
        }

    companion object {
        private val SOCIAL = Regex("https://(?:[a-z-]+\\.)?(instagram|facebook)\\.com/.+", RegexOption.IGNORE_CASE)
        val CUISINES = setOf(
            "regional", "brazilian", "barbecue", "steak_house", "pizza", "burger", "italian", "pasta", "japanese", "sushi", "chinese",
            "asian", "korean", "thai", "indian", "arab", "lebanese", "mexican", "peruvian", "portuguese", "french", "spanish", "tapas",
            "mediterranean", "seafood", "fish", "chicken", "sandwich", "vegetarian", "vegan", "coffee_shop", "ice_cream", "breakfast",
            "tapioca", "crepe", "international",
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
    val key: String get() = "%.2f_%.2f".format(java.util.Locale.ROOT, latitude, longitude)
}

/** Distância já arredondada para ler: de 50 em 50 metros, depois com uma casa, depois inteira. */
data class Distance(val amount: Double, val inKm: Boolean)

fun readableDistance(km: Double): Distance = when {
    km < 0.975 -> Distance(((km * 1000 / 50).roundToInt() * 50).coerceAtLeast(50).toDouble(), false)
    km < 10 -> Distance((km * 10).roundToInt() / 10.0, true)
    else -> Distance(km.roundToInt().toDouble(), true)
}
