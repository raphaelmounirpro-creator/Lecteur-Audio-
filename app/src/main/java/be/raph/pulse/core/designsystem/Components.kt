package be.raph.pulse.core.designsystem

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.raph.pulse.data.database.Track
import be.raph.pulse.playback.PlayerController
import be.raph.pulse.playback.PlayerState
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

val PauseIcon = ImageVector.Builder("Pause", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(6f,4f); lineTo(10f,4f); lineTo(10f,20f); lineTo(6f,20f); close()
        moveTo(14f,4f); lineTo(18f,4f); lineTo(18f,20f); lineTo(14f,20f); close()
    }
}.build()
val NextIcon = ImageVector.Builder("Next", 24.dp,24.dp,24f,24f).apply {
    path(fill=SolidColor(Color.Black)) { moveTo(5f,4f); lineTo(16f,12f); lineTo(5f,20f); close(); moveTo(17f,4f); lineTo(20f,4f); lineTo(20f,20f); lineTo(17f,20f); close() }
}.build()
val PreviousIcon = ImageVector.Builder("Previous",24.dp,24.dp,24f,24f).apply {
    path(fill=SolidColor(Color.Black)) { moveTo(19f,4f); lineTo(8f,12f); lineTo(19f,20f); close(); moveTo(4f,4f); lineTo(7f,4f); lineTo(7f,20f); lineTo(4f,20f); close() }
}.build()
val NoteIcon = ImageVector.Builder("Music",24.dp,24.dp,24f,24f).apply {
    path(fill=SolidColor(Color.Black)) { moveTo(10f,4f); lineTo(20f,2f); lineTo(20f,17f); curveTo(20f,22f,12f,22f,12f,18f); curveTo(12f,15f,16f,14f,18f,15f); lineTo(18f,7f); lineTo(12f,8f); lineTo(12f,18f); curveTo(12f,23f,4f,23f,4f,19f); curveTo(4f,16f,8f,15f,10f,16f); close() }
}.build()

@Composable fun PulseBackdrop(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0D2346), Color(0xFF19162F), Color(0xFF211535))))) {
        Canvas(Modifier.fillMaxSize()) {
            val purpleCenter=androidx.compose.ui.geometry.Offset(size.width*.9f,size.height*.45f)
            val blueCenter=androidx.compose.ui.geometry.Offset(0f,0f)
            val radius=size.width*.8f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF743D99).copy(alpha=.55f), Color.Transparent),center=purpleCenter,radius=radius),radius=radius,center=purpleCenter)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF33679C).copy(alpha=.4f), Color.Transparent),center=blueCenter,radius=radius),radius=radius,center=blueCenter)
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { content() }
    }
}

@Composable fun GlassSurface(modifier: Modifier=Modifier, content: @Composable () -> Unit) {
    Surface(modifier, shape=RoundedCornerShape(20.dp), color=Color.White.copy(alpha=.075f), contentColor=MaterialTheme.colorScheme.onSurface, border=BorderStroke(.7.dp,Color.White.copy(alpha=.16f)), content=content)
}

private object ArtworkCache {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) { override fun sizeOf(key: String, value: Bitmap) = value.byteCount }
    private val missing = object : LruCache<String, Boolean>(128) {}
    private val mutex = Mutex()
    suspend fun load(context: Context, uri: String?, fallback: String?, version: String): Bitmap? = mutex.withLock {
        val key = "$uri|$fallback|$version"
        cache.get(key)?.let { return@withLock it }
        if (missing.get(key) == true) return@withLock null
        fun options(bounds: BitmapFactory.Options): BitmapFactory.Options {
            var sample = 1
            while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
            return BitmapFactory.Options().apply { inSampleSize=sample }
        }
        var bitmap: Bitmap? = null
        try {
            if (uri != null) {
                val parsed=Uri.parse(uri)
                val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it,null,bounds) }
                context.contentResolver.openInputStream(parsed)?.use { bitmap=BitmapFactory.decodeStream(it,null,options(bounds)) }
            }
        } catch (_: Exception) { }
        if (bitmap == null && fallback != null) {
            val retriever=MediaMetadataRetriever()
            try {
                retriever.setDataSource(context,Uri.parse(fallback))
                retriever.embeddedPicture?.takeIf { it.size <= 16 * 1024 * 1024 }?.let { data ->
                    val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                    BitmapFactory.decodeByteArray(data,0,data.size,bounds)
                    bitmap=BitmapFactory.decodeByteArray(data,0,data.size,options(bounds))
                }
            } catch (_: Exception) { } finally { try { retriever.release() } catch (_: Exception) { } }
        }
        bitmap?.let { cache.put(key,it) } ?: missing.put(key,true)
        bitmap
    }
}

