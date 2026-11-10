package be.raph.pulse.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import be.raph.pulse.core.designsystem.*
import be.raph.pulse.feature.MusicViewModel
import be.raph.pulse.playback.PlayerController
import be.raph.pulse.playback.PlayerState
import be.raph.pulse.playback.SleepTimer
import be.raph.pulse.playback.SleepTimerState
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(model: MusicViewModel, state: PlayerState, allowed: Boolean) {
    val tracks by model.tracks.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val track = remember(tracks, state.trackId) { tracks.firstOrNull { it.trackId == state.trackId } }
    val position by model.player.position.collectAsStateWithLifecycle()
    var timerDialog by remember { mutableStateOf(false) }
    if (state.trackId == null) {
        Box(Modifier.padding(24.dp)) { EmptyState("Choisissez votre prochain morceau", "Lancez la lecture depuis la bibliothèque.") }
        return
    }
    // Read while drawing only: playback ticks redraw the arc without recomposing the screen.
    val progress = { if (state.durationMs > 0) position.toFloat() / state.durationMs else 0f }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp || maxWidth > maxHeight * 1.2f
        val compact = maxWidth > maxHeight
        val discSize = minOf(380.dp, maxHeight - 16.dp, (maxWidth - 72.dp) * .42f).coerceAtLeast(32.dp)
        Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            if (wide) Box(Modifier.weight(.42f).fillMaxHeight(), contentAlignment = Alignment.Center) { VinylDisc(track, Modifier.size(discSize), progress) }
            LazyColumn(Modifier.weight(.58f), contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!wide) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { VinylDisc(track, Modifier.widthIn(max = 280.dp).fillMaxWidth(), progress) } }
                state.playbackError?.let { message -> item { PlaybackErrorBanner(message, model.player::retry, model.player::skipFailed) } }
                item {
                    Controls(state, model.player, allowed, compact, state.trackId in favorites, { state.trackId?.let(model::favorite) }) {
                        SleepTimerChip(model.sleepTimer) { timerDialog = true }
                    }
                }
                item { Text("File d’attente · ${state.queue.size}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) }
                itemsIndexed(state.queue, key = { index, entry -> "$index:${entry.mediaId}" }) { index, entry ->
                    QueueRow(index, entry.title, entry.artist, index == state.index, index == state.queue.lastIndex, model.player)
                }
            }
        }
    }
    if (timerDialog) SleepTimerDialog(model.sleepTimer) { timerDialog = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(state: PlayerState, player: PlayerController, allowed: Boolean, compact: Boolean, favorite: Boolean, toggleFavorite: () -> Unit, extra: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp)) {
        Text(state.title, style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(state.artist, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PositionSlider(player, state.durationMs, allowed)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = player::previous, modifier = Modifier.size(56.dp), enabled = allowed && state.connected) { Icon(PreviousIcon, "Précédent") }
            Box(
                Modifier.size(if (compact) 72.dp else 100.dp).clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(Color(0xFFB342F3), Color(0xFF6DADEB), Color(0xFFDDA6FF), Color(0xFFB342F3)))),
                contentAlignment = Alignment.Center,
            ) {
                FilledIconButton(
                    onClick = player::toggle,
                    modifier = Modifier.size(if (compact) 56.dp else 76.dp),
                    enabled = allowed && state.connected,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF20152E)),
                ) { Icon(if (state.playing) PauseIcon else Icons.Default.PlayArrow, if (state.playing) "Pause" else "Lire", Modifier.size(36.dp)) }
            }
            IconButton(onClick = player::next, modifier = Modifier.size(56.dp), enabled = allowed && state.connected) { Icon(NextIcon, "Suivant") }
            IconButton(onClick = toggleFavorite, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    if (favorite) "Retirer des favoris" else "Ajouter aux favoris",
                    tint = if (favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(state.shuffle, onClick = player::shuffle, label = { Text("Aléatoire") })
            FilterChip(state.repeat != 0, onClick = player::repeat, label = { Text(when (state.repeat) { 1 -> "Répéter le titre"; 2 -> "Répéter la file"; else -> "Sans répétition" }) })
            extra()
        }
    }
}

/** Only this slider recomposes on playback ticks. */
@Composable
private fun PositionSlider(player: PlayerController, durationMs: Long, allowed: Boolean) {
    val position by player.position.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf<Float?>(null) }
    val max = durationMs.toFloat().coerceAtLeast(1f)
    Column {
        Slider(
            dragging ?: position.toFloat().coerceIn(0f, max),
            { dragging = it },
            onValueChangeFinished = { dragging?.let { player.seek(it.toLong()) }; dragging = null },
            valueRange = 0f..max,
            enabled = allowed && durationMs > 0,
            modifier = Modifier.semantics { contentDescription = "Position de lecture"; stateDescription = "${duration(position)} sur ${duration(durationMs)}" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(duration((dragging?.toLong()) ?: position))
            Text(duration(durationMs))
        }
    }
}

@Composable
private fun QueueRow(index: Int, title: String, artist: String, current: Boolean, last: Boolean, player: PlayerController) {
    GlassSurface {
        Column(Modifier.clickable(onClickLabel = "Lire $title") { player.jumpTo(index) }.padding(12.dp)) {
            Text(title, color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { if (current) stateDescription = "En cours de lecture" })
            if (artist.isNotBlank()) Text(artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = { player.move(index, -1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Monter $title dans la file") }
                IconButton(onClick = { player.move(index, 1) }, enabled = !last) { Icon(Icons.Default.KeyboardArrowDown, "Descendre $title dans la file") }
                IconButton(onClick = { player.remove(index) }) { Icon(Icons.Default.Close, "Retirer $title de la file") }
            }
        }
    }
}

@Composable
private fun SleepTimerChip(timer: SleepTimer, open: () -> Unit) {
    val state by timer.state.collectAsStateWithLifecycle()
    // Refreshes the remaining minutes while the timer runs; nothing ticks when it is off.
    val remaining by produceState(timer.remainingMinutes(), state) {
        while (state is SleepTimerState.At) {
            value = timer.remainingMinutes()
            delay(15_000)
        }
        value = null
    }
    val label = when (state) {
        SleepTimerState.Off -> "Minuterie"
        SleepTimerState.EndOfTrack -> "Arrêt en fin de titre"
        is SleepTimerState.At -> "Arrêt dans ${remaining ?: 0} min"
    }
    FilterChip(state != SleepTimerState.Off, onClick = open, label = { Text(label) }, modifier = Modifier.semantics { contentDescription = "Minuterie de sommeil : $label" })
}

@Composable
private fun SleepTimerDialog(timer: SleepTimer, close: () -> Unit) {
    val state by timer.state.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Minuterie de sommeil") },
        text = {
            Column {
                Text("La lecture se met en pause automatiquement, même écran verrouillé.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(15, 30, 45, 60).forEach { minutes -> TextButton(onClick = { timer.startMinutes(minutes); close() }) { Text("Dans $minutes minutes") } }
                TextButton(onClick = { timer.stopAtEndOfTrack(); close() }) { Text("À la fin du titre") }
            }
        },
        confirmButton = { if (state != SleepTimerState.Off) TextButton(onClick = { timer.cancel(); close() }) { Text("Désactiver la minuterie") } },
        dismissButton = { TextButton(onClick = close) { Text("Fermer") } },
    )
}
