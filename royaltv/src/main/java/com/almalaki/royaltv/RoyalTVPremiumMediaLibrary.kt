package com.almalaki.royaltv

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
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
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

@Composable
fun RoyalTVPremiumMediaLibrary(modifier: Modifier = Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    var imagesAllowed by remember { mutableStateOf(hasMediaPermission(context, false)) }
    var videosAllowed by remember { mutableStateOf(hasMediaPermission(context, true)) }
    var images by remember { mutableStateOf(emptyList<MediaEntry>()) }
    var videos by remember { mutableStateOf(emptyList<MediaEntry>()) }
    var page by remember { mutableStateOf("home") }
    var imageIndex by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf<MediaEntry?>(null) }
    var immersive by remember { mutableStateOf(false) }
    var slideshow by remember { mutableStateOf(false) }
    var imageFit by remember { mutableStateOf(true) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        imagesAllowed = hasMediaPermission(context, false)
        videosAllowed = hasMediaPermission(context, true)
        images = if (imagesAllowed) loadMedia(context, false) else emptyList()
        videos = if (videosAllowed) loadMedia(context, true) else emptyList()
    }

    fun refresh() {
        imagesAllowed = hasMediaPermission(context, false)
        videosAllowed = hasMediaPermission(context, true)
        images = if (imagesAllowed) loadMedia(context, false) else emptyList()
        videos = if (videosAllowed) loadMedia(context, true) else emptyList()
    }
    LaunchedEffect(Unit) { refresh() }

    fun back() {
        when {
            playing != null -> playing = null
            page == "image" -> { page = "photos"; immersive = false; slideshow = false }
            page != "home" -> { page = "home"; immersive = false; slideshow = false }
            else -> onBack()
        }
    }
    BackHandler { back() }

    Box(modifier.fillMaxSize().background(MediaInk)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (!immersive) {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MediaAction("رجوع", Icons.Filled.ArrowBack, ::back)
                    Spacer(Modifier.weight(1f))
                    Text("ROYAL MEDIA", color = MediaGold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.weight(1f))
                    MediaAction("تحديث", Icons.Filled.SkipNext, ::refresh)
                }
            }

            when {
                playing != null -> RoyalPremiumVideoPlayer(
                    media = playing!!,
                    queue = videos,
                    onClose = { playing = null },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                page == "home" -> {
                    Text("مكتبتك المرئية", color = MediaText, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Text("صورك وفيديوهاتك بتجربة عرض جديدة", color = MediaText.copy(alpha = .65f), modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        MediaHomeCard("الفيديو", "مشاهدة وتشغيل وتحكم كامل", Icons.Filled.VideoLibrary, videos.size, Modifier.weight(1f)) {
                            refresh(); page = "videos"
                        }
                        MediaHomeCard("الصور", "معرض صور أنيق ومنظم", Icons.Filled.Image, images.size, Modifier.weight(1f)) {
                            refresh(); page = "photos"
                        }
                    }
                    if (!imagesAllowed || !videosAllowed) {
                        Spacer(Modifier.height(20.dp))
                        MediaAction("السماح بالوصول إلى الوسائط", Icons.Filled.Image, onClick = {
                            val perms = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                            permission.launch(perms)
                        })
                    }
                }
                page == "videos" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("الفيديوهات", color = MediaText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${videos.size} فيديو", color = MediaGold)
                    }
                    if (videos.isEmpty()) MediaEmpty("لا توجد فيديوهات أو لم يتم منح الإذن") {
                        permission.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                    } else {
                        LazyVerticalGrid(columns = GridCells.Adaptive(210.dp), contentPadding = PaddingValues(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
                            items(videos, key = { it.id }) { item ->
                                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(MediaPanel).border(1.dp, MediaGold.copy(alpha = .35f), RoundedCornerShape(16.dp)).clickable { playing = item }.padding(12.dp)) {
                                    Box(Modifier.fillMaxWidth().height(122.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                        MediaThumbnail(item.uri, true)
                                        Icon(Icons.Filled.PlayArrow, null, tint = MediaGold, modifier = Modifier.size(42.dp).background(MediaInk.copy(alpha = .75f), CircleShape).padding(6.dp))
                                        Text(mediaTime(item.duration.toInt()), color = MediaText, modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp).background(MediaInk.copy(alpha = .8f), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 11.sp)
                                    }
                                    Text(item.name, color = MediaText, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
                                    Text("تشغيل الآن", color = MediaGold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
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
                                    Text(item.name, color = MediaText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(7.dp))
                                }
                            }
                        }
                    }
                }
                page == "image" && images.isNotEmpty() -> {
                    val index = imageIndex.coerceIn(0, images.lastIndex)
                    val selected = images[index]
                    Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
                        MediaThumbnail(selected.uri, false, Modifier.fillMaxSize(), fit = imageFit)
                        if (!immersive) {
                            Text("${index + 1} / ${images.size}  •  ${selected.name}", color = MediaText, modifier = Modifier.align(Alignment.BottomCenter).background(MediaInk.copy(alpha = .75f), RoundedCornerShape(10.dp)).padding(10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (immersive) {
                            MediaAction("إغلاق العرض", Icons.Filled.Close, { immersive = false }, Modifier.align(Alignment.TopEnd).padding(12.dp))
                        }
                    }
                    if (!immersive) {
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MediaAction("السابق", Icons.Filled.SkipPrevious, { imageIndex = (index - 1 + images.size) % images.size })
                            MediaAction("التالي", Icons.Filled.SkipNext, { imageIndex = (index + 1) % images.size })
                            MediaAction(if (imageFit) "احتواء" else "ملء", Icons.Filled.Fullscreen, { imageFit = !imageFit })
                            MediaAction("ملء الشاشة", Icons.Filled.Fullscreen, { immersive = true })
                            if (slideshow) MediaAction("إيقاف الشرائح", Icons.Filled.Close, onClick = { slideshow = false; page = "photos" })
                        }
                        if (slideshow) {
                            LaunchedEffect(imageIndex) { delay(4500); imageIndex = (imageIndex + 1) % images.size }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoyalPremiumVideoPlayer(media: MediaEntry, queue: List<MediaEntry>, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var duration by remember { mutableIntStateOf(0) }
    var position by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    LaunchedEffect(media.uri, videoView) {
        while (videoView != null) {
            videoView?.let { view ->
                if (view.isPlaying) {
                    position = view.currentPosition
                    duration = view.duration.coerceAtLeast(0)
                    isPlaying = true
                } else isPlaying = false
            }
            delay(450)
        }
    }
    DisposableEffect(media.uri, videoView) { onDispose { videoView?.stopPlayback() } }

    Column(modifier.background(MediaInk)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MediaAction("إغلاق المشغل", Icons.Filled.Close, onClose)
            Spacer(Modifier.weight(1f))
            Text(media.name, color = MediaText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(3f))
            Spacer(Modifier.weight(1f))
            MediaAction(if (fullscreen) "إظهار التحكم" else "ملء الشاشة", if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, { fullscreen = !fullscreen })
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black),
            factory = { ctx ->
                VideoView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    videoView = this
                    setVideoURI(media.uri)
                    setOnPreparedListener { player -> duration = player.duration; player.start(); isPlaying = true }
                    setOnCompletionListener { isPlaying = false; position = duration }
                }
            },
            update = { view -> if (view.tag != media.uri.toString()) { view.tag = media.uri.toString(); view.setVideoURI(media.uri); view.setOnPreparedListener { player -> duration = player.duration; player.start(); isPlaying = true } } }
        )
        if (!fullscreen) {
            Slider(value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f, onValueChange = { position = it.toInt() }, onValueChangeFinished = { videoView?.seekTo(position) }, valueRange = 0f..duration.coerceAtLeast(1).toFloat(), modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).focusable())
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(mediaTime(position), color = MediaText, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(mediaTime(duration), color = MediaText, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                MediaIconButton(Icons.Filled.Replay10, "إرجاع 10 ثوان") { videoView?.let { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) } }
                MediaIconButton(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "إيقاف مؤقت" else "تشغيل") { videoView?.let { if (it.isPlaying) it.pause() else it.start(); isPlaying = it.isPlaying } }
                MediaIconButton(Icons.Filled.FastForward, "تقديم 10 ثوان") { videoView?.let { it.seekTo((it.currentPosition + 10_000).coerceAtMost(duration)) } }
                MediaIconButton(Icons.Filled.VolumeDown, "خفض الصوت") {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                }
                MediaIconButton(Icons.Filled.VolumeUp, "رفع الصوت") {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                }
            }
        }
    }
}

@Composable
private fun MediaThumbnail(uri: Uri, video: Boolean, modifier: Modifier = Modifier, fit: Boolean = false) {
    AndroidView(modifier = modifier, factory = { ctx ->
        ImageView(ctx).apply {
            scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(android.graphics.Color.BLACK)
            if (!video) setImageURI(uri) else {
                if (Build.VERSION.SDK_INT >= 29) {
                    try { setImageBitmap(ctx.contentResolver.loadThumbnail(uri, android.util.Size(640, 360), null)) } catch (_: Exception) { }
                }
            }
        }
    }, update = { view ->
        view.scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        if (view.tag != uri.toString()) { view.tag = uri.toString(); if (!video) view.setImageURI(uri) }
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
private fun MediaAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(11.dp)).background(MediaPanel).border(1.dp, MediaGold.copy(alpha = .65f), RoundedCornerShape(11.dp)).clickable(onClick = onClick).focusable().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = label, tint = MediaGold, modifier = Modifier.size(19.dp))
        Text(label, color = MediaText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MediaIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(13.dp)).background(MediaPanel).clickable(onClick = onClick).focusable().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = MediaGold, modifier = Modifier.size(27.dp))
        Text(label, color = MediaText, fontSize = 10.sp)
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
