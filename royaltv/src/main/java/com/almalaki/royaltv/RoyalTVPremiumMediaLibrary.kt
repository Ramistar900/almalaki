package com.almalaki.royaltv

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.nativeKeyEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private val MediaGold = Color(0xFFD6B45C)
private val MediaInk = Color(0xFF080D16)
private val MediaPanel = Color(0xFF121D2B)
private val MediaText = Color(0xFFF4F1E8)

private data class MediaEntry(
    val id: Long,
    val name: String,
    val uri: Uri,
    val duration: Long = 0L
)

private fun mediaPermission(video: Boolean): String =
    if (Build.VERSION.SDK_INT >= 33) {
        if (video) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_MEDIA_IMAGES
    } else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasMediaPermission(context: Context, video: Boolean): Boolean =
    ContextCompat.checkSelfPermission(context, mediaPermission(video)) == PackageManager.PERMISSION_GRANTED

private fun loadMedia(context: Context, video: Boolean): List<MediaEntry> {
    val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = if (video) arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.Video.Media.DURATION)
        else arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
    val result = mutableListOf<MediaEntry>()
    try {
        context.contentResolver.query(collection, projection, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val durationCol = if (video) cursor.getColumnIndex(MediaStore.Video.Media.DURATION) else -1
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                result += MediaEntry(
                    id = id,
                    name = cursor.getString(nameCol)?.takeIf(String::isNotBlank) ?: if (video) "فيديو" else "صورة",
                    uri = Uri.withAppendedPath(collection, id.toString()),
                    duration = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                )
            }
        }
    } catch (_: Exception) { }
    return result
}

