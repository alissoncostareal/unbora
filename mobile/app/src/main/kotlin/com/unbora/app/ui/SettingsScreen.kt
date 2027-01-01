package com.unbora.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.unbora.app.R
import com.unbora.app.data.Languages

/** Configurações: a conta e o idioma, que vale na hora. */
@Composable
fun SettingsScreen(onBack: () -> Unit, account: @Composable () -> Unit) {
    val words = LocalWords.current
    val activity = LocalActivity.current ?: return
    val chosen = Languages.chosen(activity)
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(bottom = 24.dp),
    ) {
        BackButton(onBack, Modifier.offset(x = (-12).dp))
        Text(words(R.string.settings), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
        Heading(words(R.string.account), Modifier.padding(top = 24.dp, bottom = 4.dp))
        account()
        Heading(words(R.string.language), Modifier.padding(top = 32.dp, bottom = 4.dp))
        Column(Modifier.selectableGroup()) {
            Choice(words(R.string.system_language), chosen == null) { Languages.choose(activity, null) }
            Languages.ALL.forEach { (tag, name) -> Choice(name, chosen == tag) { Languages.choose(activity, tag) } }
        }
        Text(words(R.string.language_note), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium, color = Mist)
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) = Column {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 56.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = if (selected) Snow else Mist)
        if (selected) Icon(Icons.Check, null, Modifier.size(20.dp))
    }
    HorizontalDivider(color = Hairline)
}
