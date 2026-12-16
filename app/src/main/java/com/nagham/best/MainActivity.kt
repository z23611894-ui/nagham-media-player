package com.nagham.best

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executor

private val Gold = Color(0xFFF3D79E)
private val Muted = Color(0xFF94A3B8)
private val Panel = Color(0xFF111620)
private val Deep = Color(0xFF000000)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val playerState = mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val token = SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener(
                { playerState.value = future.get() },
                Executor { command -> runOnUiThread(command) },
            )
        }
        setContent { NaghamApp(playerState.value) }
    }

    override fun onDestroy() {
        controllerFuture?.let(MediaController::releaseFuture)
        super.onDestroy()
    }
}

@Composable
private fun NaghamApp(player: MediaController?) {
    val context = LocalContext.current
    val app = context.applicationContext as NaghamApplication
    val repository = app.repository
    val dao = app.database.libraryDao()
    val library by dao.library().collectAsStateWithLifecycle(initialValue = emptyList())
    val trash by dao.trash().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var trashOpen by remember { mutableStateOf(false) }
    var currentId by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var coverPath by remember { mutableStateOf<String?>(null) }
    var seekSeconds by remember { mutableIntStateOf(20) }
    var speed by remember { mutableFloatStateOf(1f) }
    var repeatCurrent by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var sleepRemaining by remember { mutableLongStateOf(0L) }
    var toast by remember { mutableStateOf("") }
    var sortKey by remember { mutableStateOf("newest") }
    val sortedLibrary = remember(library, sortKey) { sortLibrary(library, sortKey) }

    val importPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        scope.launch {
            var imported = 0
            var duplicates = 0
            uris.forEach { uri ->
                val (track, isDuplicate) = withContext(Dispatchers.IO) {
                    repository.import(uri, null)
                }
                if (isDuplicate) duplicates++ else imported++
                if (currentId.isEmpty()) currentId = track.id
            }
            toast = if (duplicates > 0) "تمت إضافة $imported ونقل $duplicates مكرر إلى السلة"
            else "تم استيراد $imported ملف"
        }
    }
    val coverPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) scope.launch { coverPath = withContext(Dispatchers.IO) { repository.saveCover(uri) } }
    }

    fun scanAudioFiles() {
        scope.launch {
            toast = "جارٍ فحص ملفات الصوت..."
            try {
                val imported = withContext(Dispatchers.IO) { repository.importDeviceAudio() }
                toast = if (imported > 0) "تمت إضافة $imported ملف صوتي"
                else "لا توجد ملفات صوتية جديدة"
            } catch (_: SecurityException) {
                toast = "تعذّر فحص الملفات؛ تحقق من إذن الوصول إلى الصوتيات"
            } catch (_: java.io.IOException) {
                toast = "تعذّر قراءة بعض ملفات الصوت"
            } catch (_: IllegalArgumentException) {
                toast = "تعذّر استيراد ملف صوتي غير مدعوم"
            } catch (_: RuntimeException) {
                toast = "تعذّر فحص أحد ملفات الصوت؛ تحقق من سلامة ملفات الجهاز"
            }
        }
    }

    val startupPermissions = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        if (hasAudioReadPermission(context)) {
            scanAudioFiles()
        } else {
            toast = if (permissions.values.any { it }) {
                "يلزم السماح بالوصول إلى ملفات الصوت لفحص المكتبة"
            } else {
                "لم يتم منح إذن الوصول إلى ملفات الوسائط"
            }
        }
    }

    val mediaPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        if (hasAudioReadPermission(context)) {
            scanAudioFiles()
        } else {
            toast = if (permissions.values.any { it }) {
                "يلزم السماح بالوصول إلى ملفات الصوت لفحص المكتبة"
            } else {
                "لم يتم منح إذن الوصول إلى ملفات الوسائط"
            }
        }
    }

    fun scanDeviceAudio() {
        val missingPermissions = mediaPermissionsToRequest(context)
        if (missingPermissions.isEmpty()) {
            scanAudioFiles()
        } else {
            mediaPermission.launch(missingPermissions)
        }
    }

    LaunchedEffect(Unit) {
        val startupPermissionsToRequest = buildList {
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            addAll(mediaPermissionsToRequest(context))
        }
        if (startupPermissionsToRequest.isNotEmpty()) {
            startupPermissions.launch(startupPermissionsToRequest.toTypedArray())
        } else {
            scanAudioFiles()
        }
        coverPath = dao.getSetting("cover_path")?.value?.takeIf(String::isNotBlank)
        seekSeconds = dao.getSetting("seek_seconds")?.value?.toIntOrNull() ?: 20
        speed = dao.getSetting("speed")?.value?.toFloatOrNull() ?: 1f
        currentId = dao.getSetting("last_track")?.value.orEmpty()
        sortKey = dao.getSetting("sort_key")?.value ?: "newest"
        repository.removeDuplicates()
    }
    LaunchedEffect(player) {
        while (true) {
            player?.currentMediaItem?.mediaId?.let { currentId = it }
            if (sleepRemaining > 0) {
                sleepRemaining--
                if (sleepRemaining == 0L) {
                    player?.pause()
                    player?.let { controller ->
                        controller.currentMediaItem?.mediaId?.let { id ->
                            dao.updatePosition(id, controller.currentPosition.coerceAtLeast(0))
                        }
                    }
                    toast = "انتهى مؤقت النوم وتم إيقاف التشغيل"
                }
            }
            refresh++
            delay(1_000)
        }
    }

    fun play(track: AudioTrack) {
        if (sortedLibrary.isEmpty() || player == null) return
        currentId = track.id
        scope.launch { dao.saveSetting(AppSetting("last_track", track.id)) }
        val items = sortedLibrary.map(::toMediaItem)
        val index = sortedLibrary.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        player.setMediaItems(items, index, track.positionMs)
        player.repeatMode = if (repeatCurrent) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.playbackParameters = PlaybackParameters(speed, 1f)
        player.prepare()
        player.play()
    }

    fun moveToTrash(track: AudioTrack) {
        scope.launch {
            val activePlayer = player
            val current = activePlayer?.currentMediaItem?.mediaId
            if (activePlayer != null && current != null) {
                val oldIndex = sortedLibrary.indexOfFirst { it.id == track.id }
                val remaining = sortedLibrary.filterNot { it.id == track.id }
                val nextTrack = if (current == track.id) {
                    sortedLibrary.drop(oldIndex + 1).firstOrNull()
                        ?: sortedLibrary.take(oldIndex.coerceAtLeast(0)).lastOrNull()
                } else {
                    sortedLibrary.find { it.id == current }
                }
                if (nextTrack == null) {
                    activePlayer.pause()
                    activePlayer.clearMediaItems()
                } else {
                    val wasPlaying = activePlayer.isPlaying || current == track.id
                    val nextIndex = remaining.indexOfFirst { it.id == nextTrack.id }.coerceAtLeast(0)
                    val items = remaining.map(::toMediaItem)
                    val position = if (current == track.id) nextTrack.positionMs else activePlayer.currentPosition
                    activePlayer.setMediaItems(items, nextIndex, position)
                    activePlayer.prepare()
                    if (wasPlaying) activePlayer.play()
                }
            }
            dao.setTrashed(track.id, true, "نُقل إلى سلة المهملات")
            toast = "نُقل المقطع إلى السلة"
        }
    }

    BackHandler(enabled = settingsOpen || trashOpen || page) {
        when {
            settingsOpen -> settingsOpen = false
            trashOpen -> trashOpen = false
            else -> {
                page = false
                fullscreen = false
                WindowInsetsControllerCompat(windowFor(context), windowFor(context).decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    LaunchedEffect(fullscreen, page) {
        val window = windowFor(context)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (fullscreen && page) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else controller.show(WindowInsetsCompat.Type.systemBars())
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
      MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            secondary = Color(0xFFC59B5F),
            background = Deep,
            surface = Panel,
            onPrimary = Color(0xFF080B11),
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFF8FAFC),
        ),
      ) {
        Surface(Modifier.fillMaxSize(), color = Deep) {
            if (page) {
                PlayerScreen(
                    library = sortedLibrary,
                    player = player,
                    currentId = currentId,
                    coverPath = coverPath,
                    seekSeconds = seekSeconds,
                    repeatCurrent = repeatCurrent,
                    fullscreen = fullscreen,
                    onBack = { page = false; fullscreen = false },
                    onImport = { importPicker.launch(arrayOf("audio/*")) },
                    onSettings = { settingsOpen = true },
                    onCover = { coverPicker.launch("image/*") },
                    onRemoveCover = {
                        coverPath?.let { File(it).delete() }
                        coverPath = null
                        scope.launch { dao.saveSetting(AppSetting("cover_path", "")) }
                    },
                    onToggleRepeat = {
                        repeatCurrent = !repeatCurrent
                        player?.repeatMode =
                            if (repeatCurrent) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    },
                    onFullscreen = { fullscreen = !fullscreen },
                    onPlay = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                    onSeek = { player?.seekTo(it) },
                    onSkip = { seconds ->
                        player?.let { controller ->
                            val duration = controller.duration.coerceAtLeast(0L)
                            controller.seekTo(
                                (controller.currentPosition + seconds * 1000L).coerceIn(0L, duration),
                            )
                        }
                    },
                    onSavePosition = {
                        player?.let { controller ->
                            controller.currentMediaItem?.mediaId?.let { id ->
                                scope.launch { dao.updatePosition(id, controller.currentPosition.coerceAtLeast(0)) }
                            }
                        }
                    },
                    onShare = { currentId.let { id -> library.find { it.id == id }?.let { shareTrack(context, it) } } },
                    speed = speed,
                    onSpeed = { speed = it; player?.playbackParameters = PlaybackParameters(it, 1f); scope.launch { dao.saveSetting(AppSetting("speed", it.toString())) } },
                    refresh = refresh,
                )
            } else {
                LibraryScreen(
                    library = sortedLibrary,
                    currentId = currentId,
                    isPlaying = player?.isPlaying == true,
                    toast = toast,
                    onScan = ::scanDeviceAudio,
                    onSettings = { settingsOpen = true },
                    onTrash = { trashOpen = true },
                    onOpenPlayer = { page = true },
                    onOpenLast = {
                        val last = library.find { it.id == currentId }
                        if (last != null) {
                            play(last)
                            page = true
                        } else {
                            toast = "لا يوجد مقطع سابق محفوظ"
                        }
                    },
                    onPlay = ::play,
                    onShare = { shareTrack(context, it) },
                    onDelete = ::moveToTrash,
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                )
            }

            if (settingsOpen) {
                SettingsDialog(
                    library = sortedLibrary,
                    dao = dao,
                    seekSeconds = seekSeconds,
                    speed = speed,
                    sortKey = sortKey,
                    sleepRemaining = sleepRemaining,
                    onSeekSeconds = { seekSeconds = it },
                    onSpeed = { speed = it; player?.playbackParameters = PlaybackParameters(it, 1f); scope.launch { dao.saveSetting(AppSetting("speed", it.toString())) } },
                    onSort = { key ->
                        sortKey = key
                        scope.launch { dao.saveSetting(AppSetting("sort_key", key)) }
                    },
                    onSleep = { minutes -> sleepRemaining = minutes * 60L },
                    onCancelSleep = { sleepRemaining = 0L },
                    onClose = { settingsOpen = false },
                    onPlay = { track -> settingsOpen = false; page = true; play(track) },
                    onDelete = { library.find { it.id == currentId }?.let(::moveToTrash) },
                    onToast = { toast = it },
                )
            }
            if (trashOpen) {
                TrashDialog(
                    tracks = trash,
                    onRestore = { track -> scope.launch { dao.setTrashed(track.id, false, null) } },
                    onDelete = { track -> scope.launch { repository.deletePermanently(track) } },
                    onEmpty = { scope.launch { trash.forEach { repository.deletePermanently(it) } } },
                    onClose = { trashOpen = false },
                )
            }
        }
        }
    }
}

