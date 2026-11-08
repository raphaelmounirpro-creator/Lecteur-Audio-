package be.raph.pulse.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import be.raph.pulse.core.designsystem.*
import be.raph.pulse.data.database.*
import be.raph.pulse.feature.MusicViewModel
import be.raph.pulse.playback.PlayerState

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PulseNavigation(model: MusicViewModel, allowed: Boolean, requestPermission: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val tracks by model.tracks.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val player by model.player.state.collectAsStateWithLifecycle()
    val scanning by model.scanning.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var actions by remember { mutableStateOf<Track?>(null) }
    var playlistPicker by remember { mutableStateOf<Track?>(null) }
    val destinations = listOf("home" to "Accueil", "library" to "Musique", "search" to "Recherche", "playlists" to "Playlists")
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(error, player.error) {
        (error ?: player.error)?.let { snackbar.showSnackbar(it); model.error.value = null; model.player.clearError() }
    }
    fun navigate(target: String) { nav.navigate(target) { launchSingleTop = true; popUpTo("home") { saveState = true }; restoreState = true } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text(when (route) { "player" -> "En écoute"; "statistics" -> "Vos écoutes"; "settings" -> "Paramètres"; else -> "Pulse Music" }) },
            navigationIcon = { if (route in listOf("player", "statistics", "settings")) IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Default.ArrowBack, "Retour") } },
            actions = { if (route !in listOf("player", "settings")) IconButton(onClick = { nav.navigate("settings") }) { Icon(Icons.Default.Settings, "Paramètres") } }) },
        bottomBar = {
            if (route != "player") Column {
                if (player.trackId != null) MiniPlayer(player, model.player) { nav.navigate("player") }
                NavigationBar {
                    destinations.forEachIndexed { index, (target, label) ->
                        NavigationBarItem(selected = route == target, onClick = { navigate(target) }, icon = {
                            Icon(when (index) { 0 -> Icons.Default.Home; 1 -> Icons.Default.List; 2 -> Icons.Default.Search; else -> Icons.Default.Favorite }, label)
                        }, label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                val stats by model.statistics.collectAsStateWithLifecycle()
                val recent = stats.sortedByDescending { it.lastPlayed }.mapNotNull { stat -> tracks.find { it.trackId == stat.trackId } }.take(12)
                MusicList(if (recent.isEmpty()) tracks.take(20) else recent, favorites, player, allowed, scanning,
                    { model.player.play(if (recent.isEmpty()) tracks else recent, it.trackId) }, model::favorite, { actions = it },
                    header = {
                        Text("Votre musique,\nà votre rythme.", style = MaterialTheme.typography.headlineLarge)
                        Text("Sur ce téléphone · ${tracks.count { it.available }} titres", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PermissionPanel(allowed, scanning, requestPermission, model::refresh)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { nav.navigate("statistics") }) { Text("Vos écoutes") }
                            OutlinedButton(onClick = { navigate("library") }) { Text("Bibliothèque") }
                        }
                        Text(if (recent.isEmpty()) "À découvrir chez vous" else "Dernières écoutes", style = MaterialTheme.typography.titleLarge)
                    })
            }
            composable("library") {
                var filter by rememberSaveable { mutableStateOf("Titres") }
                var group by rememberSaveable { mutableStateOf<String?>(null) }
                fun groupKey(track: Track) = if (filter == "Albums") "${track.sourceId}:${track.artworkUri ?: track.artist}:${track.album}" else track.artist
                val filtered = tracks.filter { (filter != "Favoris" || it.trackId in favorites) && (group == null || groupKey(it) == group) }
                val grouped = (filter == "Albums" || filter == "Artistes") && group == null
                if (grouped) {
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { LibraryFilters(filter, { filter = it; group = null }) }
                        item { PermissionPanel(allowed, scanning, requestPermission, model::refresh) }
                        if (tracks.isEmpty()) item { EmptyState("Votre bibliothèque vous attend", "Ajoutez des fichiers musicaux au téléphone, puis actualisez.") }
                        items(tracks.groupBy(::groupKey).entries.sortedBy { if (filter == "Albums") it.value.first().album else it.key }, key = { it.key }) { (key, values) ->
                            ListItem(headlineContent = { Text(if (filter == "Albums") values.first().album else key) }, supportingContent = { Text("${values.size} titres") }, leadingContent = { Artwork(values.first().artworkUri, Modifier.size(56.dp)) }, modifier = Modifier.clickable { group = key })
                        }
                    }
                } else MusicList(filtered, favorites, player, allowed, scanning, { model.player.play(filtered, it.trackId) }, model::favorite, { actions = it }, header = {
                    Text(if (group == null) "Bibliothèque" else if (filter == "Albums") filtered.firstOrNull()?.album ?: "Album" else group.orEmpty(), style = MaterialTheme.typography.headlineMedium)
                    LibraryFilters(filter, { filter = it; group = null })
                    if (group != null) TextButton(onClick = { group = null }) { Text("Tous les ${filter.lowercase()}") }
                    PermissionPanel(allowed, scanning, requestPermission, model::refresh)
                })
            }
            composable("search") {
                val query by model.query.collectAsStateWithLifecycle()
                val results by model.results.collectAsStateWithLifecycle()
                MusicList(results, favorites, player, allowed, scanning, { model.player.play(results, it.trackId) }, model::favorite, { actions = it }, header = {
                    Text("Retrouvez un morceau", style = MaterialTheme.typography.headlineMedium)
                    OutlinedTextField(query, { model.query.value = it }, Modifier.fillMaxWidth(), label = { Text("Titre, artiste ou album") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
                    if (!allowed) PermissionPanel(false, scanning, requestPermission, model::refresh)
                }, emptyTitle = if (query.isBlank()) "Toute votre musique" else "Aucun résultat", emptyDetail = "La recherche porte sur les titres, artistes et albums présents dans votre bibliothèque.")
            }
            composable("playlists") { PlaylistsScreen(model, playlists, favorites, player, allowed, { actions = it }) }
            composable("player") { PlayerScreen(model, player, tracks, allowed) }
            composable("statistics") { StatisticsScreen(model, tracks) }
            composable("settings") {
                val restore by model.restoreQueue.collectAsStateWithLifecycle()
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    item { Text("Votre musique reste ici", style = MaterialTheme.typography.headlineMedium) }
                    item { Text("Pulse Music fonctionne hors ligne, sans compte, publicité ni collecte de données. Aucun accès réseau n’est demandé.", style = MaterialTheme.typography.bodyLarge) }
                    item { ListItem(headlineContent = { Text("Retrouver la file au démarrage") }, supportingContent = { Text("La lecture reprend uniquement sur votre demande.") }, trailingContent = { Switch(restore, model::setRestore) }) }
                    item { PermissionPanel(allowed, scanning, requestPermission, model::refresh) }
                    item { Text("Bibliothèque locale", style = MaterialTheme.typography.titleLarge); Text("Les fichiers absents restent référencés dans vos favoris et playlists. Une nouvelle analyse permet de retrouver un fichier identique déplacé.") }
                    item { Text("NAS personnel", style = MaterialTheme.typography.titleLarge); Text("Prévu pour une version ultérieure via OpenSubsonic. Aucun serveur n’est requis pour cette version.") }
                    item { Text("Pulse Music · 0.1.0", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
    actions?.let { track -> ModalBottomSheet(onDismissRequest = { actions = null }) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { model.player.add(track); actions = null }, enabled = allowed && track.available && player.connected) { Text("Ajouter à la file d’attente") }
            TextButton(onClick = { playlistPicker = track; actions = null }) { Text("Ajouter à une playlist") }
        }
    } }
    playlistPicker?.let { track -> AlertDialog(onDismissRequest = { playlistPicker = null }, title = { Text("Choisir une playlist") }, text = {
        LazyColumn { if (playlists.isEmpty()) item { Text("Créez d’abord une playlist dans l’onglet Playlists.") }
            items(playlists) { playlist -> TextButton(onClick = { model.add(playlist.playlistId, track.trackId); playlistPicker = null }) { Text(playlist.name) } }
        }
    }, confirmButton = { TextButton(onClick = { playlistPicker = null }) { Text("Fermer") } }) }
}

@Composable private fun PermissionPanel(allowed: Boolean, scanning: Boolean, request: () -> Unit, refresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!allowed) Text("Autorisez l’accès à l’audio pour retrouver les morceaux du téléphone. Vous pouvez modifier ce choix dans les paramètres Android.")
        Button(onClick = if (allowed) refresh else request, enabled = !scanning) { Text(if (!allowed) "Autoriser la musique" else if (scanning) "Analyse en cours…" else "Actualiser la musique") }
        if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable private fun LibraryFilters(selected: String, select: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Titres", "Albums", "Artistes", "Favoris").forEach { value -> FilterChip(selected == value, onClick = { select(value) }, label = { Text(value) }) }
    }
}

@Composable private fun MusicList(tracks: List<Track>, favorites: List<String>, player: PlayerState, allowed: Boolean, scanning: Boolean,
    play: (Track) -> Unit, favorite: (String) -> Unit, more: (Track) -> Unit, header: @Composable () -> Unit,
    emptyTitle: String = "Aucun morceau pour le moment", emptyDetail: String = "Ajoutez de la musique sur ce téléphone, puis actualisez la bibliothèque.") {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { header() } }
        if (tracks.isEmpty() && !scanning) item { EmptyState(emptyTitle, emptyDetail) }
        items(tracks, key = { it.trackId }) { track -> TrackRow(track, track.trackId in favorites, player.trackId == track.trackId, allowed && player.connected, { play(track) }, { favorite(track.trackId) }, { more(track) }) }
    }
}

