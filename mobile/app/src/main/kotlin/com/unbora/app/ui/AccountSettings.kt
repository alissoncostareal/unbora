package com.unbora.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.unbora.app.AccountState
import com.unbora.app.R

private enum class Question(@StringRes val title: Int, @StringRes val body: Int) {
    FORGET(R.string.forget_history, R.string.forget_body),
    DELETE(R.string.delete_account, R.string.delete_body),
}

/** Quem está dentro, e o direito de sair, apagar o histórico ou excluir a conta. */
@Composable
fun AccountSettings(state: AccountState, onSignOut: () -> Unit, onForget: () -> Unit, onDelete: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    var question by rememberSaveable { mutableStateOf<Question?>(null) }
    Column {
        Text(state.session?.name.orEmpty(), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        Text(state.session?.email.orEmpty(), Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Mist)
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Snow, trackColor = Hairline)
        state.message?.let {
            Text(words(it), Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        }
        Line(words(R.string.sign_out), null, onSignOut)
        Line(words(R.string.forget_history), null, { question = Question.FORGET })
        Line(words(R.string.privacy), null, { context.open(PRIVACY_URL) })
        Line(words(R.string.delete_account), null, { question = Question.DELETE })
    }
    question?.let { asked ->
        AlertDialog(
            onDismissRequest = { question = null },
            title = { Text(words(asked.title), style = MaterialTheme.typography.headlineSmall) },
            text = { Text(words(asked.body), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton({
                    question = null
                    if (asked == Question.DELETE) onDelete() else onForget()
                }, shape = Square) { Text(words(asked.title), style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = { TextButton({ question = null }, shape = Square) { Text(words(R.string.cancel), style = MaterialTheme.typography.labelLarge, color = Mist) } },
            containerColor = Raised, shape = Square,
        )
    }
}
