package com.unbora.core

import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient

@Serializable
data class Session(val id: String, val token: String, val name: String = "", val email: String = "")

/** Conta: entrar, cadastrar, renovar e excluir. Quando a API recusa, lança [Refused]. */
class AccountApi(client: OkHttpClient, baseUrl: String) {
    private val http = JsonHttp(client, baseUrl)

    @Serializable private data class Register(val name: String, val email: String, val password: String, val platform: String)
    @Serializable private data class Login(val email: String, val password: String)
    @Serializable private data class Google(val idToken: String, val platform: String)
    @Serializable private data class Forgot(val email: String)
    @Serializable private data class Sync(val id: String, val name: String, val isGuest: Boolean, val platform: String)
    @Serializable private data class Account(
        val id: String = "", val name: String = "", val email: String = "", val isGuest: Boolean = false, val token: String? = null,
    ) {
        fun session() = token?.takeIf { it.isNotBlank() && id.isNotBlank() && !isGuest }?.let { Session(id, it, name, email) }
    }

    suspend fun register(name: String, email: String, password: String): Session =
        enter("users/register", Register(name.trim(), email.trim(), password, PLATFORM))

    suspend fun login(email: String, password: String): Session = enter("users/login", Login(email.trim(), password))

    suspend fun google(idToken: String): Session = enter("users/google-login", Google(idToken, PLATFORM))

    suspend fun forgot(email: String) = http.tell("users/forgot-password", Forgot(email.trim()))

    /** Troca o token por um novo, para a pessoa não ter de entrar todo mês. null quando a conta não existe mais. */
    suspend fun renew(session: Session): Session? =
        http.post<Sync, Account>("users/sync", Sync(session.id, session.name.ifBlank { "-" }, false, PLATFORM), session.token)?.session()

    suspend fun delete(session: Session) = http.delete("users/me", session.token)

    private suspend inline fun <reified B> enter(path: String, body: B): Session =
        http.post<B, Account>(path, body)?.session() ?: throw Refused(502)

    private companion object {
        const val PLATFORM = "android"
    }
}