@Composable private fun PlaylistsScreen(model: MusicViewModel, playlists: List<Playlist>, favorites: List<String>, player: PlayerState, allowed: Boolean, more: (Track) -> Unit) {
    val selected by model.selectedPlaylist.collectAsStateWithLifecycle()
    val tracks by model.playlistTracks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var delete by remember { mutableStateOf(false) }
    val playlist = playlists.find { it.playlistId == selected }
    if (selected != null) androidx.activity.compose.BackHandler { model.selectedPlaylist.value = null }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(playlist?.name ?: "Vos playlists", style = MaterialTheme.typography.headlineMedium)
            if (playlist == null) Button(onClick = { name = ""; editing = true }) { Icon(Icons.Default.Add, null); Text("Créer une playlist") }
            else {
                TextButton(onClick = { model.selectedPlaylist.value = null }) { Text("Toutes les playlists") }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { tracks.firstOrNull { it.available }?.let { model.player.play(tracks, it.trackId) } }, enabled = allowed && player.connected && tracks.any { it.available }) { Text("Lire") }
                    TextButton(onClick = { name = playlist.name; editing = true }) { Text("Renommer") }
                    TextButton(onClick = { delete = true }) { Text("Supprimer") }
                }
            }
        }
        if (playlist == null) {
            if (playlists.isEmpty()) item { EmptyState("Composez votre première sélection", "Créez une playlist, puis ajoutez des morceaux depuis leurs menus d’actions.") }
            items(playlists, key = { it.playlistId }) { value -> ListItem(headlineContent = { Text(value.name) }, leadingContent = { Icon(Icons.Default.List, null) }, modifier = Modifier.clickable { model.selectedPlaylist.value = value.playlistId }) }
        } else {
            if (tracks.isEmpty()) item { EmptyState("Cette playlist est vide", "Ajoutez des morceaux depuis la bibliothèque.") }
            items(tracks, key = { it.trackId }) { track ->
                Column {
                    TrackRow(track, track.trackId in favorites, player.trackId == track.trackId, allowed && player.connected, { model.player.play(tracks, track.trackId) }, { model.favorite(track.trackId) }, { more(track) })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { model.move(playlist.playlistId, track.trackId, -1) }, enabled = tracks.first() != track) { Icon(Icons.Default.KeyboardArrowUp, "Monter le morceau") }
                        IconButton(onClick = { model.move(playlist.playlistId, track.trackId, 1) }, enabled = tracks.last() != track) { Icon(Icons.Default.KeyboardArrowDown, "Descendre le morceau") }
                        IconButton(onClick = { model.remove(playlist.playlistId, track.trackId) }) { Icon(Icons.Default.Close, "Retirer de la playlist") }
                    }
                }
            }
        }
    }
    if (editing) AlertDialog(onDismissRequest = { editing = false }, title = { Text(if (playlist == null) "Nouvelle playlist" else "Renommer la playlist") }, text = {
        OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true)
    }, confirmButton = { TextButton(onClick = { model.savePlaylist(playlist?.playlistId, name); editing = false }, enabled = name.isNotBlank()) { Text("Enregistrer") } }, dismissButton = { TextButton(onClick = { editing = false }) { Text("Annuler") } })
    if (delete && playlist != null) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Supprimer cette playlist ?") }, text = { Text("Les fichiers musicaux restent sur le téléphone.") }, confirmButton = { TextButton(onClick = { model.deletePlaylist(playlist.playlistId); delete = false }) { Text("Supprimer") } }, dismissButton = { TextButton(onClick = { delete = false }) { Text("Annuler") } })
}

