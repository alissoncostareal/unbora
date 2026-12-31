package com.unbora.app.ui

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.RowScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.core.Place

/** Uma publicação do feed: quem é, a foto quando existe, e as quatro ações sempre com nome. */
@Composable
fun PlacePost(
    place: Place,
    label: String?,
    distance: String?,
    note: String?,
    saved: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    onKnown: () -> Unit,
    modifier: Modifier = Modifier,
    why: String? = null,
) {
    val context = LocalContext.current
    val photo = rememberPlacePhoto(place)
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Ver horários e endereço", role = Role.Button, onClick = onOpen)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(44.dp).background(Raised), Alignment.Center) { Icon(Icons.of(place.kind), null, Modifier.size(22.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(place.summary(), distance).joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium, color = Mist, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        label ?: "Sem horário informado", Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.titleSmall, color = if (label == null) Mist else OpenGreen,
                    )
                    if (note != null) Text(note, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium)
                    if (why != null) Text(why, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
            // o espaço só existe quando já se sabe que há foto: a lista não pula durante a leitura
            if (photo.expected) {
                Box(Modifier.fillMaxWidth().aspectRatio(5f / 4f).background(Raised)) { PlacePhoto(photo, Modifier.matchParentSize()) }
                Text(
                    "Foto: site do lugar", Modifier.padding(start = 16.dp, top = 8.dp),
                    style = MaterialTheme.typography.labelSmall, color = Mist,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
            Action(if (saved) "Salvo" else "Salvar", if (saved) Icons.BookmarkFilled else Icons.Bookmark, onSave, saved)
            Action("Já fui", Icons.Check, onKnown)
            Action("Enviar", Icons.Share, { context.share(place) })
            Action("Rota", Icons.Route, { context.route(place) })
        }
        HorizontalDivider(color = Hairline)
    }
}

@Composable
private fun RowScope.Action(text: String, icon: ImageVector, onClick: () -> Unit, on: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "toque")
    Column(
        Modifier.weight(1f).graphicsLayer {
            scaleX = scale
            scaleY = scale
        }.clickable(touch, null, role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        }.heightIn(min = 56.dp).padding(vertical = 6.dp),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (on) Snow else Mist)
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (on) Snow else Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Linha de lista: desenho do tipo, nome, bairro e situação. */
@Composable
fun PlaceRow(
    place: Place,
    detail: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    status: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().clickable(onClickLabel = "Ver horários e endereço", role = Role.Button, onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val photo = rememberPlacePhoto(place)
        Box(Modifier.size(64.dp).background(Raised), Alignment.Center) {
            if (!photo.shown) Icon(Icons.of(place.kind), null, Modifier.size(24.dp), tint = Mist)
            PlacePhoto(photo, Modifier.matchParentSize())
        }
        Column(Modifier.weight(1f)) {
            Text(place.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Mist, maxLines = 2, overflow = TextOverflow.Ellipsis)
            status()
        }
        trailing()
    }
}

@Composable
fun SaveButton(saved: Boolean, onSave: () -> Unit, modifier: Modifier = Modifier) =
    IconButton(onSave, modifier.size(48.dp)) {
        Icon(if (saved) Icons.BookmarkFilled else Icons.Bookmark, if (saved) "Tirar dos salvos" else "Salvar", tint = Snow)
    }
