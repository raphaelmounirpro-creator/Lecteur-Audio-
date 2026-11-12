package be.raph.pulse.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private fun icon(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply { path(fill = SolidColor(Color.Black), pathBuilder = block) }.build()

val EqualizerIcon = icon("Equalizer") {
    moveTo(4f, 10f); lineTo(8f, 10f); lineTo(8f, 20f); lineTo(4f, 20f); close()
    moveTo(10f, 4f); lineTo(14f, 4f); lineTo(14f, 20f); lineTo(10f, 20f); close()
    moveTo(16f, 7f); lineTo(20f, 7f); lineTo(20f, 20f); lineTo(16f, 20f); close()
}

val PauseIcon = icon("Pause") {
    moveTo(6f, 4f); lineTo(10f, 4f); lineTo(10f, 20f); lineTo(6f, 20f); close()
    moveTo(14f, 4f); lineTo(18f, 4f); lineTo(18f, 20f); lineTo(14f, 20f); close()
}

val NextIcon = icon("Next") {
    moveTo(5f, 4f); lineTo(16f, 12f); lineTo(5f, 20f); close()
    moveTo(17f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(17f, 20f); close()
}

val PreviousIcon = icon("Previous") {
    moveTo(19f, 4f); lineTo(8f, 12f); lineTo(19f, 20f); close()
    moveTo(4f, 4f); lineTo(7f, 4f); lineTo(7f, 20f); lineTo(4f, 20f); close()
}

val NoteIcon = icon("Music") {
    moveTo(10f, 4f); lineTo(20f, 2f); lineTo(20f, 17f)
    curveTo(20f, 22f, 12f, 22f, 12f, 18f); curveTo(12f, 15f, 16f, 14f, 18f, 15f)
    lineTo(18f, 7f); lineTo(12f, 8f); lineTo(12f, 18f)
    curveTo(12f, 23f, 4f, 23f, 4f, 19f); curveTo(4f, 16f, 8f, 15f, 10f, 16f); close()
}

/** Three lines and a note: a music list, distinct from the favorite heart. */
val PlaylistIcon = icon("Playlist") {
    moveTo(3f, 5f); lineTo(14f, 5f); lineTo(14f, 7f); lineTo(3f, 7f); close()
    moveTo(3f, 9f); lineTo(14f, 9f); lineTo(14f, 11f); lineTo(3f, 11f); close()
    moveTo(3f, 13f); lineTo(10f, 13f); lineTo(10f, 15f); lineTo(3f, 15f); close()
    moveTo(17f, 5f); lineTo(22f, 5f); lineTo(22f, 7f); lineTo(19f, 7f); lineTo(19f, 17f)
    curveTo(19f, 19.2f, 17.2f, 21f, 15f, 21f); curveTo(12.8f, 21f, 11f, 19.2f, 11f, 17f)
    curveTo(11f, 14.8f, 12.8f, 13f, 15f, 13f); curveTo(15.7f, 13f, 16.4f, 13.2f, 17f, 13.5f); close()
}
