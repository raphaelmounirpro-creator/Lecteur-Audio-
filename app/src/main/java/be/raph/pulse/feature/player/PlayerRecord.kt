package be.raph.pulse.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import be.raph.pulse.core.designsystem.VinylDisc
import be.raph.pulse.core.designsystem.duration
import be.raph.pulse.data.database.Track
import be.raph.pulse.playback.PlayerController
import be.raph.pulse.playback.PlayerState
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.atan2

private val RingInset = 5.dp

@Composable
internal fun PlayerRecord(
    track: Track?,
    state: PlayerState,
    player: PlayerController,
    allowed: Boolean,
    preview: () -> Float?,
    setPreview: (Float?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position by player.position.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var rotation by remember(state.trackId) { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycle, state.trackId, state.playing) {
        if (!state.playing) return@LaunchedEffect
        val motion = coroutineContext[MotionDurationScale]
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { motion?.scaleFactor ?: 1f }.collectLatest { scale ->
                if (scale > 0f) {
                    var lastFrame = withFrameNanos { it }
                    while (true) {
                        withFrameNanos { frame ->
                            rotation = (rotation + (frame - lastFrame) / 1_000_000_000f * 72f / scale) % 360f
                            lastFrame = frame
                        }
                    }
                }
            }
        }
    }

    val canSeek = allowed && state.connected && state.durationMs > 0
    val progress = {
        preview() ?: if (state.durationMs > 0) {
            (position.toFloat() / state.durationMs).coerceIn(0f, 1f)
        } else 0f
    }
    val seek = { fraction: Float ->
        player.seek((fraction.coerceIn(0f, 1f).toDouble() * state.durationMs).toLong())
    }
    val updatePreview by rememberUpdatedState(setPreview)
    val seekTo by rememberUpdatedState(seek)
    val progressColor = MaterialTheme.colorScheme.primary
    val railColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .26f)
    val interaction = if (canSeek) {
        Modifier.pointerInput(state.trackId, state.durationMs) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = minOf(size.width, size.height) / 2f - RingInset.toPx()
                if (abs((down.position - center).getDistance() - radius) > 24.dp.toPx()) {
                    return@awaitEachGesture
                }
                down.consume()
                var previousAngle = clockFraction(down.position - center)
                var fraction = previousAngle
                updatePreview(fraction)
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        if ((change.position - center).getDistance() >= radius / 2f) {
                            val angle = clockFraction(change.position - center)
                            // Unwrap at twelve o’clock so a drag stops at either end of the track.
                            val delta = (angle - previousAngle + 1.5f) % 1f - .5f
                            fraction = (fraction + delta).coerceIn(0f, 1f)
                            previousAngle = angle
                            updatePreview(fraction)
                        }
                        change.consume()
                        if (!change.pressed) {
                            seekTo(fraction)
                            break
                        }
                    }
                } finally {
                    updatePreview(null)
                }
            }
        }.onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val fraction = when (event.key) {
                Key.DirectionLeft -> progress() - .05f
                Key.DirectionRight -> progress() + .05f
                Key.MoveHome -> 0f
                Key.MoveEnd -> 1f
                else -> return@onKeyEvent false
            }
            seek(fraction)
            true
        }.focusable()
    } else Modifier

    Box(modifier.aspectRatio(1f).semantics {
        contentDescription = "Position de lecture"
        stateDescription = "${duration((progress() * state.durationMs).toLong())} sur ${duration(state.durationMs)}"
        progressBarRangeInfo = if (state.durationMs > 0) {
            ProgressBarRangeInfo(progress(), 0f..1f)
        } else ProgressBarRangeInfo.Indeterminate
        if (canSeek) setProgress { seek(it); true }
    }.then(interaction)) {
        VinylDisc(track, Modifier.fillMaxSize().graphicsLayer { rotationZ = rotation })
        if (state.durationMs > 0) {
            Canvas(Modifier.fillMaxSize()) {
                val inset = RingInset.toPx()
                val radius = size.minDimension / 2f - inset
                if (radius <= 0f) return@Canvas
                val fraction = progress()
                drawCircle(railColor, radius, style = Stroke(2.dp.toPx()))
                val angle = 360f * fraction
                if (fraction > 0f) {
                    drawArc(progressColor, -90f, angle, false, Offset(inset, inset),
                        Size(radius * 2f, radius * 2f), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                }
                val radians = Math.toRadians((angle - 90f).toDouble())
                val marker = center + Offset(kotlin.math.cos(radians).toFloat(), kotlin.math.sin(radians).toFloat()) * radius
                drawCircle(progressColor, 5.dp.toPx(), marker)
            }
        }
    }
}

private fun clockFraction(offset: Offset): Float =
    ((atan2(offset.x, -offset.y) / (2 * Math.PI) + 1) % 1).toFloat()
