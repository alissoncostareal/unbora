package com.unbora.core

data class Ask(val mood: String, val company: String, val minutes: Int)

data class Pick(val open: OpenPlace, val why: String)

data class Advice(
    val picks: List<Pick>,
    /** Quando nada serve agora: minutos até o primeiro horário em que algo serve. */
    val nextIn: Int? = null,
)

/** Escolhe no aparelho, com horário e distância reais. O motivo só cita o que é verdade no catálogo. */
object Advisor {
    private val MOODS: Map<String, Map<Kind, Int>> = mapOf(
        "relaxar" to mapOf(Kind.CAFE to 4, Kind.PARK to 4, Kind.BEACH to 4, Kind.ICE_CREAM to 3, Kind.RESTAURANT to 2, Kind.GALLERY to 2, Kind.CINEMA to 2),
        "animado" to mapOf(Kind.BAR to 4, Kind.NIGHT_CLUB to 4, Kind.BEACH to 2, Kind.RESTAURANT to 1),
        "rotina" to mapOf(Kind.CULTURE to 4, Kind.THEATER to 4, Kind.GALLERY to 4, Kind.MUSEUM to 3, Kind.SIGHT to 3, Kind.BAR to 2, Kind.RESTAURANT to 2),
        "encontro" to mapOf(Kind.RESTAURANT to 4, Kind.BAR to 3, Kind.CAFE to 3, Kind.CINEMA to 3, Kind.THEATER to 3, Kind.ICE_CREAM to 2),
        "curioso" to mapOf(Kind.MUSEUM to 4, Kind.GALLERY to 4, Kind.CULTURE to 4, Kind.SIGHT to 4, Kind.RESTAURANT to 2, Kind.CAFE to 2, Kind.BAR to 2),
        "paz" to mapOf(Kind.PARK to 4, Kind.CAFE to 4, Kind.BEACH to 3, Kind.MUSEUM to 3, Kind.GALLERY to 3, Kind.ICE_CREAM to 1),
    )
    private val FOR_WHOM = mapOf(
        "relaxar" to "quem quer desacelerar", "animado" to "quem quer movimento", "rotina" to "quem quer sair do de sempre",
        "encontro" to "um encontro", "curioso" to "quem quer descobrir algo", "paz" to "um tempo só seu",
    )
    private val DEFAULT = Kind.entries.filter { it != Kind.FAST_FOOD && it != Kind.OTHER }.associateWith { 2 }
    private val COMPANY: Map<String, Map<Kind, Int>> = mapOf(
        "sozinho" to mapOf(Kind.CAFE to 1, Kind.MUSEUM to 1, Kind.CINEMA to 1, Kind.NIGHT_CLUB to -1),
        "dois" to mapOf(Kind.RESTAURANT to 1, Kind.CINEMA to 1),
        "amigos" to mapOf(Kind.BAR to 1, Kind.RESTAURANT to 1),
        "familia" to mapOf(Kind.ICE_CREAM to 2, Kind.PARK to 2, Kind.RESTAURANT to 2, Kind.MUSEUM to 1),
        "pessoas" to mapOf(Kind.BAR to 1, Kind.NIGHT_CLUB to 1, Kind.CULTURE to 1),
    )
    private val NOT_FOR_FAMILY = setOf(Kind.BAR, Kind.NIGHT_CLUB)

    fun advise(places: List<Place>, known: Set<String>, ask: Ask, now: Moment, seed: Long, from: Point?, count: Int = 3): Advice {
        val picks = choose(places, known, ask, now, seed, from, count)
        if (picks.isNotEmpty()) return Advice(picks)
        val next = Deck.slots(now).drop(1).firstOrNull { choose(places, known, ask, now + it, seed, from, 1).isNotEmpty() }
        return Advice(emptyList(), next)
    }

    private fun choose(places: List<Place>, known: Set<String>, ask: Ask, at: Moment, seed: Long, from: Point?, count: Int): List<Pick> {
        val moods = MOODS[ask.mood] ?: DEFAULT
        val company = COMPANY[ask.company].orEmpty()
        val ranked = Deck.at(places, known, at, seed)
            .filter { it.closesIn >= ask.minutes && it.place.kind in moods }
            .filterNot { ask.company == "familia" && it.place.kind in NOT_FOR_FAMILY }
            .withIndex()
            // a posição no baralho do dia desempata sem favorecer sempre os mesmos
            .sortedByDescending { (index, open) ->
                val km = from?.let { open.place.point.kmTo(it) } ?: 0.0
                moods.getValue(open.place.kind) + (company[open.place.kind] ?: 0) - km * 0.25 - index * 0.02
            }
            .map { it.value }
        val varied = ranked.distinctBy { it.place.kind }.take(count)
        return (varied + (ranked - varied.toSet())).take(count).map { Pick(it, why(it, ask, from)) }
    }

    private fun why(open: OpenPlace, ask: Ask, from: Point?): String = buildString {
        val kind = open.place.kind.label
        append(FOR_WHOM[ask.mood]?.let { "$kind combina com $it. " } ?: "$kind que você ainda não marcou como conhecido. ")
        append(
            if (open.closesIn == OpeningHours.ALWAYS) "Não fecha, então o tempo é seu."
            else "Fecha às ${clockLabel(open.at.minute + open.closesIn)}, e você tem ${durationLabel(ask.minutes)}.",
        )
        from?.let { append(" Fica a ${distanceLabel(open.place.point.kmTo(it))} de você.") }
    }

    fun durationLabel(minutes: Int): String = if (minutes < 60) "$minutes min" else "${minutes / 60}h"
}
