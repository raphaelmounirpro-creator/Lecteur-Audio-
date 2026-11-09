package be.raph.pulse.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import be.raph.pulse.core.designsystem.*
import be.raph.pulse.core.model.EqualizerSettings
import be.raph.pulse.data.database.Track
import be.raph.pulse.feature.MusicViewModel
import be.raph.pulse.playback.PlayerState
import kotlin.math.roundToInt

@Composable internal fun FeaturedTrack(track: Track, enabled: Boolean, play: () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth()) {
        Row(Modifier.background(Brush.linearGradient(listOf(Color(0xFF7136A7).copy(alpha=.6f),Color(0xFF325E91).copy(alpha=.45f)))).padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("À portée d’écoute",style=MaterialTheme.typography.titleLarge)
                Text(track.title,style=MaterialTheme.typography.titleMedium,maxLines=2)
                Text(track.artist,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                FilledIconButton(onClick=play,enabled=enabled,modifier=Modifier.size(52.dp)) { Icon(Icons.Default.PlayArrow,"Lire ${track.title}") }
            }
            Artwork(track.artworkUri,Modifier.size(88.dp),track.contentUri,track.scanStamp)
        }
    }
}

@Composable internal fun AlbumCollection(tracks: List<Track>, open: (String)->Unit, header: @Composable ()->Unit) {
    val albums=remember(tracks) { tracks.groupBy { "${it.sourceId}:${it.artworkUri ?: it.artist}:${it.album}" }.entries.sortedBy { it.value.first().album } }
    LazyVerticalGrid(GridCells.Adaptive(156.dp),Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item(span={ GridItemSpan(maxLineSpan) }) { Column(verticalArrangement=Arrangement.spacedBy(12.dp)) { header(); Text("Collection de vinyles",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.semantics { heading() }) } }
        if(albums.isEmpty()) item(span={ GridItemSpan(maxLineSpan) }) { EmptyState("Votre collection vous attend","Les albums de votre téléphone apparaîtront ici après l’analyse.") }
        items(albums,key={ it.key }) { (key,album) -> GlassSurface { AlbumRecord(album.first(),album.size,{ open(key) },Modifier.fillMaxWidth()) } }
    }
}

