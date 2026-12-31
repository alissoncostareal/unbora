package com.unbora.core

import java.text.Normalizer

/** Busca no aparelho, sem acento nem maiúscula: nome, tipo, cozinha e bairro. */
object PlaceSearch {
    fun find(places: List<Place>, query: String): List<Place> {
        val words = plain(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return places.mapNotNull { place ->
            val name = plain(place.name)
            val all = plain(listOfNotNull(place.name, place.kind.label, place.cuisineLabel, place.neighborhood).joinToString(" "))
            if (words.all { it in all }) place to words.count { it in name } else null
        }.sortedWith(compareByDescending<Pair<Place, Int>> { it.second }.thenBy { it.first.name }).map { it.first }
    }

    private fun plain(text: String) =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
}
