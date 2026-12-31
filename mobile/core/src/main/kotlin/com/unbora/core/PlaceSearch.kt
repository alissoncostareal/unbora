package com.unbora.core

import java.text.Normalizer

/** Busca no aparelho, sem acento nem maiúscula. [describe] dá o tipo, a cozinha e o bairro no idioma da tela. */
object PlaceSearch {
    fun find(places: List<Place>, query: String, describe: (Place) -> String): List<Place> {
        val words = plain(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return places.mapNotNull { place ->
            val name = plain(place.name)
            val all = plain("${place.name} ${describe(place)}")
            if (words.all { it in all }) place to words.count { it in name } else null
        }.sortedWith(compareByDescending<Pair<Place, Int>> { it.second }.thenBy { it.first.name }).map { it.first }
    }

    private fun plain(text: String) =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
}
