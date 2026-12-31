package com.unbora.core

const val DAY_MINUTES = 1440
private const val WEEK_MINUTES = 7 * DAY_MINUTES

/** Dia da semana (0 = domingo) e minuto do dia, no relógio da cidade. */
data class Moment(val day: Int, val minute: Int) {
    operator fun plus(minutes: Int): Moment {
        val total = Math.floorMod(day * DAY_MINUTES + minute + minutes, WEEK_MINUTES)
        return Moment(total / DAY_MINUTES, total % DAY_MINUTES)
    }
}

/** Intervalo em minutos a partir do início do dia. O fim passa de 1440 quando vira a noite. */
data class Span(val start: Int, val end: Int)

/** Semana de funcionamento. O índice 0 é domingo. */
class OpeningHours private constructor(val week: List<List<Span>>) {

    private fun remainingAt(at: Moment): Int? {
        val today = week[at.day].filter { at.minute >= it.start && at.minute < it.end }.maxOfOrNull { it.end - at.minute }
        val late = at.minute + DAY_MINUTES
        val yesterday = week[(at.day + 6) % 7].filter { late < it.end }.maxOfOrNull { it.end - late }
        return listOfNotNull(today, yesterday).maxOrNull()
    }

    fun isOpen(at: Moment): Boolean = remainingAt(at) != null

    /** Minutos até fechar; [ALWAYS] se nunca fecha; null se está fechado. */
    fun closesIn(at: Moment): Int? {
        var total = remainingAt(at) ?: return null
        while (total < WEEK_MINUTES) total += remainingAt(at + total) ?: return total
        return ALWAYS
    }

    /** Minutos até abrir; 0 se já está aberto; null se não abre. */
    fun opensIn(at: Moment): Int? {
        if (isOpen(at)) return 0
        return (0..7).firstNotNullOfOrNull { ahead ->
            week[(at.day + ahead) % 7]
                .map { ahead * DAY_MINUTES + it.start - at.minute }
                .filter { it > 0 }
                .minOrNull()
        }
    }

    companion object {
        const val ALWAYS = Int.MAX_VALUE
        private val DAYS = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
        private val RULE = Regex(
            """^(?:((?:(?:Mo|Tu|We|Th|Fr|Sa|Su|PH|SH)[-, ]*)+?)\s*)?(off|closed|(?:\d{1,2}:\d{2}\s*-\s*\d{1,2}:\d{2}[,\s]*)+)$""",
        )
        private val TIME = Regex("""(\d{1,2}):(\d{2})\s*-\s*(\d{1,2}):(\d{2})""")

        /** Lê o `opening_hours` comum do OpenStreetMap. O que foge do formato vira null, nunca um palpite. */
        fun parse(value: String?): OpeningHours? {
            val text = value?.trim().orEmpty()
            if (text.isEmpty()) return null
            if (text == "24/7") return OpeningHours(List(7) { listOf(Span(0, DAY_MINUTES)) })
            val week = MutableList(7) { emptyList<Span>() }
            for (rule in text.split(';').map(String::trim).filter(String::isNotEmpty)) {
                val match = RULE.matchEntire(rule) ?: return null
                val on = match.groupValues[1].ifEmpty { null }?.let { days(it) ?: return null } ?: DAYS.indices.toList()
                val spans = TIME.findAll(match.groupValues[2]).map { time ->
                    val (h1, m1, h2, m2) = time.destructured
                    val start = h1.toInt() * 60 + m1.toInt()
                    val end = h2.toInt() * 60 + m2.toInt()
                    Span(start, if (end <= start) end + DAY_MINUTES else end)
                }.toList()
                for (day in on) week[day] = spans
            }
            return OpeningHours(week)
        }

        private fun days(spec: String): List<Int>? {
            val out = mutableListOf<Int>()
            for (part in spec.replace(Regex("\\s+"), "").split(',').filter(String::isNotEmpty)) {
                val ends = part.split('-')
                if (ends[0] == "PH" || ends[0] == "SH") continue
                val from = DAYS.indexOf(ends.first())
                val to = DAYS.indexOf(ends.last())
                if (from < 0 || to < 0) return null
                var day = from
                while (true) {
                    out += day
                    if (day == to) break
                    day = (day + 1) % 7
                }
            }
            return out
        }
    }
}

/** Hora como se escreve no Brasil: 1275 vira "21h15"; 1440 vira "0h". */
fun clockLabel(minute: Int): String {
    val hour = Math.floorMod(minute, DAY_MINUTES) / 60
    val rest = Math.floorMod(minute, 60)
    return if (rest == 0) "${hour}h" else "${hour}h${rest.toString().padStart(2, '0')}"
}