@Composable internal fun SettingsScreen(model: MusicViewModel, allowed: Boolean, request: ()->Unit, equalizer: ()->Unit) {
    val restore by model.restoreQueue.collectAsStateWithLifecycle()
    val busy by model.backupBusy.collectAsStateWithLifecycle()
    val scanning by model.scanning.collectAsStateWithLifecycle()
    val scan by model.scanReport.collectAsStateWithLifecycle()
    var playlistsOnly by rememberSaveable { mutableStateOf(false) }
    var pendingImport by rememberSaveable { mutableStateOf<String?>(null) }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { model.exportBackup(it,playlistsOnly) } }
    val restoreFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport=uri?.toString() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=20.dp),contentPadding=PaddingValues(bottom=28.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        item { Text("À votre mesure",style=MaterialTheme.typography.headlineMedium) }
        item { GlassSurface { ListItem(colors=ListItemDefaults.colors(containerColor=Color.Transparent),headlineContent={ Text("Retrouver la file au démarrage") },supportingContent={ Text("La lecture reprend uniquement sur votre demande.") },trailingContent={ Switch(restore,model::setRestore,modifier=Modifier.semantics { contentDescription="Retrouver la file au démarrage" }) }) } }
        item { OutlinedButton(onClick=equalizer) { Text("Égaliseur et profils audio") } }
        item {
            Text("Sauvegardes locales",style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics { heading() })
            Text("Exportez vos playlists seules ou sauvegardez aussi favoris, humeurs, écoutes et réglages. Les fichiers audio et la file de lecture ne sont pas inclus.",color=MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(onClick={ playlistsOnly=false; export.launch("Pulse-Music-sauvegarde.json") },enabled=!busy) { Text("Tout sauvegarder") }
                OutlinedButton(onClick={ playlistsOnly=true; export.launch("Pulse-Music-playlists.json") },enabled=!busy) { Text("Exporter les playlists") }
                OutlinedButton(onClick={ restoreFile.launch(arrayOf("application/json","text/plain","application/octet-stream")) },enabled=!busy) { Text("Importer une sauvegarde") }
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription="Opération de sauvegarde en cours" })
        }
        item {
            Text("Bibliothèque",style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics { heading() })
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(onClick={ if(allowed) model.refresh() else request() },enabled=!scanning) { Text(if(allowed) "Actualiser" else "Autoriser la musique") }
                OutlinedButton(onClick={ model.refresh(true) },enabled=allowed && !scanning) { Text("Analyse complète") }
            }
            Text("L’analyse complète relit le contenu des fichiers. Elle est utile après un remplacement ou une modification non détectée par Android.",color=MaterialTheme.colorScheme.onSurfaceVariant)
            scan?.let { report ->
                Text("${report.tracks.size} titres lus · ${report.reusedFingerprints} empreintes réutilisées · ${report.issues.size} fichiers ignorés")
                report.issues.take(30).forEach { Text("${it.name} : ${it.reason}",style=MaterialTheme.typography.bodySmall) }
                if(report.issues.size>30) Text("Seuls les 30 premiers problèmes sont affichés.")
            }
        }
        item { Text("Confidentialité",style=MaterialTheme.typography.titleLarge); Text("Hors ligne, sans compte, publicité ni collecte. Les fichiers de sauvegarde peuvent contenir votre historique d’écoute : choisissez vous-même leur emplacement.") }
        item { Text("Pulse Music · 0.2.0 · licence MIT",color=MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    pendingImport?.let { value -> AlertDialog(onDismissRequest={ pendingImport=null },title={ Text("Fusionner cette sauvegarde ?") },text={ Text("Vos données actuelles sont conservées. Les favoris et playlists seront ajoutés sans doublons. Les fichiers audio devront être présents sur ce téléphone pour être relus.") },confirmButton={ TextButton(onClick={ model.importBackup(Uri.parse(value)); pendingImport=null }) { Text("Importer") } },dismissButton={ TextButton(onClick={ pendingImport=null }) { Text("Annuler") } }) }
}

@Composable internal fun EqualizerScreen(model: MusicViewModel) {
    val saved by model.equalizer.collectAsStateWithLifecycle()
    val capability by model.eqCapability.collectAsStateWithLifecycle()
    var bass by remember(saved.bass) { mutableFloatStateOf(saved.bass.toFloat()) }
    var mid by remember(saved.mid) { mutableFloatStateOf(saved.mid.toFloat()) }
    var treble by remember(saved.treble) { mutableFloatStateOf(saved.treble.toFloat()) }
    var showName by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    fun values()=saved.copy(bass=bass.roundToInt(),mid=mid.roundToInt(),treble=treble.roundToInt())
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=24.dp),contentPadding=PaddingValues(bottom=28.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        item { Text("Votre signature sonore",style=MaterialTheme.typography.headlineMedium) }
        item { Text(capability.message,color=MaterialTheme.colorScheme.onSurfaceVariant); Text("Des gains élevés peuvent saturer le son. Commencez par de petits réglages.",style=MaterialTheme.typography.bodySmall) }
        item { ListItem(colors=ListItemDefaults.colors(containerColor=Color.Transparent),headlineContent={ Text("Activer l’égaliseur") },trailingContent={ Switch(saved.enabled,{ model.setEq(values().copy(enabled=it)) },modifier=Modifier.semantics { contentDescription="Activer l’égaliseur" }) }) }
        item { EqSlider("Basses",bass,{ bass=it },{ model.setEq(values()) }) }
        item { EqSlider("Médiums",mid,{ mid=it },{ model.setEq(values()) }) }
        item { EqSlider("Aigus",treble,{ treble=it },{ model.setEq(values()) }) }
        item { FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick={ model.setEq(saved.copy(bass=0,mid=0,treble=0)) }) { Text("Réglage neutre") }
            Button(onClick={ name=""; showName=true },enabled=saved.profiles.size<50) { Text("Sauvegarder ce profil") }
        } }
        item { Text("Vos profils",style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics { heading() }) }
        if(saved.profiles.isEmpty()) item { Text("Aucun profil sauvegardé. Vos réglages courants sont conservés automatiquement.") }
        items(saved.profiles,key={ it.id }) { profile -> GlassSurface {
            ListItem(colors=ListItemDefaults.colors(containerColor=Color.Transparent),modifier=Modifier.clickable(onClickLabel="Appliquer le profil ${profile.name}") { model.setEq(saved.copy(bass=profile.bass,mid=profile.mid,treble=profile.treble)) },headlineContent={ Text(profile.name) },supportingContent={ Text("Basses ${profile.bass} · Médiums ${profile.mid} · Aigus ${profile.treble} dB") },trailingContent={ IconButton(onClick={ model.deleteEqProfile(profile.id) }) { Icon(Icons.Default.Delete,"Supprimer le profil ${profile.name}") } })
        } }
    }
    if(showName) AlertDialog(onDismissRequest={ showName=false },title={ Text("Nom du profil") },text={ OutlinedTextField(name,{ name=it.take(80) },label={ Text("Nom") },singleLine=true) },confirmButton={ TextButton(onClick={ model.saveEqProfile(name,values()); showName=false },enabled=name.isNotBlank()) { Text("Enregistrer") } },dismissButton={ TextButton(onClick={ showName=false }) { Text("Annuler") } })
}

@Composable private fun EqSlider(label: String,value: Float,change: (Float)->Unit,finished: ()->Unit) {
    Column {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(label,style=MaterialTheme.typography.titleMedium); Text("${value.roundToInt()} dB") }
        Slider(value,change,valueRange=-12f..12f,steps=23,onValueChangeFinished=finished,modifier=Modifier.semantics { contentDescription=label; stateDescription="${value.roundToInt()} décibels" })
    }
}

