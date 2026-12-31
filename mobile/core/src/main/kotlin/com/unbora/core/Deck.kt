package com.unbora.core

/** Um lugar pronto para a tela, com o tempo que ainda fica aberto. */
data class OpenPlace(val place: Place, val closesIn: Int, val at: Moment) {
    val label: String
        get() = if (closesIn == OpeningHours.ALWAYS) "Aberto 24 horas" else "Aberto até ${clockLabel(at.minute + closesIn)}"
}

object Deck {
    private const val MIN_OPEN = 30

    /**
     * Lugares abertos em [at] que a pessoa não conhece. A ordem muda com [seed] (um por dia),
     * mas não com a hora: arrastar a régua não embaralha a tela.
     */
    fun at(places: List<Place>, known: Set<String>, at: Moment, seed: Long): List<OpenPlace> {
        val open = places.filter { it.id !in known }.mapNotNull { place ->
            place.hours?.closesIn(at)?.takeIf { it >= MIN_OPEN }?.let { OpenPlace(place, it, at) }
        }.sortedByDescending { weight(it.place, seed) }
        return spread(open)
    }

    /** Lugares sem horário no mapa aberto. Em cidade pequena são a maioria: aparecem à parte, sem dizer que estão abertos. */
    fun withoutHours(places: List<Place>, known: Set<String>, seed: Long): List<Place> =
        places.filter { it.id !in known && it.hours == null }.sortedByDescending { weight(it, seed) }

    /** Quantos lugares o baralho teria em [at]. */
    fun count(places: List<Place>, known: Set<String>, at: Moment): Int =
        places.count { it.id !in known && (it.hours?.closesIn(at) ?: 0) >= MIN_OPEN }

    /** Minutos a partir de agora: agora mesmo e depois cada meia hora cheia, por 12 horas. */
    fun slots(now: Moment): List<Int> {
        val first = 30 - now.minute % 30
        return listOf(0) + List(24) { first + it * 30 }
    }

    private fun weight(place: Place, seed: Long): Double {
        val random = java.util.Random(place.id.hashCode() * 31L + seed).apply { nextDouble() }.nextDouble()
        // rede de lanche raramente é novidade
        val chain = if (place.kind == Kind.FAST_FOOD) 0.7 else 0.0
        // com foto a pessoa decide melhor: esses vêm antes, e os outros continuam depois
        val seen = if (place.photoUrl != null) 1.0 else 0.0
        return random - chain + seen
    }

    /** Evita dois lugares seguidos do mesmo tipo enquanto houver outro. */
    private fun spread(sorted: List<OpenPlace>): List<OpenPlace> {
        val left = sorted.toMutableList()
        val out = ArrayList<OpenPlace>(sorted.size)
        while (left.isNotEmpty()) {
            val last = out.lastOrNull()?.place?.kind
            val index = left.indexOfFirst { it.place.kind != last }.coerceAtLeast(0)
            out += left.removeAt(index)
        }
        return out
    }
}
