package com.unbora.app.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.unbora.app.R
import com.unbora.app.data.Kept
import com.unbora.core.Ask
import com.unbora.core.City
import com.unbora.core.CityClock
import com.unbora.core.DAY_MINUTES
import com.unbora.core.Kind
import com.unbora.core.KnownCities
import com.unbora.core.Moment
import com.unbora.core.Note
import com.unbora.core.OpenPlace
import com.unbora.core.OpeningHours
import com.unbora.core.Option
import com.unbora.core.Place
import com.unbora.core.Point
import com.unbora.core.clockLabel
import com.unbora.core.readableDistance
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val LocalWords = staticCompositionLocalOf<Words> { error("sem idioma") }

/**
 * Tudo o que o app diz, no idioma do [context]. Nomes de lugares e endereços ficam como estão no catálogo.
 * Os algarismos são sempre 0 a 9: parte dos textos já os traz escritos, e misturar dois sistemas confunde.
 */
class Words(context: Context) {
    private val resources = context.resources
    private val locale: Locale = resources.configuration.locales[0]
    private val portuguese = locale.language == "pt"

    private val clock: DateTimeFormatter by lazy {
        val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(context)) "Hm" else "hm")
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    private val number by lazy { NumberFormat.getInstance(Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "latn").build()).apply { maximumFractionDigits = 1 } }

    operator fun invoke(@StringRes id: Int, vararg args: Any): String =
        if (args.isEmpty()) resources.getString(id) else resources.getString(id).format(Locale.ROOT, *args)

    fun plural(@PluralsRes id: Int, count: Int): String = resources.getQuantityString(id, count).format(Locale.ROOT, count)

    fun list(vararg parts: String?): String = parts.filterNot { it.isNullOrBlank() }.joinToString(this(R.string.list_separator))

    fun capital(text: String): String = text.replaceFirstChar { it.titlecase(locale) }

    /** Minuto do dia no jeito do idioma: "21h15", "9:15 PM", "21:15". */
    fun time(minute: Int): String =
        if (portuguese) clockLabel(minute) else LocalTime.ofSecondOfDay(Math.floorMod(minute, DAY_MINUTES) * 60L).format(clock)

    /** 0 é domingo. Em português sem o "-feira", como se fala. */
    fun day(day: Int): String =
        DayOfWeek.of(if (day == 0) 7 else day).getDisplayName(TextStyle.FULL, locale).let { if (portuguese) it.removeSuffix("-feira") else it }

    fun distance(km: Double): String =
        readableDistance(km).let { this(if (it.inKm) R.string.kilometres else R.string.metres, number.format(it.amount)) }

    private fun duration(minutes: Int) = if (minutes < 60) this(R.string.minutes, minutes) else this(R.string.hours_short, minutes / 60)

    fun openCount(count: Int): String = if (count == 0) this(R.string.none_open) else plural(R.plurals.open_places, count)

    fun openUntil(open: OpenPlace): String = openUntil(open.closesIn, open.at)

    fun openUntil(closesIn: Int, now: Moment): String =
        if (closesIn == OpeningHours.ALWAYS) this(R.string.open_24) else this(R.string.open_until, time(now.minute + closesIn))

    fun closed(opensIn: Int?, now: Moment): String {
        if (opensIn == null) return this(R.string.closed)
        val then = now + opensIn
        val at = time(then.minute)
        return when ((now.minute + opensIn) / DAY_MINUTES) {
            0 -> this(R.string.closed_opens, at)
            1 -> this(R.string.closed_opens_tomorrow, at)
            else -> this(R.string.closed_opens_day, day(then.day), at)
        }
    }

    fun kind(kind: Kind): String = this(
        when (kind) {
            Kind.RESTAURANT -> R.string.kind_restaurant
            Kind.FAST_FOOD -> R.string.kind_fast_food
            Kind.BAR -> R.string.kind_bar
            Kind.CAFE -> R.string.kind_cafe
            Kind.ICE_CREAM -> R.string.kind_ice_cream
            Kind.NIGHT_CLUB -> R.string.kind_night_club
            Kind.MUSEUM -> R.string.kind_museum
            Kind.CULTURE -> R.string.kind_culture
            Kind.THEATER -> R.string.kind_theater
            Kind.CINEMA -> R.string.kind_cinema
            Kind.GALLERY -> R.string.kind_gallery
            Kind.PARK -> R.string.kind_park
            Kind.BEACH -> R.string.kind_beach
            Kind.SIGHT -> R.string.kind_sight
            Kind.OTHER -> R.string.kind_other
        },
    )

    private fun cuisine(place: Place): String? = CUISINES[place.knownCuisine]?.let { this(it) }

    fun summary(place: Place): String = list(kind(place.kind), cuisine(place), place.neighborhood)

    fun note(note: Note): String = this(when (note) {
        Note.REGIONAL -> R.string.note_regional
        Note.NEW_AREA -> R.string.note_new_area
        Note.LIKED -> R.string.note_liked
    })

    /** Por que o lugar foi indicado. Só cita o que é verdade no catálogo. */
    fun why(open: OpenPlace, ask: Ask, from: Point?): String = listOfNotNull(
        this(WHY[ask.mood] ?: R.string.why_other, kind(open.place.kind)),
        if (open.closesIn == OpeningHours.ALWAYS) this(R.string.why_always)
        else this(R.string.why_closes, time(open.at.minute + open.closesIn), duration(ask.minutes)),
        from?.let { this(R.string.why_distance, distance(open.place.point.kmTo(it))) },
    ).joinToString(this(R.string.sentence_gap))

    /** Em português vale o texto do admin. Nos outros idiomas, a tradução do app; opção nova aparece como veio. */
    fun option(option: Option): Option {
        if (portuguese) return option
        MOODS[option.key]?.let { (label, note, line) -> return option.copy(label = this(label), note = this(note), line = this(line)) }
        COMPANY[option.key]?.let { return option.copy(label = this(it)) }
        val minutes = option.key.toIntOrNull() ?: return option
        return option.copy(label = duration(minutes) + if (option.label.endsWith("+")) "+" else "")
    }

    /** Só as cidades que o app já traz têm nome traduzido; as da busca vêm no nome local. */
    fun name(city: City): String = CITIES[city.name]?.takeIf { city.key in KNOWN }?.let { this(it) } ?: city.name

    fun country(city: City): String {
        if (portuguese) return city.country
        val code = CityClock.countryCode(city.country) ?: return city.country
        return Locale.Builder().setRegion(code).build().getDisplayCountry(locale).ifBlank { city.country }
    }

    fun detail(city: City): String = list(city.region, country(city))

    fun detail(item: Kept): String = list(summary(item.place), name(item.city))

    private companion object {
        val KNOWN = KnownCities.all.mapTo(HashSet()) { it.key }

        val WHY = mapOf(
            "relaxar" to R.string.why_relaxar, "animado" to R.string.why_animado, "rotina" to R.string.why_rotina,
            "encontro" to R.string.why_encontro, "curioso" to R.string.why_curioso, "paz" to R.string.why_paz,
        )
        val MOODS = mapOf(
            "relaxar" to Triple(R.string.mood_relaxar, R.string.mood_relaxar_note, R.string.mood_relaxar_line),
            "animado" to Triple(R.string.mood_animado, R.string.mood_animado_note, R.string.mood_animado_line),
            "rotina" to Triple(R.string.mood_rotina, R.string.mood_rotina_note, R.string.mood_rotina_line),
            "encontro" to Triple(R.string.mood_encontro, R.string.mood_encontro_note, R.string.mood_encontro_line),
            "curioso" to Triple(R.string.mood_curioso, R.string.mood_curioso_note, R.string.mood_curioso_line),
            "paz" to Triple(R.string.mood_paz, R.string.mood_paz_note, R.string.mood_paz_line),
        )
        val COMPANY = mapOf(
            "sozinho" to R.string.company_sozinho, "dois" to R.string.company_dois, "amigos" to R.string.company_amigos,
            "familia" to R.string.company_familia, "pessoas" to R.string.company_pessoas,
        )
        val CITIES = mapOf(
            "Tóquio" to R.string.city_tokyo, "Lisboa" to R.string.city_lisbon, "Porto" to R.string.city_porto, "Cairo" to R.string.city_cairo,
            "Moscou" to R.string.city_moscow, "Cidade do México" to R.string.city_mexico, "Seul" to R.string.city_seoul,
            "Mumbai" to R.string.city_mumbai, "Atenas" to R.string.city_athens, "Nova Iorque" to R.string.city_new_york,
            "Bangkok" to R.string.city_bangkok, "Istambul" to R.string.city_istanbul, "Tel Aviv" to R.string.city_tel_aviv,
            "Pequim" to R.string.city_beijing, "Paris" to R.string.city_paris, "Hanói" to R.string.city_hanoi,
            "Nairóbi" to R.string.city_nairobi, "Berlim" to R.string.city_berlin, "Buenos Aires" to R.string.city_buenos_aires,
            "Kiev" to R.string.city_kyiv, "Londres" to R.string.city_london, "Madri" to R.string.city_madrid,
            "Barcelona" to R.string.city_barcelona, "Roma" to R.string.city_rome, "Montevidéu" to R.string.city_montevideo,
            "Santiago" to R.string.city_santiago,
        )
        val CUISINES = mapOf(
            "regional" to R.string.cuisine_regional, "brazilian" to R.string.cuisine_brazilian, "barbecue" to R.string.cuisine_barbecue,
            "steak_house" to R.string.cuisine_steak_house, "pizza" to R.string.cuisine_pizza, "burger" to R.string.cuisine_burger,
            "italian" to R.string.cuisine_italian, "pasta" to R.string.cuisine_pasta, "japanese" to R.string.cuisine_japanese,
            "sushi" to R.string.cuisine_sushi, "chinese" to R.string.cuisine_chinese, "asian" to R.string.cuisine_asian,
            "korean" to R.string.cuisine_korean, "thai" to R.string.cuisine_thai, "indian" to R.string.cuisine_indian,
            "arab" to R.string.cuisine_arab, "lebanese" to R.string.cuisine_lebanese, "mexican" to R.string.cuisine_mexican,
            "peruvian" to R.string.cuisine_peruvian, "portuguese" to R.string.cuisine_portuguese, "french" to R.string.cuisine_french,
            "spanish" to R.string.cuisine_spanish, "tapas" to R.string.cuisine_tapas, "mediterranean" to R.string.cuisine_mediterranean,
            "seafood" to R.string.cuisine_seafood, "fish" to R.string.cuisine_fish, "chicken" to R.string.cuisine_chicken,
            "sandwich" to R.string.cuisine_sandwich, "vegetarian" to R.string.cuisine_vegetarian, "vegan" to R.string.cuisine_vegan,
            "coffee_shop" to R.string.cuisine_coffee_shop, "ice_cream" to R.string.cuisine_ice_cream, "breakfast" to R.string.cuisine_breakfast,
            "tapioca" to R.string.cuisine_tapioca, "crepe" to R.string.cuisine_crepe, "international" to R.string.cuisine_international,
        )
    }
}
