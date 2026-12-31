package com.unbora.core

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

fun fold(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase(Locale.ROOT).trim()

/** Descobre o fuso da cidade: "aberto agora" vale no relógio dela, não no do aparelho. */
object CityClock {
    private class Zone(val country: String, val point: Point, val id: String)

    // zone.tab do tzdb (domínio público): país, coordenada e fuso
    private val zones: List<Zone> by lazy {
        CityClock::class.java.getResourceAsStream("/com/unbora/core/zone.tab")!!.bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() && !it.startsWith("#") }
                .map { it.split('\t') }
                .map { Zone(it[0], coordinates(it[1]), it[2]) }
                .toList()
        }
    }

    // o país chega no idioma local ("Deutschland"), em português ou em inglês
    private val countries: Map<String, String> by lazy {
        buildMap {
            for (locale in Locale.getAvailableLocales()) {
                if (locale.country.length == 2) putIfAbsent(fold(locale.getDisplayCountry(locale)), locale.country)
            }
            for (code in Locale.getISOCountries()) {
                val country = Locale.Builder().setRegion(code).build()
                putIfAbsent(fold(country.getDisplayCountry(Locale.ENGLISH)), code)
                putIfAbsent(fold(country.getDisplayCountry(Locale.forLanguageTag("pt-BR"))), code)
            }
        }
    }

    /** Fuso cuja cidade de referência é a mais próxima, dentro do mesmo país quando ele é reconhecido. */
    fun zoneFor(point: Point, country: String): String {
        val code = countries[fold(country)]
        val candidates = zones.filter { it.country == code }.ifEmpty { zones }
        return candidates.minBy { it.point.kmTo(point) }.id
    }

    fun momentAt(zone: String, instant: Instant): Moment {
        val id = runCatching { ZoneId.of(zone) }.getOrDefault(ZoneId.systemDefault())
        val local = instant.atZone(id)
        return Moment(local.dayOfWeek.value % 7, local.hour * 60 + local.minute)
    }

    private fun coordinates(value: String): Point {
        val split = value.indexOfAny(charArrayOf('+', '-'), 1)
        return Point(degrees(value.substring(0, split), 2), degrees(value.substring(split), 3))
    }

    private fun degrees(value: String, digits: Int): Double {
        val number = value.drop(1)
        val minutes = number.drop(digits).take(2).toDouble() / 60
        return (number.take(digits).toDouble() + minutes) * if (value.startsWith('-')) -1 else 1
    }
}
