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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PulseNavigation(model: MusicViewModel, allowed: Boolean, requestPermission: () -> Unit) {
    PulseBackdrop { BoxWithConstraints { PulseNavigationContent(model, allowed, requestPermission, maxWidth >= 600.dp) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PulseNavigationContent(model: MusicViewModel, allowed: Boolean, requestPermission: () -> Unit, wide: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val tracks by model.tracks.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val player by model.player.state.collectAsStateWithLifecycle()
    val scanning by model.scanning.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    val notice by model.notice.collectAsStateWithLifecycle()
    val moods by model.moods.collectAsStateWithLifecycle()
    var moodPicker by remember { mutableStateOf<Track?>(null) }
    var actions by remember { mutableStateOf<Track?>(null) }
    var playlistPicker by remember { mutableStateOf<Track?>(null) }
    val destinations = listOf("home" to "Accueil", "library" to "Musique", "search" to "Recherche", "playlists" to "Playlists")
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(error, player.error) {
        (error ?: player.error)?.let { snackbar.showSnackbar(it); model.error.value = null; model.player.clearError() }
    }
    LaunchedEffect(notice) { notice?.let { snackbar.showSnackbar(it); model.notice.value = null } }
    fun navigate(target: String) { nav.navigate(target) { launchSingleTop = true; popUpTo("home") { saveState = true }; restoreState = true } }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), title = { Text(when (route) { "player" -> "En écoute"; "statistics" -> "Vos écoutes"; "settings" -> "Paramètres"; "equalizer" -> "Égaliseur"; else -> "Pulse Music" }, modifier = Modifier.semantics { heading() }) },
            navigationIcon = { if (route in listOf("player", "statistics", "settings", "equalizer")) IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Default.ArrowBack, "Retour") } },
            actions = { if (route !in listOf("player", "settings")) IconButton(onClick = { nav.navigate("settings") }) { Icon(Icons.Default.Settings, "Paramètres") } }) },
        bottomBar = {
            if (route != "player") Column {
                if (player.trackId != null) MiniPlayer(player, model.player) { nav.navigate("player") }
                if (!wide) NavigationBar(containerColor = Color(0xFF211D36)) {
                    destinations.forEachIndexed { index, (target, label) ->
                        NavigationBarItem(selected = route == target, onClick = { navigate(target) }, icon = {
                            Icon(when (index) { 0 -> Icons.Default.Home; 1 -> Icons.Default.List; 2 -> Icons.Default.Search; else -> Icons.Default.Favorite }, label)
                        }, label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) })
                    }
                }
            }
        },
    ) { padding ->
        Row(Modifier.padding(padding)) {
        if (wide && route != "player") NavigationRail(containerColor = Color.Transparent) {
            destinations.forEachIndexed { index, (target, label) -> NavigationRailItem(selected = route == target, onClick = { navigate(target) }, icon = { Icon(when(index) { 0 -> Icons.Default.Home; 1 -> Icons.Default.List; 2 -> Icons.Default.Search; else -> Icons.Default.Favorite }, null) }, label = { Text(label) }) }
        }
        NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
            composable("home") {
                val stats by model.statistics.collectAsStateWithLifecycle()
                val byId = remember(tracks) { tracks.associateBy { it.trackId } }
                val recent = stats.sortedByDescending { it.lastPlayed }.mapNotNull { byId[it.trackId] }.take(12)
                var mood by rememberSaveable { mutableStateOf<String?>(null) }
                val mixIds = remember(moods, mood) { moods.filter { it.mood == mood }.map { it.trackId }.toSet() }
                val shown = if (mood == null) (if (recent.isEmpty()) tracks.take(20) else recent) else tracks.filter { it.trackId in mixIds }
                MusicList(shown, favorites, player, allowed, scanning,
                    { model.player.play(if (mood != null) shown else if (recent.isEmpty()) tracks else recent, it.trackId) }, model::favorite, { actions = it },
                    header = {
                        Text("Votre musique.\nVotre univers.", style = MaterialTheme.typography.headlineLarge)
                        val count = tracks.count { it.available }
                        Text("Sur ce téléphone · $count ${if(count==1) "titre" else "titres"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PermissionPanel(allowed, scanning, requestPermission, { model.refresh() })
                        tracks.firstOrNull { it.available }?.let { next -> FeaturedTrack(next, allowed && player.connected) { model.player.play(tracks, next.trackId) } }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { nav.navigate("statistics") }) { Text("Vos écoutes") }
                            OutlinedButton(onClick = { navigate("library") }) { Text("Bibliothèque") }
                        }
                        val albums = remember(tracks) { tracks.filter { it.available }.groupBy { "${it.sourceId}:${it.artworkUri ?: it.artist}:${it.album}" }.values.toList() }
                        if (albums.isNotEmpty()) {
                            Text("Votre collection", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(albums.take(12)) { album -> AlbumRecord(album.first(), album.size, { model.openAlbum.value = "${album.first().sourceId}:${album.first().artworkUri ?: album.first().artist}:${album.first().album}"; navigate("library") }) } }
                        }
                        Text("Mix selon l’humeur", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Calme", "Énergie", "Concentration", "Entraînement").forEach { value -> FilterChip(mood == value, onClick = { mood = if(mood == value) null else value }, label = { Text(value) }) } }
                        if (mood != null && shown.isEmpty()) Text("Classez vos titres depuis leur menu d’actions pour composer ce mix.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(mood ?: if (recent.isEmpty()) "À écouter" else "Dernières écoutes", style = MaterialTheme.typography.titleLarge)
                    })
            }
            composable("library") {
                var filter by rememberSaveable { mutableStateOf("Titres") }
                var group by rememberSaveable { mutableStateOf<String?>(null) }
                val requestedAlbum by model.openAlbum.collectAsStateWithLifecycle()
                LaunchedEffect(requestedAlbum) { requestedAlbum?.let { filter = "Albums"; group = it; model.openAlbum.value = null } }
                fun groupKey(track: Track) = if (filter == "Albums") "${track.sourceId}:${track.artworkUri ?: track.artist}:${track.album}" else track.artist
                val filtered = tracks.filter { (filter != "Favoris" || it.trackId in favorites) && (group == null || groupKey(it) == group) }
                val grouped = (filter == "Albums" || filter == "Artistes") && group == null
                if (grouped && filter == "Albums") AlbumCollection(tracks, { group = it }) {
                    LibraryFilters(filter, { filter = it; group = null })
                    PermissionPanel(allowed, scanning, requestPermission, { model.refresh() })
                } else if (grouped) {
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { LibraryFilters(filter, { filter = it; group = null }) }
                        item { PermissionPanel(allowed, scanning, requestPermission, { model.refresh() }) }
                        if (tracks.isEmpty()) item { EmptyState("Votre bibliothèque vous attend", "Ajoutez des fichiers musicaux au téléphone, puis actualisez.") }
                        items(tracks.groupBy(::groupKey).entries.sortedBy { if (filter == "Albums") it.value.first().album else it.key }, key = { it.key }) { (key, values) ->
                            if (filter == "Albums") AlbumRecord(values.first(), values.size, { group = key }, Modifier.fillMaxWidth())
                            else ListItem(headlineContent = { Text(key) }, colors = ListItemDefaults.colors(containerColor = Color.Transparent), supportingContent = { Text("${values.size} titres") }, leadingContent = { Artwork(values.first().artworkUri, Modifier.size(56.dp), values.first().contentUri) }, modifier = Modifier.clickable { group = key })
                        }
                    }
                } else MusicList(filtered, favorites, player, allowed, scanning, { model.player.play(filtered, it.trackId) }, model::favorite, { actions = it }, header = {
                    Text(if (group == null) "Bibliothèque" else if (filter == "Albums") filtered.firstOrNull()?.album ?: "Album" else group.orEmpty(), style = MaterialTheme.typography.headlineMedium)
                    LibraryFilters(filter, { filter = it; group = null })
                    if (group != null) TextButton(onClick = { group = null }) { Text("Tous les ${filter.lowercase()}") }
                    PermissionPanel(allowed, scanning, requestPermission, { model.refresh() })
                })
            }
            composable("search") {
                val query by model.query.collectAsStateWithLifecycle()
                val results by model.results.collectAsStateWithLifecycle()
                MusicList(results, favorites, player, allowed, scanning, { model.player.play(results, it.trackId) }, model::favorite, { actions = it }, header = {
                    Text("Retrouvez un morceau", style = MaterialTheme.typography.headlineMedium)
                    OutlinedTextField(query, { model.query.value = it }, Modifier.fillMaxWidth(), label = { Text("Titre, artiste ou album") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
                    if (!allowed) PermissionPanel(false, scanning, requestPermission, { model.refresh() })
                    if (results.size == 500) Text("500 résultats affichés. Précisez votre recherche.")
                }, emptyTitle = if (query.isBlank()) "Toute votre musique" else "Aucun résultat", emptyDetail = "La recherche porte sur les titres, artistes et albums présents dans votre bibliothèque.")
            }
            composable("playlists") { PlaylistsScreen(model, playlists, favorites, player, allowed, { actions = it }) }
            composable("player") { PlayerScreen(model, player, tracks, allowed) }
            composable("statistics") { StatisticsScreen(model, tracks) }
            composable("equalizer") { EqualizerScreen(model) }
            composable("settings") { SettingsScreen(model, allowed, requestPermission) { nav.navigate("equalizer") } }
        }
        }
    }
    actions?.let { track -> ModalBottomSheet(onDismissRequest = { actions = null }) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { model.player.add(track); actions = null }, enabled = allowed && track.available && player.connected) { Text("Ajouter à la file d’attente") }
            TextButton(onClick = { playlistPicker = track; actions = null }) { Text("Ajouter à une playlist") }
            TextButton(onClick = { moodPicker = track; actions = null }) { Text("Classer dans un mix d’humeur") }
        }
    } }
    playlistPicker?.let { track -> AlertDialog(onDismissRequest = { playlistPicker = null }, title = { Text("Choisir une playlist") }, text = {
        LazyColumn { if (playlists.isEmpty()) item { Text("Créez d’abord une playlist dans l’onglet Playlists.") }
            items(playlists) { playlist -> TextButton(onClick = { model.add(playlist.playlistId, track.trackId); playlistPicker = null }) { Text(playlist.name) } }
        }
    }, confirmButton = { TextButton(onClick = { playlistPicker = null }) { Text("Fermer") } }) }
    moodPicker?.let { track -> AlertDialog(onDismissRequest = { moodPicker = null }, title = { Text("Humeurs de ce titre") }, text = {
        Column { Text(track.title); listOf("Calme", "Énergie", "Concentration", "Entraînement").forEach { mood -> FilterChip(moods.any { it.trackId == track.trackId && it.mood == mood }, onClick = { model.mood(track.trackId, mood) }, label = { Text(mood) }) } }
    }, confirmButton = { TextButton(onClick = { moodPicker = null }) { Text("Fermer") } }) }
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