@Composable
private fun LibraryScreen(
    library: List<AudioTrack>,
    currentId: String,
    isPlaying: Boolean,
    toast: String,
    onScan: () -> Unit,
    onSettings: () -> Unit,
    onTrash: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenLast: () -> Unit,
    onPlay: (AudioTrack) -> Unit,
    onShare: (AudioTrack) -> Unit,
    onDelete: (AudioTrack) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Deep).padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("نغم الأفضل", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("مكتبتك الصوتية المحفوظة بالكامل", color = Muted, fontSize = 13.sp)
            }
            Row {
                IconButton(onClick = onScan) { Icon(Icons.Default.Refresh, "فحص ملفات الصوت", tint = Gold) }
                IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "الإعدادات", tint = Gold) }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("مكتبتي الصوتية", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${library.size} مقطع", color = Gold)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onTrash, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Delete, null, tint = Gold, modifier = Modifier.size(18.dp))
                        Text(" السلة", color = Gold)
                    }
                    if (library.isNotEmpty()) {
                        IconButton(onClick = onOpenPlayer) { Icon(Icons.Default.Headphones, "فتح المشغل", tint = Gold) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (library.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Folder, null, tint = Muted, modifier = Modifier.size(48.dp))
                    Text("مكتبتك فارغة", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("سيتم إضافة الصوتيات من جهازك تلقائياً", color = Muted)
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(library, key = { it.id }) { track ->
                        TrackRow(track, track.id == currentId, onPlay, onShare, onDelete)
                    }
                }
                Column(
                    Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.material3.FloatingActionButton(
                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                        containerColor = Color(0xFF31394B),
                        modifier = Modifier.size(48.dp),
                    ) { Icon(Icons.Default.ArrowBack, "الانتقال إلى أعلى القائمة", tint = Gold) }
                    androidx.compose.material3.FloatingActionButton(
                        onClick = { scope.launch { listState.animateScrollToItem((library.size - 1).coerceAtLeast(0)) } },
                        containerColor = Color(0xFF31394B),
                        modifier = Modifier.size(48.dp),
                    ) { Icon(Icons.Default.FastForward, "الانتقال إلى أسفل القائمة", tint = Gold) }
                }
                androidx.compose.material3.FloatingActionButton(
                    onClick = onOpenLast,
                    containerColor = Gold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).size(60.dp),
                ) {
                    Icon(Icons.Default.Headphones, "فتح آخر مقطع استمعت إليه", tint = Deep)
                }
            }
        }
        library.find { it.id == currentId }?.let { track ->
            Card(
                Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable(onClick = onOpenPlayer),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF171D29)),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(track.title, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onPlay(track) }) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "تشغيل", tint = Gold)
                    }
                }
            }
        }
        if (toast.isNotBlank()) Text(toast, color = Gold, modifier = Modifier.padding(bottom = 6.dp))
    }
}

