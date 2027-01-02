package com.unbora.app.data

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.unbora.app.BuildConfig

/** Janela do Google que devolve o token assinado; quem confere o token é a API. */
object GoogleSignIn {
    /** O Google só responde se o pacote e a assinatura do app estiverem registrados no mesmo projeto do cliente web. */
    val ready: Boolean get() = BuildConfig.GOOGLE_CLIENT_ID.isNotEmpty()

    sealed interface Answer {
        data class Token(val value: String) : Answer
        data object Cancelled : Answer
        data object Failed : Answer
    }

    suspend fun ask(activity: Activity): Answer = try {
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val found = CredentialManager.create(activity).getCredential(activity, request).credential
        if (found is CustomCredential && found.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            Answer.Token(GoogleIdTokenCredential.createFrom(found.data).idToken)
        } else {
            Answer.Failed
        }
    } catch (_: GetCredentialCancellationException) {
        Answer.Cancelled
    } catch (_: GetCredentialException) {
        Answer.Failed
    } catch (_: GoogleIdTokenParsingException) {
        Answer.Failed
    }
}