@Composable private fun PlayerScreen(model: MusicViewModel, state: PlayerState, tracks: List<Track>, allowed: Boolean) {
    val track = tracks.find { it.trackId == state.trackId }
    var dragging by remember { mutableStateOf<Float?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (state.trackId == null) item { EmptyState("Choisissez votre prochain morceau", "Lancez la lecture depuis la bibliothèque.") }
        else {
            item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Artwork(track?.artworkUri, Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f)) } }
            item { Text(state.title, style = MaterialTheme.typography.headlineMedium); Text(state.artist, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                Slider(value = dragging ?: state.positionMs.toFloat().coerceIn(0f, state.durationMs.toFloat().coerceAtLeast(1f)), onValueChange = { dragging = it }, onValueChangeFinished = { dragging?.let { model.player.seek(it.toLong()) }; dragging = null }, valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f), enabled = allowed && state.durationMs > 0)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(duration(state.positionMs)); Text(duration(state.durationMs)) }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = model.player::previous, enabled = allowed && state.connected) { Text("Précédent") }
                    FilledIconButton(onClick = model.player::toggle, modifier = Modifier.size(64.dp), enabled = allowed && state.connected) { Icon(if (state.playing) PauseIcon else Icons.Default.PlayArrow, if (state.playing) "Pause" else "Lire", Modifier.size(36.dp)) }
                    TextButton(onClick = model.player::next, enabled = allowed && state.connected) { Text("Suivant") }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(state.shuffle, onClick = model.player::shuffle, label = { Text("Aléatoire") })
                    FilterChip(state.repeat != 0, onClick = model.player::repeat, label = { Text(when (state.repeat) { 1 -> "Répéter le titre"; 2 -> "Répéter la file"; else -> "Sans répétition" }) })
                }
            }
            item { Text("File d’attente · ${state.queue.size}", style = MaterialTheme.typography.titleLarge) }
            items(state.queue.withIndex().toList(), key = { it.index }) { (index, item) ->
                Column {
                    Text(item.second, color = if (index == state.index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { model.player.move(index, -1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Monter dans la file") }
                        IconButton(onClick = { model.player.move(index, 1) }, enabled = index < state.queue.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Descendre dans la file") }
                        IconButton(onClick = { model.player.remove(index) }) { Icon(Icons.Default.Close, "Retirer de la file") }
                    }
                }
            }
        }
    }
}

@Composable private fun StatisticsScreen(model: MusicViewModel, tracks: List<Track>) {
    val stats by model.statistics.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Votre histoire en musique", style = MaterialTheme.typography.headlineMedium) }
        item { Text("${stats.sumOf { it.plays }} écoutes · ${duration(stats.sumOf { it.listenedMs })} écoutées", style = MaterialTheme.typography.titleLarge) }
        item { Text("Une écoute est comptée après 30 secondes réellement jouées, ou la moitié du titre s’il dure moins d’une minute. Les pauses et déplacements dans le morceau ne comptent pas.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (stats.isEmpty()) item { EmptyState("L’histoire commence à la première écoute", "Votre historique reste enregistré uniquement sur ce téléphone.") }
        item { Text("Titres les plus écoutés", style = MaterialTheme.typography.titleLarge) }
        items(stats, key = { it.trackId }) { stat ->
            val track = tracks.find { it.trackId == stat.trackId }
            ListItem(headlineContent = { Text(track?.title ?: "Morceau indisponible") }, supportingContent = { Text("${stat.plays} écoutes · ${duration(stat.listenedMs)} · ${java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(stat.lastPlayed))}") })
        }
        item { Text("Artistes les plus écoutés", style = MaterialTheme.typography.titleLarge) }
        val artists = stats.groupBy { stat -> tracks.find { it.trackId == stat.trackId }?.artist ?: "Artiste inconnu" }.entries.sortedByDescending { it.value.sumOf { value -> value.plays } }
        items(artists) { (name, values) -> ListItem(headlineContent = { Text(name) }, supportingContent = { Text("${values.sumOf { it.plays }} écoutes · ${duration(values.sumOf { it.listenedMs })}") }) }
    }
}
