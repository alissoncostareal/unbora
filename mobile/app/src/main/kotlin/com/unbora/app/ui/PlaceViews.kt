package com.unbora.app.ui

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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.app.R
import com.unbora.core.Note
import com.unbora.core.OpenPlace
import com.unbora.core.Place
import com.unbora.core.Step

/** Uma publicação do feed: quem é, a foto quando existe, e as quatro ações sempre com nome. */
@Composable
fun PlacePost(
    place: Place,
    /** Nulo quando o lugar não informa horário. */
    open: OpenPlace?,
    /** Em quilômetros; nulo quando a posição não é conhecida. */
    distance: Double?,
    note: Note?,
    saved: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    onKnown: () -> Unit,
    modifier: Modifier = Modifier,
    why: String? = null,
) {
    val context = LocalContext.current
    val words = LocalWords.current
    val photo = rememberPlacePhoto(place)
    val steps = LocalSteps.current
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = LocalWords.current(R.string.open_details), role = Role.Button, onClick = onOpen)) {
            PlacePoster(place, photo, titled = true)
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Text(
                    words.list(words.summary(place), distance?.let(words::distance)),
                    style = MaterialTheme.typography.bodyMedium, color = Mist, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    open?.let(words::openUntil) ?: words(R.string.no_hours_given), Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.titleSmall, color = if (open == null) Mist else OpenGreen,
                )
                if (note != null) Text(words.note(note), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium)
                if (why != null) Text(why, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge)
                if (photo.expected) Text(
                    words.photoCredit(place), Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.labelSmall, color = Mist,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
            Action(words(if (saved) R.string.saved else R.string.save), if (saved) Icons.BookmarkFilled else Icons.Bookmark, onSave, saved)
            Action(words(R.string.been), Icons.Check, onKnown)
            Action(words(R.string.send), Icons.Share, {
                steps.add(Step.SHARE, place)
                context.share(place)
            })
            Action(words(R.string.route), Icons.Route, {
                steps.add(Step.DIRECTIONS, place)
                context.route(place)
            })
        }
        HorizontalDivider(color = Hairline)
    }
}

/**
 * A imagem do lugar: a foto dele, ou um cartaz na cor do tipo. A cor fica também enquanto a foto não chega.
 * A altura só muda quando já se sabe que há foto, então a lista não pula durante a leitura.
 */
@Composable
fun PlacePoster(place: Place, photo: PlacePhotoState, titled: Boolean, modifier: Modifier = Modifier) {
    val shape = if (photo.expected) Modifier.heightIn(max = 420.dp).aspectRatio(5f / 4f) else Modifier.heightIn(min = 200.dp)
    Box(modifier.fillMaxWidth().then(shape).background(place.kind.tone).clipToBounds()) {
        Icon(
            Icons.of(place.kind), null, Modifier.align(Alignment.CenterEnd).offset(x = 28.dp).size(196.dp),
            tint = Snow.copy(alpha = 0.2f),
        )
        if (photo.expected) PlacePhoto(photo, Modifier.matchParentSize())
        if (titled) {
            if (photo.expected) Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Ground.copy(alpha = 0.88f))))
            FitTitle(place.name, Modifier.align(Alignment.BottomStart).padding(16.dp), largest = 34, isHeading = false)
        }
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
        modifier.fillMaxWidth().clickable(onClickLabel = LocalWords.current(R.string.open_details), role = Role.Button, onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val photo = rememberPlacePhoto(place)
        Box(Modifier.size(72.dp).background(place.kind.tone), Alignment.Center) {
            if (!photo.shown) Icon(Icons.of(place.kind), null, Modifier.size(28.dp), tint = Snow)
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
        Icon(if (saved) Icons.BookmarkFilled else Icons.Bookmark, LocalWords.current(if (saved) R.string.unsave else R.string.save), tint = Snow)
    }
