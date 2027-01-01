package com.unbora.app.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.unbora.core.City
import com.unbora.core.Place
import com.unbora.core.UnboraApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.io.IOException

/** Lugar guardado inteiro, com a cidade: precisa abrir sem rede e mesmo depois de trocar de cidade. */
@Serializable
data class Kept(val place: Place, val city: City)

data class Choices(
    val city: City? = null,
    val saved: List<Kept> = emptyList(),
    val known: List<Kept> = emptyList(),
    /** Cidades em que a pessoa disse estar de passagem. */
    val visiting: Set<String> = emptySet(),
)

private val Context.preferences by preferencesDataStore(
    name = "escolhas",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class Store(private val context: Context) {
    val choices: Flow<Choices> = context.preferences.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { Choices(it.read(CITY), it.read<List<Kept>>(SAVED).orEmpty(), it.read<List<Kept>>(KNOWN).orEmpty(), it.read<Set<String>>(VISITING).orEmpty()) }
        .distinctUntilChanged()

    /** Apaga cidade, salvos e visitados: a conta foi excluída. */
    suspend fun clear() {
        context.preferences.edit { it.clear() }
    }

    suspend fun setCity(city: City) {
        context.preferences.edit { it[CITY] = json.encodeToString(city) }
    }

    suspend fun setSaved(item: Kept, on: Boolean) = toggle(SAVED, item, on)

    suspend fun setKnown(item: Kept, on: Boolean) = toggle(KNOWN, item, on)

    suspend fun setVisiting(city: City, on: Boolean) {
        context.preferences.edit { values ->
            val all = values.read<Set<String>>(VISITING).orEmpty()
            values[VISITING] = json.encodeToString(if (on) all + city.key else all - city.key)
        }
    }

    private suspend fun toggle(key: Preferences.Key<String>, item: Kept, on: Boolean) {
        context.preferences.edit { values ->
            val rest = values.read<List<Kept>>(key).orEmpty().filter { it.place.id != item.place.id }
            values[key] = json.encodeToString(if (on) listOf(item) + rest else rest)
        }
    }

    private inline fun <reified T> Preferences.read(key: Preferences.Key<String>): T? =
        this[key]?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private companion object {
        val json = UnboraApi.json
        val CITY = stringPreferencesKey("cidade")
        val SAVED = stringPreferencesKey("salvos")
        val VISITING = stringPreferencesKey("de-passagem")
        val KNOWN = stringPreferencesKey("conhecidos")
    }
}
