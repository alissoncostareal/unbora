package com.unbora.app

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unbora.app.data.GoogleSignIn
import com.unbora.core.Refused
import com.unbora.core.Session
import com.unbora.core.Step
import com.unbora.core.Trace
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException

data class AccountState(
    /** false até ler do disco se há alguém dentro. */
    val started: Boolean = false,
    val session: Session? = null,
    val busy: Boolean = false,
    @StringRes val message: Int? = null,
    /** O link de senha nova já foi pedido. */
    val linkSent: Boolean = false,
)

/** Entrar, cadastrar, sair e excluir a conta. */
class AccountViewModel(app: Application) : AndroidViewModel(app) {
    private val unbora = app as UnboraApp
    private val api get() = unbora.account

    private val _state = MutableStateFlow(AccountState())
    val state: StateFlow<AccountState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            unbora.sessions.member.collect { member -> _state.update { it.copy(started = true, session = member.session) } }
        }
        viewModelScope.launch { unbora.sessions.session()?.let { renew(it) } }
    }

    fun opened() = unbora.steps.add(Trace(Step.OPEN.name))

    fun register(name: String, email: String, password: String) {
        val wrong = when {
            name.isBlank() -> R.string.err_name
            !looksLikeEmail(email) -> R.string.err_email
            password.length < MIN_PASSWORD -> R.string.err_password
            else -> null
        }
        if (wrong != null) say(wrong) else attempt { enter(api.register(name, email, password)) }
    }

    fun signIn(email: String, password: String) {
        val wrong = if (!looksLikeEmail(email)) R.string.err_email else if (password.isEmpty()) R.string.err_login else null
        if (wrong != null) say(wrong) else attempt { enter(api.login(email, password)) }
    }

    fun google(answer: GoogleSignIn.Answer) = when (answer) {
        is GoogleSignIn.Answer.Token -> attempt { enter(api.google(answer.value)) }
        GoogleSignIn.Answer.Failed -> say(R.string.err_google)
        GoogleSignIn.Answer.Cancelled -> Unit
    }

    fun forgot(email: String) {
        if (!looksLikeEmail(email)) return say(R.string.err_email)
        attempt {
            api.forgot(email)
            _state.update { it.copy(linkSent = true) }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null, linkSent = false) }

    fun signOut() {
        viewModelScope.launch {
            unbora.steps.drop()
            unbora.sessions.leave()
        }
    }

    fun forgetHistory() = withSession { session ->
        unbora.steps.drop()
        unbora.insight.forget(session.token)
        unbora.sessions.setTaste(emptyMap())
        say(R.string.forgotten)
    }

    fun deleteAccount() = withSession { session ->
        unbora.steps.drop()
        api.delete(session)
        unbora.store.clear()
        unbora.sessions.leave()
    }

    private fun withSession(block: suspend (Session) -> Unit) {
        val session = state.value.session ?: return
        attempt(signedIn = true) { block(session) }
    }

    private suspend fun enter(session: Session) {
        unbora.sessions.enter(session)
        learnTaste(session)
    }

    private suspend fun renew(session: Session) {
        try {
            val fresh = api.renew(session)
            if (fresh == null) return unbora.sessions.leave()
            unbora.sessions.enter(fresh)
            learnTaste(fresh)
        } catch (e: IOException) {
            // só sai da conta quando a API diz que o token não vale; sem rede a pessoa continua dentro
            if (e is Refused && e.code == 401) unbora.sessions.leave()
        } catch (_: SerializationException) {
        }
    }

    private suspend fun learnTaste(session: Session) = try {
        unbora.sessions.setTaste(unbora.insight.taste(session.token))
    } catch (_: IOException) {
    } catch (_: SerializationException) {
    }

    private fun attempt(signedIn: Boolean = false, block: suspend () -> Unit) {
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: Refused) {
                if (signedIn && e.code == 401) unbora.sessions.leave() else say(meaning(e.code))
            } catch (_: IOException) {
                say(R.string.msg_network)
            } catch (_: SerializationException) {
                say(R.string.err_server)
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun meaning(code: Int) = when (code) {
        400 -> R.string.err_email
        401, 403 -> R.string.err_login
        409 -> R.string.err_taken
        429 -> R.string.err_many
        else -> R.string.err_server
    }

    private fun say(@StringRes message: Int) = _state.update { it.copy(message = message) }

    private companion object {
        /** O mesmo mínimo da API. */
        const val MIN_PASSWORD = 6
        val EMAIL = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}")
        fun looksLikeEmail(text: String) = EMAIL.matches(text.trim())
    }
}