@Composable fun Artwork(uri: String?, modifier: Modifier=Modifier, fallbackUri: String?=null, version: String="") {
    val context=LocalContext.current
    val image by produceState<Bitmap?>(null,uri,fallbackUri,version) { value=withContext(Dispatchers.IO) { ArtworkCache.load(context,uri,fallbackUri,version) } }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF3D4B7A),Color(0xFF6D3786)))),contentAlignment=Alignment.Center) {
        image?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop) }
            ?: Icon(NoteIcon,null,Modifier.size(32.dp),tint=Color.White.copy(alpha=.8f))
    }
}

@Composable fun VinylDisc(track: Track?, modifier: Modifier=Modifier, progress: Float?=null) {
    Box(modifier.aspectRatio(1f),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius=size.minDimension/2
            drawCircle(Brush.sweepGradient(listOf(Color(0xFF302547),Color(0xFF111520),Color(0xFF554065),Color(0xFF111520),Color(0xFF302547))))
            for (ring in 1..13) drawCircle(Color.White.copy(alpha=.055f),radius*(.42f+ring*.037f),style=Stroke(1.dp.toPx()))
            if (progress != null) drawArc(Color(0xFFE4C6FF),-210f,240f*progress.coerceIn(0f,1f),false,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
        }
        Artwork(track?.artworkUri,Modifier.fillMaxSize(.48f).clip(CircleShape),track?.contentUri?.takeIf { it.isNotBlank() },track?.scanStamp.orEmpty())
        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF141327)))
    }
}

@Composable fun AlbumRecord(track: Track, count: Int, onOpen: () -> Unit, modifier: Modifier=Modifier) {
    Column(modifier.width(152.dp).clickable(onClickLabel="Ouvrir l’album ${track.album}",onClick=onOpen).padding(8.dp).semantics(mergeDescendants=true) {},verticalArrangement=Arrangement.spacedBy(8.dp)) {
        VinylDisc(track,Modifier.fillMaxWidth())
        Text(track.album,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
        Text("$count ${if(count==1) "titre" else "titres"}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable fun TrackRow(track: Track, favorite: Boolean, playing: Boolean, enabled: Boolean, onPlay: () -> Unit, onFavorite: () -> Unit, onMore: () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth().padding(vertical=3.dp)) {
        Row(Modifier.fillMaxWidth().clickable(enabled=track.available && enabled,onClickLabel="Lire ${track.title}",onClick=onPlay).padding(start=10.dp,top=8.dp,bottom=8.dp).semantics { stateDescription=if(!track.available) "Fichier indisponible" else if(playing) "Titre sélectionné dans le lecteur" else "Disponible" },verticalAlignment=Alignment.CenterVertically) {
            Artwork(track.artworkUri,Modifier.size(52.dp),track.contentUri.takeIf { it.isNotBlank() },"${track.scanStamp}:$enabled")
            Column(Modifier.weight(1f).padding(horizontal=10.dp)) {
                Text(track.title,maxLines=2,overflow=TextOverflow.Ellipsis,color=if(playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleMedium)
                Text(if(track.available) track.artist else "Indisponible · ${track.artist}",maxLines=2,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick=onFavorite) { Icon(if(favorite) Icons.Default.Favorite else Icons.Default.Add,if(favorite) "Retirer ${track.title} des favoris" else "Ajouter ${track.title} aux favoris",tint=if(favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick=onMore) { Icon(Icons.Default.MoreVert,"Actions du morceau ${track.title}") }
        }
    }
}

@Composable fun EmptyState(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(vertical=28.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(title,style=MaterialTheme.typography.headlineSmall,modifier=Modifier.semantics { heading() })
        Text(detail,color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyLarge)
    }
}

@Composable fun MiniPlayer(state: PlayerState, controller: PlayerController, open: () -> Unit) {
    Surface(color=Color(0xFF342B50),modifier=Modifier.fillMaxWidth().clickable(onClickLabel="Ouvrir le lecteur",onClick=open)) {
        Column {
            LinearProgressIndicator(progress={ if(state.durationMs>0) (state.positionMs.toFloat()/state.durationMs).coerceIn(0f,1f) else 0f },modifier=Modifier.fillMaxWidth().height(2.dp).clearAndSetSemantics {})
            Row(Modifier.padding(start=20.dp,end=8.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(state.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall); Text(state.artist,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick=controller::toggle,enabled=state.connected) { Icon(if(state.playing) PauseIcon else Icons.Default.PlayArrow,if(state.playing) "Pause" else "Lire") }
            }
        }
    }
}
fun duration(ms: Long): String { val seconds=ms/1000; return "%d:%02d".format(seconds/60,seconds%60) }