@Composable
private fun TrackRow(
    track: AudioTrack,
    selected: Boolean,
    onPlay: (AudioTrack) -> Unit,
    onShare: (AudioTrack) -> Unit,
    onDelete: (AudioTrack) -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF1D2635) else Panel)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, null, tint = Gold)
            Column(Modifier.weight(1f).clickable { onPlay(track) }.padding(horizontal = 10.dp)) {
                Text(track.title, color = Color.White, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                Text("${formatDuration(track.durationMs)}  •  ${formatBytes(track.sizeBytes)}", color = Muted, fontSize = 12.sp)
            }
            IconButton(onClick = { onShare(track) }) { Icon(Icons.Default.Share, "مشاركة", tint = Muted, modifier = Modifier.size(19.dp)) }
            IconButton(onClick = { onDelete(track) }) { Icon(Icons.Default.Delete, "حذف", tint = Color(0xFFFB7185), modifier = Modifier.size(19.dp)) }
        }
    }
}

@Composable
private fun PlayerScreen(
    library: List<AudioTrack>,
    player: MediaController?,
    currentId: String,
    coverPath: String?,
    seekSeconds: Int,
    repeatCurrent: Boolean,
    fullscreen: Boolean,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onSettings: () -> Unit,
    onCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onToggleRepeat: () -> Unit,
    onFullscreen: () -> Unit,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkip: (Int) -> Unit,
    onSavePosition: () -> Unit,
    onShare: () -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    refresh: Int,
) {
    val track = library.find { it.id == currentId }
    var showTime by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var positionPreview by remember { mutableLongStateOf(player?.currentPosition ?: 0L) }
    var hour by remember { mutableStateOf("") }
    var minute by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val duration = (player?.duration ?: 0L).coerceAtLeast(0L)
    val playing = player?.isPlaying == true
    Column(Modifier.fillMaxSize().background(Deep).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "المكتبة", tint = Gold) }
            Text("المكتبة · ${library.size}", color = Color.White, modifier = Modifier.weight(1f))
            IconButton(onClick = onImport) { Icon(Icons.Default.Add, "إضافة", tint = Gold) }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "الإعدادات", tint = Gold) }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF141923), Color(0xFF080B11))))
                .pointerInput(library, currentId) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, amount -> drag += amount },
                        onDragEnd = { if (drag < -40) onNext() else if (drag > 40) onPrevious(); drag = 0f },
                    )
                }
                .clickable(onClick = onCover),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, coverPath) {
                value = if (coverPath == null) null else withContext(Dispatchers.IO) { BitmapFactory.decodeFile(coverPath) }
            }
            if (bitmap != null) {
                Image(bitmap!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.GraphicEq, null, tint = Gold, modifier = Modifier.size(86.dp))
                    Text("اضغط لاختيار صورة الغلاف", color = Muted, fontSize = 13.sp)
                }
            }
            if (coverPath != null) {
                TextButton(onClick = onRemoveCover, modifier = Modifier.align(Alignment.TopEnd)) {
                    Text("إزالة الصورة", color = Color.White)
                }
            }
            if (!fullscreen) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Waveform(playing, Modifier.fillMaxWidth().height(38.dp))
                }
            }
        }
        Text(track?.title ?: "اختر مقطعاً من المكتبة", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onShare) { Icon(Icons.Default.Share, null, tint = Gold); Text("مشاركة", color = Gold) }
        }
        if (showTime) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TimeCard("التقدم الحالي", formatHms(positionPreview))
                TimeCard("مدة المقطع", formatHms(duration))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TimeField("ساعة", hour, { hour = it })
                TimeField("دقيقة", minute, { minute = it })
                TimeField("ثانية", second, { second = it })
                Button(onClick = {
                    val target = ((hour.toLongOrNull() ?: 0) * 3600 +
                        (minute.toLongOrNull() ?: 0) * 60 + (second.toLongOrNull() ?: 0)) * 1000
                    onSeek(target.coerceIn(0, duration))
                    onSavePosition()
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF31394B))) { Text("انتقال", color = Gold) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showTime = !showTime }) { Text("ضبط الوقت", color = Gold) }
            Spacer(Modifier.weight(1f))
            Text("${formatHms(positionPreview)} / ${formatHms(duration)}", color = Color.White, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleRepeat) { Icon(Icons.Default.Repeat, "تكرار", tint = if (repeatCurrent) Gold else Muted) }
        }
        Slider(
            value = if (duration > 0) positionPreview.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
            onValueChange = { positionPreview = it.toLong() },
            onValueChangeFinished = { onSeek(positionPreview); onSavePosition() },
            valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Gold,
                activeTrackColor = Gold,
                inactiveTrackColor = Color(0xFF64748B),
            ),
        )
        LaunchedEffect(refresh, player) {
            if (player != null && !player.isPlaying) positionPreview = player.currentPosition.coerceAtLeast(0L)
            else if (player != null) positionPreview = player.currentPosition.coerceAtLeast(0L)
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            ControlButton(Icons.Default.FastRewind, "-$seekSeconds", { onSkip(-seekSeconds) })
            IconButton(onClick = onPrevious, modifier = Modifier.size(54.dp)) { Icon(Icons.Default.SkipPrevious, "السابق", tint = Color.White, modifier = Modifier.size(34.dp)) }
            IconButton(onClick = onPlay, modifier = Modifier.size(70.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFFE58A), Color(0xFF8A6637))))) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "تشغيل أو إيقاف", tint = Color.White, modifier = Modifier.size(42.dp))
            }
            IconButton(onClick = onNext, modifier = Modifier.size(54.dp)) { Icon(Icons.Default.SkipNext, "التالي", tint = Color.White, modifier = Modifier.size(34.dp)) }
            ControlButton(Icons.Default.FastForward, "+$seekSeconds", { onSkip(seekSeconds) })
        }
        if (!fullscreen) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { muted = !muted; player?.volume = if (muted) 0f else 1f }) { Text(if (muted) "إلغاء الكتم" else "كتم", color = Gold) }
                IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "الإعدادات", tint = Gold) }
                IconButton(onClick = { showTime = !showTime }) { Icon(Icons.Default.Tune, "ضبط الوقت", tint = Gold) }
                IconButton(onClick = onFullscreen) { Icon(Icons.Default.Fullscreen, "ملء الشاشة", tint = Gold) }
            }
        } else {
            TextButton(onClick = onFullscreen, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Default.Fullscreen, null, tint = Gold); Text("إنهاء ملء الشاشة", color = Gold)
            }
        }
    }
}

