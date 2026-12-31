package com.unbora.core

/** Quem mora procura o que ainda não conhece; quem viaja procura o que só existe ali. */
enum class Audience { LOCAL, VISITOR }

/** Por que este lugar está no feed, quando há algo a dizer. */
enum class Note { REGIONAL, NEW_AREA }

sealed interface FeedItem {
    val key: String

    /** [open] diz até quando fica aberto; nulo quando o lugar não informa horário. */
    data class Spot(val place: Place, val open: OpenPlace?, val note: Note? = null) : FeedItem {
        override val key get() = "l${place.id}"
    }

    data class View(val sight: Sight) : FeedItem {
        override val key get() = "p${sight.name}"
    }

    /** Bairro com lugares abertos em que a pessoa ainda não marcou nenhum. */
    data class Area(val name: String, val places: List<Place>) : FeedItem {
        override val key get() = "b$name"
    }

    data object Moods : FeedItem {
        override val key get() = "humor"
    }
}

/** A ordem do Início. Tudo sai do catálogo: nenhum número ou motivo é inventado. */
object Feed {
    private const val MOODS_AFTER = 3
    private const val AREA_AFTER = 6
    private const val AREA_MIN = 3

    private val LANDMARKS = setOf(Kind.SIGHT, Kind.MUSEUM, Kind.CULTURE, Kind.THEATER, Kind.GALLERY, Kind.BEACH, Kind.PARK)

    fun build(
        audience: Audience,
        places: List<Place>,
        sights: List<Sight>,
        known: List<Place>,
        at: Moment,
        seed: Long,
    ): List<FeedItem> {
        val ids = known.mapTo(HashSet()) { it.id }
        val open = Deck.at(places, ids, at, seed)
        val visited = known.mapNotNullTo(HashSet()) { it.neighborhood }
        // praça "24 horas" está aberta de madrugada, mas ninguém quer essa indicação: fica para o fim
        val ordered = open.sortedBy {
            when {
                !suits(it.place.kind, at) -> 2
                audience == Audience.VISITOR && !ofTheCity(it.place) -> 1
                else -> 0
            }
        }
        val spots = ordered.map { FeedItem.Spot(it.place, it, note(audience, it.place, visited)) } +
            Deck.withoutHours(places, ids, seed).map { FeedItem.Spot(it, null) }

        val views = ArrayDeque(sights.distinctBy { it.name }.map(FeedItem::View))
        val every = if (audience == Audience.VISITOR) 2 else 3
        val area = if (audience == Audience.LOCAL) area(ordered.map { it.place }, visited, seed) else null
        return buildList {
            if (audience == Audience.VISITOR) views.removeFirstOrNull()?.let(::add)
            spots.forEachIndexed { index, spot ->
                add(spot)
                val shown = index + 1
                if (shown == MOODS_AFTER) add(FeedItem.Moods)
                if (shown == AREA_AFTER) area?.let(::add)
                if (shown % every == 1) views.removeFirstOrNull()?.let(::add)
            }
            addAll(views)
        }
    }

    /** Ao ar livre, só com o dia claro ou no começo da noite. */
    fun suits(kind: Kind, at: Moment): Boolean = (kind != Kind.PARK && kind != Kind.BEACH) || at.minute in 5 * 60 until 20 * 60

    private fun ofTheCity(place: Place): Boolean = place.kind in LANDMARKS || isRegional(place)

    /** Só quando é a cozinha principal: lanchonete que também marca "regional" não conta. */
    private fun isRegional(place: Place) =
        place.kind != Kind.FAST_FOOD && place.cuisine?.substringBefore(';')?.trim().equals("regional", true)

    private fun note(audience: Audience, place: Place, visited: Set<String>): Note? {
        val area = place.neighborhood
        return when {
            audience == Audience.VISITOR && isRegional(place) -> Note.REGIONAL
            audience == Audience.LOCAL && visited.isNotEmpty() && area != null && area !in visited -> Note.NEW_AREA
            else -> null
        }
    }

    /** Um bairro por dia, entre os que têm mais de um motivo para ir. */
    private fun area(open: List<Place>, visited: Set<String>, seed: Long): FeedItem.Area? {
        val areas = open.filter { it.neighborhood != null }.groupBy { it.neighborhood!! }
            .filter { (name, found) -> name !in visited && found.size >= AREA_MIN }
            .toSortedMap().toList()
        if (areas.isEmpty()) return null
        val (name, found) = areas[Math.floorMod(seed, areas.size.toLong()).toInt()]
        return FeedItem.Area(name, found)
    }
}