private fun mediaTime(ms: Int): String {
    val seconds = (ms.coerceAtLeast(0) / 1000)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RoyalTVPremiumMediaLibrary(modifier: Modifier = Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val configuration = LocalConfiguration.current
    val isTelevision = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }
    val isTabletLayout = configuration.screenWidthDp >= 600
    val controlIconSize = when { isTelevision -> 30.dp; isTabletLayout -> 26.dp; else -> 22.dp }
    var imagesAllowed by remember { mutableStateOf(hasMediaPermission(context, false)) }
    var videosAllowed by remember { mutableStateOf(hasMediaPermission(context, true)) }
    var images by remember { mutableStateOf(emptyList<MediaEntry>()) }
    var videos by remember { mutableStateOf(emptyList<MediaEntry>()) }
    var mediaRefreshVersion by remember { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf("home") }
    var imageIndex by rememberSaveable { mutableIntStateOf(0) }
    var playingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val playing = videos.firstOrNull { it.id == playingId }
    var immersive by rememberSaveable { mutableStateOf(false) }
    var videoFullscreen by rememberSaveable { mutableStateOf(false) }
    var slideshowMode by rememberSaveable { mutableIntStateOf(0) }
    var slideshow by rememberSaveable { mutableStateOf(false) }
    var imageFit by rememberSaveable { mutableStateOf(true) }
    var imageControlsVisible by rememberSaveable { mutableStateOf(true) }
    val imageFocusRequester = remember { FocusRequester() }

    DisposableEffect(videoFullscreen, immersive, hostView) {
        val window = (context as? android.app.Activity)?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, hostView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            // ROYAL TV keeps Android navigation/status overlays out of every app section,
            // not only the dedicated fullscreen player, so they cannot cover the broadcast identity.
            controller.hide(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= 29) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        onDispose {
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                val controller = WindowCompat.getInsetsController(window, hostView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        mediaRefreshVersion++
    }

    fun refresh() {
        mediaRefreshVersion++
    }
    LaunchedEffect(mediaRefreshVersion) {
        val allowImages = hasMediaPermission(context, false)
        val allowVideos = hasMediaPermission(context, true)
        imagesAllowed = allowImages
        videosAllowed = allowVideos
        val loaded = withContext(Dispatchers.IO) {
            val loadedImages = if (allowImages) loadMedia(context.applicationContext, false) else emptyList()
            val loadedVideos = if (allowVideos) loadMedia(context.applicationContext, true) else emptyList()
            loadedImages to loadedVideos
        }
        images = loaded.first
        videos = loaded.second
    }
    LaunchedEffect(page, immersive) {
        if (isTelevision && page == "image" && playing == null) {
            runCatching { imageFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(page, immersive, imageControlsVisible) {
        if (page == "image" && immersive && imageControlsVisible) {
            delay(3200)
            imageControlsVisible = false
        }
    }
    LaunchedEffect(slideshow, imageIndex, slideshowMode, images.size) {
        if (slideshow && images.size > 1) {
            delay(4500)
            imageIndex = when (slideshowMode) {
                1 -> (0 until images.size).filter { it != imageIndex }.random()
                2 -> (imageIndex - 1 + images.size) % images.size
                else -> (imageIndex + 1) % images.size
            }
        }
    }

    fun back() {
        when {
            playing != null && videoFullscreen -> videoFullscreen = false
            playing != null -> playingId = null
            page == "image" && immersive -> { immersive = false; imageControlsVisible = true }
            page == "image" -> { page = "photos"; slideshow = false }
            page != "home" -> { page = "home"; immersive = false; slideshow = false }
            else -> onBack()
        }
    }
    BackHandler { back() }

    Box(modifier.fillMaxSize().background(MediaInk)) {
        Column(Modifier.fillMaxSize().then(if (videoFullscreen || immersive) Modifier else Modifier.padding(horizontal = 20.dp, vertical = 12.dp))) {
            if (!immersive && !videoFullscreen && playing == null) {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MediaAction("رجوع", Icons.Filled.ArrowBack, ::back, iconSize = controlIconSize)
                    Spacer(Modifier.weight(1f))
                    Text("ROYAL MEDIA", color = MediaGold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.weight(1f))
                    MediaAction("تحديث", Icons.Filled.SkipNext, ::refresh, iconSize = controlIconSize)
                }
            }

            when {
                playing != null -> {
                    Column(Modifier.fillMaxSize()) {
                        RoyalPremiumVideoPlayer(
                            media = playing!!,
                            onClose = { playingId = null; videoFullscreen = false },
                            fullscreen = videoFullscreen,
                            onFullscreenChange = { videoFullscreen = it },
                            modifier = if (videoFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
                        )
                        if (!videoFullscreen) {
                            Text("الفيديوهات التالية", color = MediaText, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(1),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(videos.filterNot { it.id == playing!!.id }, key = { it.id }) { item ->
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Transparent)
                                            .clickable { playingId = item.id }.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.width(150.dp).height(84.dp).clip(RoundedCornerShape(9.dp))) {
                                            MediaThumbnail(item.uri, true, Modifier.fillMaxSize())
                                            Box(Modifier.fillMaxSize().clickable { playingId = item.id })
                                        }
                                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                            Text(item.name, color = MediaText, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(mediaTime(item.duration.toInt()), color = MediaGold, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                page == "home" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("الفيديوهات", color = MediaText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        MediaAction("الصور", Icons.Filled.Image, { refresh(); page = "photos" }, iconSize = controlIconSize)
                        MediaAction("تحديث", Icons.Filled.SkipNext, ::refresh, iconSize = controlIconSize)
                    }
                    if (videos.isEmpty()) {
                        MediaEmpty("لا توجد فيديوهات أو لم يتم منح الإذن") {
                            permission.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(if (isTelevision) 260.dp else if (isTabletLayout) 230.dp else 165.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(videos, key = { it.id }) { item ->
                                Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { playingId = item.id }.padding(4.dp)) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(9.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                        MediaThumbnail(item.uri, true, Modifier.fillMaxSize())
                                        Box(Modifier.fillMaxSize().clickable { playingId = item.id })
                                        Icon(Icons.Filled.PlayArrow, null, tint = MediaGold, modifier = Modifier.size(44.dp).background(MediaInk.copy(alpha = .42f), CircleShape).padding(7.dp))
                                        Text(mediaTime(item.duration.toInt()), color = MediaText,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(MediaInk.copy(alpha = .65f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp), fontSize = 11.sp)
                                    }
                                    Text(item.name, color = MediaText, fontWeight = FontWeight.Medium, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp, start = 3.dp))
                                }
                            }
                        }
                    }
                    if (!imagesAllowed || !videosAllowed) {
                        MediaAction("السماح بالوصول إلى الوسائط", Icons.Filled.Image, onClick = {
                            val perms = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                            permission.launch(perms)
                        }, iconSize = controlIconSize)
                    }
                }
                page == "videos" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("الفيديوهات", color = MediaText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${videos.size} فيديو", color = MediaGold)
                    }
                    if (videos.isEmpty()) MediaEmpty("لا توجد فيديوهات أو لم يتم منح الإذن") {
                        permission.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(if (isTelevision) 260.dp else if (isTabletLayout) 230.dp else 165.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(videos, key = { it.id }) { item ->
                                Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { playingId = item.id }.padding(4.dp)) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(9.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                        MediaThumbnail(item.uri, true, Modifier.fillMaxSize())
                                        Box(Modifier.fillMaxSize().clickable { playingId = item.id })
                                        Icon(Icons.Filled.PlayArrow, null, tint = MediaGold, modifier = Modifier.size(44.dp).background(MediaInk.copy(alpha = .42f), CircleShape).padding(7.dp))
                                        Text(mediaTime(item.duration.toInt()), color = MediaText,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(MediaInk.copy(alpha = .65f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp), fontSize = 11.sp)
                                    }
                                    Text(item.name, color = MediaText, fontWeight = FontWeight.Medium, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp, start = 3.dp))
                                }
                            }
                        }
                    }
                }
                page == "photos" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("معرض الصور", color = MediaText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${images.size} صورة", color = MediaGold)
                        MediaAction("شرائح", Icons.Filled.Slideshow, onClick = { if (images.isNotEmpty()) { imageIndex = 0; page = "image"; slideshow = true } })
                    }
                    if (images.isEmpty()) MediaEmpty("لا توجد صور أو لم يتم منح الإذن") {
                        permission.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                    } else {
                        LazyVerticalGrid(columns = GridCells.Adaptive(142.dp), contentPadding = PaddingValues(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            items(images, key = { it.id }) { item ->
                                val index = images.indexOf(item)
                                Column(Modifier.clip(RoundedCornerShape(13.dp)).background(MediaPanel).clickable { imageIndex = index; page = "image" }.padding(6.dp)) {
                                    MediaThumbnail(item.uri, false, Modifier.fillMaxWidth().height(122.dp).clip(RoundedCornerShape(9.dp)))
                                    // أسماء الصور مخفية؛ المعرض يعرض الصورة فقط.
                                }
                            }
                        }
                    }
                }
                page == "image" && images.isNotEmpty() -> {
                    val index = imageIndex.coerceIn(0, images.lastIndex)
                    val selected = images[index]
                    Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)
                        .pointerInput(immersive) { detectTapGestures { if (immersive) imageControlsVisible = !imageControlsVisible } }
                        .focusRequester(imageFocusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.nativeKeyEvent.keyCode) {
                                android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                    if (immersive && imageControlsVisible) false else {
                                        imageIndex = (index - 1 + images.size) % images.size
                                        imageControlsVisible = true
                                        true
                                    }
                                }
                                android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    if (immersive && imageControlsVisible) false else {
                                        imageIndex = (index + 1) % images.size
                                        imageControlsVisible = true
                                        true
                                    }
                                }
                                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                                android.view.KeyEvent.KEYCODE_ENTER -> {
                                    if (immersive && imageControlsVisible) false
                                    else {
                                        if (immersive) imageControlsVisible = true
                                        else slideshow = !slideshow
                                        true
                                    }
                                }
                                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                    slideshow = !slideshow
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusable(), contentAlignment = Alignment.Center) {
                        MediaThumbnail(selected.uri, false, Modifier.fillMaxSize(), fit = imageFit)
                        if (!immersive) {
                            Text("${index + 1} / ${images.size}", color = MediaText, modifier = Modifier.align(Alignment.BottomCenter).background(MediaInk.copy(alpha = .38f), RoundedCornerShape(10.dp)).padding(8.dp), maxLines = 1)
                        }
                        if (immersive && imageControlsVisible) {
                            MediaAction("إغلاق العرض", Icons.Filled.Close, { immersive = false; imageControlsVisible = true }, Modifier.align(Alignment.TopEnd).padding(12.dp))
                        }
                    }
                    if (!immersive) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            maxItemsInEachRow = if (isTelevision) 7 else if (isTabletLayout) 5 else 3
                        ) {
                            MediaAction("السابق", Icons.Filled.SkipPrevious, { imageIndex = (index - 1 + images.size) % images.size })
                            MediaAction("التالي", Icons.Filled.SkipNext, { imageIndex = (index + 1) % images.size })
                            MediaAction(if (imageFit) "احتواء" else "ملء", Icons.Filled.Fullscreen, { imageFit = !imageFit })
                            MediaAction("ملء الشاشة", Icons.Filled.Fullscreen, { immersive = true; imageControlsVisible = true })
                            MediaAction("النمط: " + listOf("تتابعي", "عشوائي", "عكسي")[slideshowMode], Icons.Filled.Slideshow, { slideshowMode = (slideshowMode + 1) % 3 })
                            if (slideshow) MediaAction("إيقاف الشرائح", Icons.Filled.Close, onClick = { slideshow = false; page = "photos" })
                            else MediaAction("بدء الشرائح", Icons.Filled.Slideshow, onClick = { slideshow = true })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun RoyalPremiumVideoPlayer(
    media: MediaEntry,
    onClose: () -> Unit,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var duration by remember { mutableIntStateOf(0) }
    var position by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var dragging by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val playerFocusRequester = remember { FocusRequester() }
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    LaunchedEffect(media.uri) {
        controlsVisible = true
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)) {
            runCatching { playerFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(media.uri, videoView) {
        while (videoView != null) {
            videoView?.let { view ->
                if (view.isPlaying) {
                    position = view.currentPosition
                    duration = view.duration.coerceAtLeast(0)
                    isPlaying = true
                } else {
                    isPlaying = false
                    if (!dragging) position = view.currentPosition
                }
            }
            delay(400)
        }
    }
    LaunchedEffect(controlsVisible, isPlaying, fullscreen) {
        if (controlsVisible) {
            delay(3200)
            controlsVisible = false
        }
    }
    DisposableEffect(media.uri) {
        onDispose { videoView?.stopPlayback() }
    }
    BackHandler(enabled = fullscreen) { onFullscreenChange(false) }

    Box(
        modifier = modifier
            .then(if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            .background(Color.Black)
            .pointerInput(media.uri) { detectTapGestures { controlsVisible = !controlsVisible } }
            .focusRequester(playerFocusRequester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!controlsVisible) {
                            videoView?.let { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) }
                            controlsVisible = true
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!controlsVisible) {
                            videoView?.let { it.seekTo((it.currentPosition + 10_000).coerceAtMost(duration)) }
                            controlsVisible = true
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_UP,
                    android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        videoView?.let { if (it.isPlaying) it.pause() else it.start() }
                        isPlaying = videoView?.isPlaying == true
                        controlsVisible = true
                        true
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                    android.view.KeyEvent.KEYCODE_ENTER -> {
                        if (!controlsVisible) {
                            videoView?.let { if (it.isPlaying) it.pause() else it.start() }
                            isPlaying = videoView?.isPlaying == true
                            controlsVisible = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .focusable()
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VideoView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    isFocusable = false
                    isFocusableInTouchMode = false
                    videoView = this
                    tag = media.uri.toString()
                    setVideoURI(media.uri)
                    setOnPreparedListener { player ->
                        duration = player.duration.coerceAtLeast(0)
                        player.start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        position = duration
                    }
                }
            },
            update = { view ->
                if (view.tag != media.uri.toString()) {
                    view.tag = media.uri.toString()
                    view.setVideoURI(media.uri)
                    view.setOnPreparedListener { player ->
                        duration = player.duration.coerceAtLeast(0)
                        player.start()
                        isPlaying = true
                    }
                }
            }
        )

        if (controlsVisible) {
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .background(MediaInk.copy(alpha = .78f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaIconButton(Icons.Filled.Close, "إغلاق") { onClose() }
                Text(media.name, color = MediaText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                MediaIconButton(if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, if (fullscreen) "تصغير" else "ملء الشاشة") {
                    onFullscreenChange(!fullscreen)
                    controlsVisible = true
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(MediaInk.copy(alpha = .84f)).padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { dragging = true; position = it.toInt() },
                    onValueChangeFinished = { videoView?.seekTo(position); dragging = false },
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    modifier = Modifier.fillMaxWidth().focusable()
                )
                val configuration = LocalConfiguration.current
                val television = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.Center,
                    maxItemsInEachRow = if (television) 7 else if (configuration.screenWidthDp >= 600) 6 else 4
                ) {
                    Text(mediaTime(position), color = MediaText, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp))
                    MediaIconButton(Icons.Filled.Replay10, "رجوع 10 ثوان") {
                        videoView?.let { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) }
                    }
                    MediaIconButton(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "إيقاف مؤقت" else "تشغيل") {
                        videoView?.let { if (it.isPlaying) it.pause() else it.start() }
                        isPlaying = videoView?.isPlaying == true
                        controlsVisible = true
                    }
                    MediaIconButton(Icons.Filled.FastForward, "تقديم 10 ثوان") {
                        videoView?.let { it.seekTo((it.currentPosition + 10_000).coerceAtMost(duration)) }
                    }
                    MediaIconButton(Icons.Filled.VolumeDown, "خفض الصوت") {
                        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                    }
                    MediaIconButton(Icons.Filled.VolumeUp, "رفع الصوت") {
                        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                    }
                    Text(mediaTime(duration), color = MediaText, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp))
                }
            }
        }
    }
}

private fun loadVideoThumbnail(context: Context, uri: Uri): android.graphics.Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching {
                context.contentResolver.loadThumbnail(uri, android.util.Size(640, 360), null)
            }.getOrNull() ?: createLegacyVideoThumbnail(context, uri)
        } else {
            createLegacyVideoThumbnail(context, uri)
        }
    }.getOrNull()
}

private fun createLegacyVideoThumbnail(context: Context, uri: Uri): android.graphics.Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        if (Build.VERSION.SDK_INT >= 27) {
            retriever.getScaledFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 640, 360)
        } else {
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
private fun MediaThumbnail(uri: Uri, video: Boolean, modifier: Modifier = Modifier, fit: Boolean = false) {
    val context = LocalContext.current
    val thumbnail by produceState<android.graphics.Bitmap?>(initialValue = null, uri, video) {
        value = if (video) withContext(Dispatchers.IO) {
            loadVideoThumbnail(context.applicationContext, uri)
        } else null
    }
    AndroidView(modifier = modifier, factory = { ctx ->
        ImageView(ctx).apply {
            scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(android.graphics.Color.BLACK)
            if (!video) setImageURI(uri) else setImageBitmap(thumbnail)
            tag = uri.toString()
        }
    }, update = { view ->
        view.scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        if (view.tag != uri.toString()) {
            view.tag = uri.toString()
            if (!video) view.setImageURI(uri) else view.setImageBitmap(thumbnail)
        } else if (video) {
            view.setImageBitmap(thumbnail)
        }
    })
}

@Composable
private fun MediaHomeCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, count: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(MediaPanel).border(1.dp, MediaGold.copy(alpha = .55f), RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(18.dp)) {
        Icon(icon, null, tint = MediaGold, modifier = Modifier.size(42.dp))
        Text(title, color = MediaText, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        Text(subtitle, color = MediaText.copy(alpha = .68f), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
        Text("$count عنصر", color = MediaGold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun MediaAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, iconSize: androidx.compose.ui.unit.Dp = 22.dp) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val television = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }
    val tablet = configuration.screenWidthDp >= 600
    val resolvedIconSize = when { television -> maxOf(iconSize, 30.dp); tablet -> maxOf(iconSize, 26.dp); else -> minOf(iconSize, 23.dp) }
    val labelSize = when { television -> 14.sp; tablet -> 13.sp; else -> 11.sp }
    val horizontalPadding = when { television -> 14.dp; tablet -> 11.dp; else -> 7.dp }
    val verticalPadding = when { television -> 11.dp; tablet -> 9.dp; else -> 7.dp }
    Row(
        modifier.clip(CircleShape).background(Color.Transparent).clickable(onClick = onClick).focusable()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (television) 9.dp else 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = MediaGold, modifier = Modifier.size(resolvedIconSize))
        Text(label, color = MediaText, fontSize = labelSize, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun MediaIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val television = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }
    val iconSize = when { television -> 32.dp; config.screenWidthDp >= 600 -> 28.dp; else -> 23.dp }
    val touchPadding = when { television -> 14.dp; config.screenWidthDp >= 600 -> 12.dp; else -> 8.dp }
    Column(Modifier.clip(CircleShape).background(Color.Transparent).clickable(onClick = onClick).focusable().padding(horizontal = touchPadding, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = MediaGold, modifier = Modifier.size(iconSize))
        if (television || config.screenWidthDp >= 600) {
            Text(label, color = MediaText, fontSize = if (television) 12.sp else 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MediaEmpty(message: String, onPermission: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, color = MediaText)
            MediaAction("منح الإذن", Icons.Filled.Image, onPermission)
        }
    }
}
