package com.unbora.app.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.unbora.app.AccountState
import com.unbora.app.AccountViewModel
import com.unbora.app.R
import com.unbora.app.data.GoogleSignIn
import kotlinx.coroutines.launch

private enum class Door { REGISTER, SIGN_IN, FORGOT }

/** Primeira tela: cadastrar ou entrar. As mesmas fotos da escolha da cidade, que vem logo depois. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(state: AccountState, model: AccountViewModel) {
    var door by rememberSaveable { mutableStateOf(Door.REGISTER) }
    fun open(next: Door) {
        model.clearMessage()
        door = next
    }
    BackHandler(door != Door.REGISTER) { open(if (door == Door.FORGOT) Door.SIGN_IN else Door.REGISTER) }

    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.42f).fillMaxHeight()) { WorldWall(null, Modifier.fillMaxSize()) }
            Column(Modifier.weight(0.58f).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp)) {
                Brand()
                Form(door, ::open, state, model)
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        // com o teclado aberto, as fotos cedem o lugar para os campos
        if (WindowInsets.isImeVisible) Brand(Modifier.statusBarsPadding().padding(horizontal = 20.dp))
        else Box(Modifier.weight(1f).fillMaxWidth()) {
            WorldWall(null, Modifier.fillMaxSize())
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(0f to Ground.copy(alpha = 0.94f), 0.3f to Ground.copy(alpha = 0.7f), 0.55f to Color.Transparent, 0.7f to Color.Transparent, 1f to Ground),
                ),
            )
            Brand(Modifier.statusBarsPadding().padding(horizontal = 20.dp))
        }
        Column(
            Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.8f).dp).verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp),
        ) { Form(door, ::open, state, model) }
    }
}

@Composable
private fun Brand(modifier: Modifier = Modifier) =
    Box(modifier.heightIn(min = 56.dp), Alignment.CenterStart) { Text("unbora.", style = MaterialTheme.typography.headlineMedium) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(door: Door, onDoor: (Door) -> Unit, state: AccountState, model: AccountViewModel) {
    val words = LocalWords.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    // a senha não é guardada no estado salvo, que o Android escreve em disco
    var password by remember { mutableStateOf("") }
    val go = {
        keyboard?.hide()
        when (door) {
            Door.REGISTER -> model.register(name, email, password)
            Door.SIGN_IN -> model.signIn(email, password)
            Door.FORGOT -> model.forgot(email)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                words(when (door) { Door.REGISTER -> R.string.register_title; Door.SIGN_IN -> R.string.sign_in_title; Door.FORGOT -> R.string.forgot_title }),
                Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge,
            )
            Text(words(if (door == Door.FORGOT) R.string.forgot_body else R.string.account_lead), style = MaterialTheme.typography.bodyMedium, color = Mist)
        }
        if (door == Door.REGISTER) Field(
            words(R.string.name), name, { name = it }, ContentType.PersonFullName,
            KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        Field(
            words(R.string.email), email, { email = it }, if (door == Door.REGISTER) ContentType.NewUsername + ContentType.EmailAddress else ContentType.Username + ContentType.EmailAddress,
            KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = if (door == Door.FORGOT) ImeAction.Go else ImeAction.Next), go,
        )
        if (door != Door.FORGOT) Field(
            words(R.string.password), password, { password = it }, if (door == Door.REGISTER) ContentType.NewPassword else ContentType.Password,
            KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Go), go, secret = true,
        )
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Snow, trackColor = Hairline)
        (if (state.linkSent) R.string.link_sent else state.message)?.let {
            Text(words(it), Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyMedium)
        }
        MainButton(
            words(when (door) { Door.REGISTER -> R.string.create_account; Door.SIGN_IN -> R.string.sign_in; Door.FORGOT -> R.string.send_link }),
            go, Modifier.fillMaxWidth(), enabled = !state.busy,
        )
        if (door != Door.FORGOT && GoogleSignIn.ready && activity != null) LineButton(
            words(R.string.with_google), { if (!state.busy) scope.launch { model.google(GoogleSignIn.ask(activity)) } }, Modifier.fillMaxWidth(),
        ) { Image(painterResource(R.drawable.ic_google), null, Modifier.size(20.dp)) }
        FlowRow(Modifier.fillMaxWidth().offset(x = (-12).dp)) {
            if (door == Door.REGISTER) TextLink(words(R.string.have_account)) { onDoor(Door.SIGN_IN) } else TextLink(words(R.string.create_account)) { onDoor(Door.REGISTER) }
            if (door == Door.SIGN_IN) TextLink(words(R.string.forgot)) { onDoor(Door.FORGOT) }
            if (door == Door.FORGOT) TextLink(words(R.string.sign_in)) { onDoor(Door.SIGN_IN) }
        }
        if (door == Door.REGISTER) Column {
            Text(words(R.string.history_note), style = MaterialTheme.typography.bodySmall, color = Mist)
            TextLink(words(R.string.privacy), Modifier.offset(x = (-12).dp)) { context.open(PRIVACY_URL) }
        }
    }
}

@Composable
private fun TextLink(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    TextButton(onClick, modifier.heightIn(min = 48.dp), shape = Square) { Text(text, style = MaterialTheme.typography.labelLarge, color = Snow) }

@Composable
private fun Field(
    label: String, value: String, onValue: (String) -> Unit, content: ContentType, keyboard: KeyboardOptions, onGo: () -> Unit = {}, secret: Boolean = false,
) {
    val words = LocalWords.current
    var shown by remember { mutableStateOf(false) }
    TextField(
        value, onValue, Modifier.fillMaxWidth().semantics { contentType = content },
        label = { Text(label) }, singleLine = true, shape = Square, textStyle = MaterialTheme.typography.titleMedium,
        visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (!secret) null else ({
            IconButton({ shown = !shown }) { Icon(if (shown) Icons.EyeOff else Icons.Eye, words(if (shown) R.string.hide_password else R.string.show_password), Modifier.size(22.dp)) }
        }),
        keyboardOptions = keyboard, keyboardActions = KeyboardActions(onGo = { onGo() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Snow, unfocusedContainerColor = Snow, focusedTextColor = Ground, unfocusedTextColor = Ground, cursorColor = Ground,
            focusedLabelColor = PaperMuted, unfocusedLabelColor = PaperMuted, focusedTrailingIconColor = Ground, unfocusedTrailingIconColor = Ground,
            focusedIndicatorColor = Ground, unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

const val PRIVACY_URL = "https://unbora.com.br/privacidade"
