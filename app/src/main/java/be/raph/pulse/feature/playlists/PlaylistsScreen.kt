package be.raph.pulse.feature.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import be.raph.pulse.core.designsystem.EmptyState
import be.raph.pulse.core.designsystem.PlaylistIcon
import be.raph.pulse.core.designsystem.TrackRow
import be.raph.pulse.core.model.countLabel
import be.raph.pulse.data.database.Track
import be.raph.pulse.feature.MusicViewModel
import be.raph.pulse.feature.common.LibraryAccess
import be.raph.pulse.feature.common.PlayAllRow
import be.raph.pulse.playback.PlayerState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistsScreen(model: MusicViewModel, access: LibraryAccess, player: PlayerState, more: (Track) -> Unit) {
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val selected by model.selectedPlaylist.collectAsStateWithLifecycle()
    val tracks by model.playlistTracks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var delete by remember { mutableStateOf(false) }
    val playlist = playlists.find { it.playlistId == selected }
    val enabled = access.allowed && player.connected
    BackHandler(enabled = selected != null) { model.selectedPlaylist.value = null }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(playlist?.name ?: "Vos playlists", style = MaterialTheme.typography.headlineMedium)
                if (playlist == null) {
                    Button(onClick = { name = ""; editing = true }) {
                        Icon(Icons.Default.Add, null)
                        Text("Créer une playlist")
                    }
                } else {
                    Text(countLabel(tracks.size, "titre", "titres"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { model.selectedPlaylist.value = null }) { Text("Toutes les playlists") }
                    PlayAllRow(tracks, enabled) { shuffle -> model.player.playAll(tracks, shuffle) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { name = playlist.name; editing = true }) { Text("Renommer") }
                        TextButton(onClick = { delete = true }) { Text("Supprimer") }
                    }
                }
            }
        }
        if (playlist == null) {
            if (playlists.isEmpty()) item { EmptyState("Composez votre première sélection", "Créez une playlist, puis ajoutez des morceaux depuis leurs menus d’actions.") }
            items(playlists, key = { it.playlistId }) { value ->
                ListItem(
                    headlineContent = { Text(value.name) },
                    leadingContent = { Icon(PlaylistIcon, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(onClickLabel = "Ouvrir la playlist ${value.name}") { model.selectedPlaylist.value = value.playlistId },
                )
            }
        } else {
            if (tracks.isEmpty()) item { EmptyState("Cette playlist est vide", "Ajoutez des morceaux depuis la bibliothèque.") }
            items(tracks, key = { it.trackId }) { track ->
                Column {
                    TrackRow(track, track.trackId in favorites, player.trackId == track.trackId, enabled, { model.player.play(tracks, track.trackId) }, { model.favorite(track.trackId) }, { more(track) })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { model.move(playlist.playlistId, track.trackId, -1) }, enabled = tracks.first() != track) { Icon(Icons.Default.KeyboardArrowUp, "Monter ${track.title}") }
                        IconButton(onClick = { model.move(playlist.playlistId, track.trackId, 1) }, enabled = tracks.last() != track) { Icon(Icons.Default.KeyboardArrowDown, "Descendre ${track.title}") }
                        IconButton(onClick = { model.remove(playlist.playlistId, track.trackId) }) { Icon(Icons.Default.Close, "Retirer ${track.title} de la playlist") }
                    }
                }
            }
        }
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(if (playlist == null) "Nouvelle playlist" else "Renommer la playlist") },
            text = { OutlinedTextField(name, { name = it.take(200) }, label = { Text("Nom") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { model.savePlaylist(playlist?.playlistId, name); editing = false }, enabled = name.isNotBlank()) { Text("Enregistrer") } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Annuler") } },
        )
    }
    if (delete && playlist != null) {
        AlertDialog(
            onDismissRequest = { delete = false },
            title = { Text("Supprimer cette playlist ?") },
            text = { Text("Les fichiers musicaux restent sur le téléphone.") },
            confirmButton = { TextButton(onClick = { model.deletePlaylist(playlist.playlistId); delete = false }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { delete = false }) { Text("Annuler") } },
        )
    }
}