@Composable private fun StatisticsScreen(model: MusicViewModel, tracks: List<Track>) {
    val stats by model.statistics.collectAsStateWithLifecycle()
    val byId = remember(tracks) { tracks.associateBy { it.trackId } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Votre histoire en musique", style = MaterialTheme.typography.headlineMedium) }
        item { Text("${stats.sumOf { it.plays }} écoutes · ${duration(stats.sumOf { it.listenedMs })} écoutées", style = MaterialTheme.typography.titleLarge) }
        item { Text("Une écoute est comptée après 30 secondes réellement jouées, ou la moitié du titre s’il dure moins d’une minute. Les pauses et déplacements dans le morceau ne comptent pas.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (stats.isEmpty()) item { EmptyState("L’histoire commence à la première écoute", "Votre historique reste enregistré uniquement sur ce téléphone.") }
        item { Text("Titres les plus écoutés", style = MaterialTheme.typography.titleLarge) }
        items(stats, key = { it.trackId }) { stat ->
            val track = byId[stat.trackId]
            ListItem(headlineContent = { Text(track?.title ?: "Morceau indisponible") }, supportingContent = { Text("${stat.plays} écoutes · ${duration(stat.listenedMs)} · ${java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(stat.lastPlayed))}") })
        }
        item { Text("Artistes les plus écoutés", style = MaterialTheme.typography.titleLarge) }
        val artists = stats.groupBy { stat -> byId[stat.trackId]?.artist ?: "Artiste inconnu" }.entries.sortedByDescending { it.value.sumOf { value -> value.plays } }
        items(artists) { (name, values) -> ListItem(headlineContent = { Text(name) }, supportingContent = { Text("${values.sumOf { it.plays }} écoutes · ${duration(values.sumOf { it.listenedMs })}") }) }
    }
}
