package com.unbora.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.core.Kind
import com.unbora.core.OpenPlace
import com.unbora.core.Place

/** Cartão grande: foto do site do lugar ou, sem ela, a cor e o desenho do tipo. */
@Composable
fun PlaceCard(
    item: OpenPlace,
    distance: String?,
    saved: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    why: String? = null,
    onKnown: (() -> Unit)? = null,
) {
    val place = item.place
    Column(modifier.fillMaxWidth().clickable(onClickLabel = "Ver horários e endereço", role = Role.Button, onClick = onOpen)) {
        val photo = rememberPlacePhoto(place)
        Box(Modifier.fillMaxWidth().background(tone(place.kind)).clipToBounds()) {
            if (!photo.shown) BigIcon(place.kind, Modifier.align(Alignment.TopEnd).offset(x = 28.dp, y = (-14).dp).size(190.dp))
            PlacePhoto(photo, Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 150.dp), Arrangement.SpaceBetween, Alignment.Top) {
                    Text(place.kind.label, Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleSmall)
                    SaveButton(saved, onSave, Modifier.offset(x = 12.dp).padding(top = 4.dp))
                }
                FitTitle(place.name, largest = 36, isHeading = false)
                Text(
                    listOfNotNull(place.cuisineLabel, place.neighborhood, distance).joinToString(", ").ifEmpty { place.city },
                    style = MaterialTheme.typography.bodyMedium, color = Snow,
                )
            }
        }
        Column(Modifier.fillMaxWidth().background(Raised).padding(start = 18.dp, end = 6.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = OpenGreen)
                if (onKnown != null) QuietButton("Já conheço", Icons.Check, onKnown)
            }
            if (why != null) Text(why, Modifier.padding(end = 12.dp, bottom = 16.dp), style = MaterialTheme.typography.bodyMedium)
        }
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
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val photo = rememberPlacePhoto(place)
        Box(Modifier.size(64.dp).background(tone(place.kind)), Alignment.Center) {
            if (!photo.shown) Icon(Icons.of(place.kind), null, Modifier.size(26.dp))
            PlacePhoto(photo, Modifier.matchParentSize(), shade = false)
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
fun BigIcon(kind: Kind, modifier: Modifier = Modifier) =
    Icon(Icons.of(kind), null, modifier, tint = Color.White.copy(alpha = 0.13f))

@Composable
fun SaveButton(saved: Boolean, onSave: () -> Unit, modifier: Modifier = Modifier) =
    IconButton(onSave, modifier.size(48.dp)) {
        Icon(if (saved) Icons.BookmarkFilled else Icons.Bookmark, if (saved) "Tirar dos salvos" else "Salvar", tint = Snow)
    }
