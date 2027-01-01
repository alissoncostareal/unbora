package com.unbora.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.unbora.core.Kind

/** Traços do Lucide (licença ISC, em `licenses/`). */
object Icons {
    val Clock = icon("clock", "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z", "M12 6v6l4 2")
    val Home = icon("home", "M3 10l9-7l9 7v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 22V12h6v10")
    val User = icon("user", "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", "M16 7a4 4 0 1 1-8 0a4 4 0 0 1 8 0z")
    val Down = icon("down", "M6 9l6 6l6-6")
    val Compass = icon("compass", "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z", "M16.24 7.76l-2.12 6.36l-6.36 2.12l2.12-6.36z")
    val Bookmark = icon("bookmark", BOOKMARK)
    val BookmarkFilled = icon("bookmark-filled", BOOKMARK, fill = true)
    val Pin = icon("pin", "M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0z", "M15 10a3 3 0 1 1-6 0a3 3 0 1 1 6 0z")
    val Back = icon("back", "M12 19l-7-7l7-7", "M19 12H5", mirror = true)
    val Right = icon("right", "M9 18l6-6l-6-6", mirror = true)
    val Up = icon("up", "M18 15l-6-6l-6 6")
    val Search = icon("search", "M19 11a8 8 0 1 1-16 0a8 8 0 1 1 16 0z", "M21 21l-4.3-4.3")
    val Locate = icon("locate", "M3 11l19-9l-9 19l-2-8z")
    val Route = icon("route", "M9 18l-6 3V6l6-3l6 3l6-3v15l-6 3z", "M9 3v15", "M15 6v15")
    val Globe = icon("globe", "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z", "M2 12h20", "M12 2a15.3 15.3 0 0 1 0 20a15.3 15.3 0 0 1 0-20z")
    val Share = icon("share", "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8", "M16 6l-4-4l-4 4", "M12 2v13")
    val Story = icon(
        "story", "M12 2a10 10 0 0 1 7.38 16.75", "M12 8v8", "M16 12H8", "M2.5 8.875a10 10 0 0 0-.5 3", "M2.83 16a10 10 0 0 0 2.43 3.4",
        "M4.636 5.235a10 10 0 0 1 .891-.857", "M8.644 21.42a10 10 0 0 0 7.631-.38",
    )
    val Check = icon("check", "M20 6L9 17l-5-5")
    val Settings = icon("settings", GEAR, "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z")
    val Eye = icon("eye", EYE, "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z")
    val EyeOff = icon("eye-off", EYE, "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z", "M4 4l16 16")
    val Close = icon("close", "M18 6L6 18", "M6 6l12 12")

    // desenhos do site para cada tipo de lugar; o talher é o do Lucide, que se lê também em tamanho grande
    val Food = icon("food", "M3 2v7a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2V2", "M7 2v20", "M21 15V2a5 5 0 0 0-5 5v6a2 2 0 0 0 2 2h3z", "M21 15v7")
    val Drink = icon("drink", "M6 4h12l-6 8z", "M12 12v8", "M8 20h8")
    val Coffee = icon("coffee", "M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M16 10h1.5a2.5 2.5 0 0 1 0 5H16", "M9 3v3", "M12 3v3")
    val Music = icon("music", "M9 18V6l10-2v12", "M9 18a2.5 2.5 0 1 1-5 0a2.5 2.5 0 0 1 5 0z", "M19 16a2.5 2.5 0 1 1-5 0a2.5 2.5 0 0 1 5 0z")
    val Culture = icon("culture", "M4 10h16", "M5 10v8", "M9.5 10v8", "M14.5 10v8", "M19 10v8", "M3 21h18", "M12 3l9 5H3z")
    val Tree = icon("tree", "M12 21v-6", "M12 15c-4 0-6-2.5-6-5.5S8.5 3 12 3s6 3.5 6 6.5s-2 5.5-6 5.5z")
    val Waves = icon("waves", "M2 7c2-2 4-2 6 0s4 2 6 0s4-2 6 0", "M2 13c2-2 4-2 6 0s4 2 6 0s4-2 6 0", "M2 19c2-2 4-2 6 0s4 2 6 0s4-2 6 0")
    val IceCream = icon("ice-cream", "M7 11l5 10l5-10", "M17 11a5 5 0 1 0-10 0z")

    fun of(kind: Kind): ImageVector = when (kind) {
        Kind.RESTAURANT, Kind.FAST_FOOD -> Food
        Kind.BAR -> Drink
        Kind.CAFE -> Coffee
        Kind.ICE_CREAM -> IceCream
        Kind.NIGHT_CLUB, Kind.THEATER, Kind.CINEMA -> Music
        Kind.MUSEUM, Kind.CULTURE, Kind.GALLERY, Kind.SIGHT -> Culture
        Kind.PARK -> Tree
        Kind.BEACH -> Waves
        Kind.OTHER -> Pin
    }

    private const val GEAR = "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 " +
        "2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2" +
        " 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0" +
        " 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.3" +
        "8a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z"
    private const val EYE = "M2 12s4-7 10-7s10 7 10 7s-4 7-10 7S2 12 2 12z"
    private const val BOOKMARK = "M19 21l-7-4l-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"

    private fun icon(name: String, vararg paths: String, fill: Boolean = false, mirror: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            for (path in paths) addPath(
                pathData = addPathNodes(path),
                fill = if (fill) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
