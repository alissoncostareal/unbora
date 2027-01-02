package com.unbora.app.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.unbora.core.Kind
import com.unbora.core.Session
import com.unbora.core.UnboraApi
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Member(val session: Session? = null, val taste: Map<Kind, Double> = emptyMap())

// fora do backup do Android: o token não deve ir para outro aparelho
private val Context.member by preferencesDataStore(name = "conta", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

/** Quem está usando o app neste celular, e o gosto que a API devolveu da última vez. */
class SessionStore(private val context: Context) {
    val member: Flow<Member> = context.member.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { Member(read<Session>(it[SESSION]), read<Map<Kind, Double>>(it[TASTE]).orEmpty()) }
        .distinctUntilChanged()

    suspend fun session(): Session? = member.first().session

    suspend fun enter(session: Session) {
        context.member.edit { it[SESSION] = json.encodeToString(session) }
    }

    suspend fun setTaste(taste: Map<Kind, Double>) {
        context.member.edit { it[TASTE] = json.encodeToString(taste) }
    }

    suspend fun leave() {
        context.member.edit {
            it.remove(SESSION)
            it.remove(TASTE)
        }
    }

    /** Número sorteado que conta aparelhos, sem dizer de quem é. */
    suspend fun device(): String =
        context.member.edit { if (it[DEVICE] == null) it[DEVICE] = UUID.randomUUID().toString() }[DEVICE]!!

    private inline fun <reified T> read(text: String?): T? = text?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private companion object {
        val json = UnboraApi.json
        val SESSION = stringPreferencesKey("sessao")
        val TASTE = stringPreferencesKey("gosto")
        val DEVICE = stringPreferencesKey("aparelho")
    }
}