@Composable internal fun PlayerScreen(model: MusicViewModel,state: PlayerState,tracks: List<Track>,allowed: Boolean) {
    val configuration=LocalConfiguration.current
    val compact=configuration.screenWidthDp>configuration.screenHeightDp
    val track=remember(tracks,state.trackId) { tracks.firstOrNull { it.trackId==state.trackId } }
    val favorites by model.favorites.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf<Float?>(null) }
    if(state.trackId==null) { Box(Modifier.padding(24.dp)) { EmptyState("Choisissez votre prochain morceau","Lancez la lecture depuis la bibliothèque.") }; return }
    val controls: @Composable ()->Unit = {
        Column(verticalArrangement=Arrangement.spacedBy(if(compact) 8.dp else 16.dp)) {
            Text(state.title,style=if(compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,modifier=Modifier.semantics { heading() })
            Text(state.artist,style=if(compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(dragging ?: state.positionMs.toFloat().coerceIn(0f,state.durationMs.toFloat().coerceAtLeast(1f)),{ dragging=it },onValueChangeFinished={ dragging?.let { model.player.seek(it.toLong()) }; dragging=null },valueRange=0f..state.durationMs.toFloat().coerceAtLeast(1f),enabled=allowed && state.durationMs>0,modifier=Modifier.semantics { contentDescription="Position de lecture"; stateDescription="${duration(state.positionMs)} sur ${duration(state.durationMs)}" })
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(duration(state.positionMs)); Text(duration(state.durationMs)) }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=model.player::previous,modifier=Modifier.size(56.dp),enabled=allowed && state.connected) { Icon(PreviousIcon,"Précédent") }
                Box(Modifier.size(if(compact) 72.dp else 100.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(Color(0xFFB342F3),Color(0xFF6DADEB),Color(0xFFDDA6FF),Color(0xFFB342F3)))),contentAlignment=Alignment.Center) {
                    FilledIconButton(onClick=model.player::toggle,modifier=Modifier.size(if(compact) 56.dp else 76.dp),enabled=allowed && state.connected,colors=IconButtonDefaults.filledIconButtonColors(containerColor=Color.White,contentColor=Color(0xFF20152E))) { Icon(if(state.playing) PauseIcon else Icons.Default.PlayArrow,if(state.playing) "Pause" else "Lire",Modifier.size(36.dp)) }
                }
                IconButton(onClick=model.player::next,modifier=Modifier.size(56.dp),enabled=allowed && state.connected) { Icon(NextIcon,"Suivant") }
                IconButton(onClick={ state.trackId?.let(model::favorite) },modifier=Modifier.size(48.dp)) { Icon(Icons.Default.Favorite,if(state.trackId in favorites) "Retirer des favoris" else "Ajouter aux favoris",tint=if(state.trackId in favorites) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(state.shuffle,onClick=model.player::shuffle,label={ Text("Aléatoire") })
                FilterChip(state.repeat!=0,onClick=model.player::repeat,label={ Text(when(state.repeat) { 1->"Répéter le titre"; 2->"Répéter la file"; else->"Sans répétition" }) })
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>=600.dp || maxWidth>maxHeight*1.2f
        val discSize=minOf(380.dp,maxHeight-16.dp,(maxWidth-72.dp)*.42f).coerceAtLeast(32.dp)
        Row(Modifier.fillMaxSize().padding(horizontal=24.dp),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
            if(wide) Box(Modifier.weight(.42f).fillMaxHeight(),contentAlignment=Alignment.Center) { VinylDisc(track,Modifier.size(discSize),if(state.durationMs>0) state.positionMs.toFloat()/state.durationMs else 0f) }
            LazyColumn(Modifier.weight(.58f),contentPadding=PaddingValues(bottom=28.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                if(!wide) item { Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) { VinylDisc(track,Modifier.widthIn(max=280.dp).fillMaxWidth(),if(state.durationMs>0) state.positionMs.toFloat()/state.durationMs else 0f) } }
                item { controls() }
                item { Text("File d’attente · ${state.queue.size}",style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics { heading() }) }
                items(state.queue.withIndex().toList(),key={ it.index }) { (index,item) -> GlassSurface {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.second,color=if(index==state.index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                            IconButton(onClick={ model.player.move(index,-1) },enabled=index>0) { Icon(Icons.Default.KeyboardArrowUp,"Monter ${item.second} dans la file") }
                            IconButton(onClick={ model.player.move(index,1) },enabled=index<state.queue.lastIndex) { Icon(Icons.Default.KeyboardArrowDown,"Descendre ${item.second} dans la file") }
                            IconButton(onClick={ model.player.remove(index) }) { Icon(Icons.Default.Close,"Retirer ${item.second} de la file") }
                        }
                    }
                } }
            }
        }
    }
}
