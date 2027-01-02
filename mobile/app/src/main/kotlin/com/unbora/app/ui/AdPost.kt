package com.unbora.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbora.app.R
import com.unbora.core.Ad
import com.unbora.core.City
import com.unbora.core.Step
import com.unbora.core.Trace
import java.util.concurrent.ConcurrentHashMap

/** Cada anúncio conta uma vista por abertura do app, não uma por rolagem. */
private val seen = ConcurrentHashMap.newKeySet<String>()

/** Lugar que pagou para aparecer. Diz isso antes de tudo e nunca usa nota nem motivo inventado. */
@Composable
fun AdPost(ad: Ad, city: City, onOpen: (Ad) -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val steps = LocalSteps.current
    fun trace(step: Step) = steps.add(Trace(step.name, ad.id, ad.kind.name, city.name))
    LaunchedEffect(ad.id) { if (seen.add(ad.id)) trace(Step.SPONSORED_VIEW) }
    val image = ad.imageUrl?.takeIf { it.startsWith("https://") }
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = words(R.string.route), role = Role.Button) {
        trace(Step.SPONSORED_CLICK)
        onOpen(ad)
        context.open(
            ad.mapsUrl?.takeIf { it.startsWith("https://") }
                ?: ("https://www.openstreetmap.org/search?query=" + Uri.encode(listOfNotNull(ad.name, ad.address, city.name).joinToString(", "))),
        )
    }) {
        Text(words(R.string.sponsored), Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.labelLarge)
        Box(Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp).then(if (image != null) Modifier.aspectRatio(5f / 4f) else Modifier).background(ad.kind.tone).clipToBounds()) {
            Icon(Icons.of(ad.kind), null, Modifier.align(Alignment.CenterEnd).offset(x = 28.dp).size(196.dp), tint = Snow.copy(alpha = 0.2f))
            if (image != null) {
                SteadyImage(image, null, Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Ground.copy(alpha = 0.88f))))
            }
            FitTitle(ad.name, Modifier.align(Alignment.BottomStart).padding(16.dp), largest = 34, isHeading = false)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(4.dp)) {
            Text(words.list(words.kind(ad.kind), ad.address), style = MaterialTheme.typography.bodyMedium, color = Mist, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ad.benefitText?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            ad.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis) }
        }
        HorizontalDivider(color = Hairline)
    }
}