@Composable
private fun Waveform(playing: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (playing) 1f else 0f,
        animationSpec = if (playing) infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse)
        else infiniteRepeatable(tween(1_000_000), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier) {
        val count = 64
        val barWidth = size.width / (count * 1.8f)
        repeat(count) { index ->
            val wave = kotlin.math.abs(kotlin.math.sin(index * 0.39 + phase * 7.0)).toFloat()
            val height = size.height * (0.18f + wave * if (playing) 0.76f else 0.26f)
            drawRoundRect(
                color = if (index % 4 == 0) Gold else Color(0xFF94A3B8),
                topLeft = androidx.compose.ui.geometry.Offset(index * barWidth * 1.8f, (size.height - height) / 2),
                size = androidx.compose.ui.geometry.Size(barWidth, height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth),
            )
        }
    }
}

@Composable
private fun ControlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, modifier = Modifier.size(46.dp)) { Icon(icon, label, tint = Gold) }
        Text(label, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun TimeCard(title: String, value: String) {
    Card(Modifier.width(150.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Muted, fontSize = 11.sp)
            Text(value, color = Gold, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TimeField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValue(it.filter(Char::isDigit).take(4)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(72.dp),
        singleLine = true,
    )
}

@Composable
private fun SettingsDialog(
    library: List<AudioTrack>,
    dao: LibraryDao,
    seekSeconds: Int,
    speed: Float,
    sortKey: String,
    sleepRemaining: Long,
    onSeekSeconds: (Int) -> Unit,
    onSpeed: (Float) -> Unit,
    onSort: (String) -> Unit,
    onSleep: (Long) -> Unit,
    onCancelSleep: () -> Unit,
    onClose: () -> Unit,
    onPlay: (AudioTrack) -> Unit,
    onDelete: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var customSeconds by remember { mutableStateOf(seekSeconds.toString()) }
    var customMinutes by remember { mutableStateOf("") }
    var lastTrack by remember { mutableStateOf<AudioTrack?>(null) }
    LaunchedEffect(Unit) {
        lastTrack = dao.getSetting("last_track")?.value?.let { dao.find(it) }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("الإعدادات", color = Gold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("البحث في مكتبتي", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        placeholder = { Text("اسم المقطع") },
                    )
                }
                if (search.isNotBlank()) {
                    items(library.filter { it.title.contains(search, ignoreCase = true) }, key = { "search-${it.id}" }) { track ->
                        TextButton(onClick = { onPlay(track) }, modifier = Modifier.fillMaxWidth()) {
                            Text(track.title, color = Color.White, modifier = Modifier.weight(1f))
                            Text(formatHms(track.positionMs), color = Gold)
                        }
                    }
                }
                item {
                    Divider(color = Color(0xFF31394B))
                    Text("آخر مقطع استمعت إليه", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(lastTrack?.let { "${it.title} · ${formatHms(it.positionMs)}" } ?: "لا يوجد مقطع محفوظ", color = Muted)
                    lastTrack?.let { track ->
                        Button(onClick = { onPlay(track) }, modifier = Modifier.fillMaxWidth()) {
                            Text("متابعة الاستماع", color = Color.White)
                        }
                    }
                    TextButton(onClick = onDelete) { Text("حذف المقطع الحالي", color = Color(0xFFFB7185)) }
                }
                item {
                    Divider(color = Color(0xFF31394B))
                    Text("ترتيب المكتبة", color = Color.White, fontWeight = FontWeight.Bold)
                    val sortOptions = listOf(
                        "newest" to "الأحدث أولاً",
                        "oldest" to "الأقدم أولاً",
                        "title_az" to "الاسم: أ إلى ي",
                        "title_za" to "الاسم: ي إلى أ",
                        "duration_desc" to "الأطول أولاً",
                        "duration_asc" to "الأقصر أولاً",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sortOptions.forEach { (key, label) ->
                            TextButton(onClick = { onSort(key) }, modifier = Modifier.fillMaxWidth()) {
                                Text(label, color = if (sortKey == key) Gold else Color.White)
                            }
                        }
                    }
                }
                item {
                    Divider(color = Color(0xFF31394B))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("سرعة التشغيل: ${"%.2f".format(speed)}×", color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onSpeed(1f) }) { Text("إعادة ضبط", color = Gold) }
                    }
                    Slider(value = speed, onValueChange = onSpeed, valueRange = 0.75f..1.5f)
                }
                item {
                    Divider(color = Color(0xFF31394B))
                    Text("مدة التقديم والرجوع (بالثواني)", color = Color.White, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customSeconds,
                            onValueChange = { customSeconds = it.filter(Char::isDigit).take(5) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                        TextButton(onClick = {
                            val parsed = customSeconds.toIntOrNull()
                            if (parsed == null || parsed !in 1..86400) onToast("أدخل قيمة من 1 إلى 86400 ثانية")
                            else {
                                onSeekSeconds(parsed)
                                scope.launch { dao.saveSetting(AppSetting("seek_seconds", parsed.toString())) }
                            }
                        }) { Text("تطبيق", color = Gold) }
                        TextButton(onClick = {
                            customSeconds = "20"
                            onSeekSeconds(20)
                            scope.launch { dao.saveSetting(AppSetting("seek_seconds", "20")) }
                        }) { Text("20", color = Gold) }
                    }
                }
                item {
                    Divider(color = Color(0xFF31394B))
                    Text("مؤقت النوم", color = Color.White, fontWeight = FontWeight.Bold)
                    if (sleepRemaining > 0) {
                        Text("الوقت المتبقي: ${sleepRemaining / 60}:${(sleepRemaining % 60).toString().padStart(2, '0')}", color = Gold)
                    }
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        listOf(15L, 30L, 45L, 60L).forEach { minutes ->
                            TextButton(onClick = { onSleep(minutes) }) { Text("$minutes د", color = Gold) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customMinutes,
                            onValueChange = { customMinutes = it.filter(Char::isDigit).take(4) },
                            label = { Text("دقائق مخصصة") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                        TextButton(onClick = {
                            val minutes = customMinutes.toLongOrNull()
                            if (minutes == null || minutes <= 0) onToast("أدخل مدة صحيحة بالدقائق")
                            else onSleep(minutes)
                        }) { Text("تفعيل", color = Gold) }
                        TextButton(onClick = onCancelSleep) { Text("إلغاء", color = Color(0xFFFB7185)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق", color = Gold) } },
        containerColor = Panel,
    )
}

@Composable
private fun TrashDialog(
    tracks: List<AudioTrack>,
    onRestore: (AudioTrack) -> Unit,
    onDelete: (AudioTrack) -> Unit,
    onEmpty: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("سلة المهملات (${tracks.size})", color = Gold) },
        text = {
            if (tracks.isEmpty()) Text("السلة فارغة", color = Muted)
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tracks, key = { it.id }) { track ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A202C))) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            Text(track.title, color = Color.White, maxLines = 1)
                            Text("${track.trashReason ?: "منقول إلى السلة"} · ${formatHms(track.positionMs)}", color = Muted, fontSize = 12.sp)
                            Row {
                                TextButton(onClick = { onRestore(track) }) {
                                    Icon(Icons.Default.Restore, null, tint = Gold)
                                    Text("استعادة", color = Gold)
                                }
                                TextButton(onClick = { onDelete(track) }) { Text("حذف نهائي", color = Color(0xFFFB7185)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (tracks.isNotEmpty()) TextButton(onClick = onEmpty) { Text("إفراغ السلة", color = Color(0xFFFB7185)) }
                TextButton(onClick = onClose) { Text("إغلاق", color = Gold) }
            }
        },
        containerColor = Panel,
    )
}

private fun toMediaItem(track: AudioTrack): MediaItem =
    MediaItem.Builder()
        .setMediaId(track.id)
        .setUri(Uri.fromFile(File(track.filePath)))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).build())
        .build()

private fun shareTrack(context: Context, track: AudioTrack) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(track.filePath))
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "audio/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "مشاركة ${track.title}"))
}

private fun hasAudioReadPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.checkSelfPermission(android.Manifest.permission.READ_MEDIA_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

private fun mediaPermissionsToRequest(context: Context): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            android.Manifest.permission.READ_MEDIA_AUDIO,
        ).filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
    } else {
        if (hasAudioReadPermission(context)) emptyArray()
        else arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun sortLibrary(tracks: List<AudioTrack>, sortKey: String): List<AudioTrack> =
    when (sortKey) {
        "oldest" -> tracks.sortedBy { it.addedAt }
        "title_az" -> tracks.sortedWith(compareBy<AudioTrack> { it.title.trim().lowercase() })
        "title_za" -> tracks.sortedWith(compareByDescending<AudioTrack> { it.title.trim().lowercase() })
        "duration_desc" -> tracks.sortedByDescending { it.durationMs }
        "duration_asc" -> tracks.sortedBy { it.durationMs }
        else -> tracks.sortedByDescending { it.addedAt }
    }

private fun formatDuration(milliseconds: Long): String {
    if (milliseconds <= 0) return "--:--"
    val total = milliseconds / 1000
    return "%02d:%02d".format(total / 60, total % 60)
}

private fun formatHms(milliseconds: Long): String {
    val total = (milliseconds.coerceAtLeast(0) / 1000)
    return "%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024f)
    else -> "$bytes B"
}

private fun windowFor(context: Context): android.view.Window = (context as Activity).window
