package com.isiktv.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class TvChannel(
    val name: String,
    val streamUrl: String,
    val group: String = "Ulusal"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            IsikTvApp()
        }
    }
}

fun getDefaultChannels(): List<TvChannel> = listOf(
    // Ulusal Kanallar
    TvChannel("TRT 1", "https://tv-trt1.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("ATV", "https://trkvz-live.ercdn.net/atvhd/atvhd.m3u8", "Ulusal"),
    TvChannel("Show TV", "https://ciner-live.ercdn.net/showtv/showtv.m3u8", "Ulusal"),
    TvChannel("Star TV", "https://dogus-live.daioncdn.net/startv/startv.m3u8", "Ulusal"),
    TvChannel("Kanal D", "https://demiroren-live.daioncdn.net/kanald/kanald.m3u8", "Ulusal"),
    TvChannel("NOW TV", "https://uyum-live.ercdn.net/foxtv/foxtv.m3u8", "Ulusal"),
    TvChannel("TV8", "https://tv8-live.daioncdn.net/tv8/tv8.m3u8", "Ulusal"),
    TvChannel("TV8.5", "https://tv8-live.daioncdn.net/tv8bucuk/tv8bucuk.m3u8", "Ulusal"),
    TvChannel("Kanal 7", "https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8", "Ulusal"),
    TvChannel("Beyaz TV", "https://beyaztv-live.daioncdn.net/beyaztv/beyaztv.m3u8", "Ulusal"),
    TvChannel("360 TV", "https://turkmedya-live.ercdn.net/tv360/tv360.m3u8", "Ulusal"),
    TvChannel("Teve2", "https://demiroren-live.daioncdn.net/teve2/teve2.m3u8", "Ulusal"),
    TvChannel("TLC", "https://dogus-live.daioncdn.net/tlc/tlc.m3u8", "Ulusal"),
    TvChannel("DMAX", "https://dogus-live.daioncdn.net/dmax/dmax.m3u8", "Ulusal"),
    TvChannel("A2", "https://trkvz-live.ercdn.net/a2tv/a2tv.m3u8", "Ulusal"),
    TvChannel("TRT Türk", "https://tv-trtturk.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("TRT Avaz", "https://tv-trtavaz.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("TRT Kurdi", "https://tv-trtkurdi.medya.trt.com.tr/master.m3u8", "Ulusal"),

    // Haber Kanalları
    TvChannel("TRT Haber", "https://tv-trthaber.medya.trt.com.tr/master.m3u8", "Haber"),
    TvChannel("Habertürk", "https://ciner-live.ercdn.net/haberturktv/haberturktv.m3u8", "Haber"),
    TvChannel("NTV", "https://dogus-live.daioncdn.net/ntv/ntv.m3u8", "Haber"),
    TvChannel("CNN Türk", "https://demiroren-live.daioncdn.net/cnnturk/cnnturk.m3u8", "Haber"),
    TvChannel("A Haber", "https://trkvz-live.ercdn.net/ahaberhd/ahaberhd.m3u8", "Haber"),
    TvChannel("Sözcü TV", "https://szctv-live.ercdn.net/szctv/szctv.m3u8", "Haber"),
    TvChannel("Halk TV", "https://halktv-live.daioncdn.net/halktv/halktv.m3u8", "Haber"),
    TvChannel("TV100", "https://tv100-live.daioncdn.net/tv100/tv100.m3u8", "Haber"),
    TvChannel("24 TV", "https://turkmedya-live.ercdn.net/tv24/tv24.m3u8", "Haber"),
    TvChannel("Bloomberg HT", "https://ciner-live.ercdn.net/bloomberght/bloomberght.m3u8", "Haber"),
    TvChannel("TRT World", "https://tv-trtworld.medya.trt.com.tr/master.m3u8", "Haber"),

    // Spor, Belgesel & Çocuk
    TvChannel("TRT Spor", "https://tv-trtspor1.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("TRT Spor Yıldız", "https://tv-trtspor2.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("A Spor", "https://trkvz-live.ercdn.net/asporhd/asporhd.m3u8", "Spor"),
    TvChannel("TRT Belgesel", "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", "Belgesel"),
    TvChannel("TRT Çocuk", "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", "Çocuk"),
    TvChannel("Minika Çocuk", "https://trkvz-live.ercdn.net/minikacocuk/minikacocuk.m3u8", "Çocuk"),
    TvChannel("TRT Müzik", "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8", "Müzik"),
    TvChannel("Dream Türk", "https://demiroren-live.daioncdn.net/dreamturk/dreamturk.m3u8", "Müzik")
)

fun parseM3uContent(content: String): List<TvChannel> {
    val result = mutableListOf<TvChannel>()
    val lines = content.lines()
    var currentName: String? = null
    var currentGroup = "Genel"

    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#EXTINF:")) {
            val commaIndex = line.lastIndexOf(',')
            currentName = if (commaIndex != -1 && commaIndex < line.length - 1) {
                line.substring(commaIndex + 1).trim()
            } else {
                "Kanal ${result.size + 1}"
            }
            val groupMatch = Regex("group-title=\"([^\"]*)\"").find(line)
            currentGroup = groupMatch?.groupValues?.get(1)?.ifBlank { "Genel" } ?: "Genel"
        } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
            val name = currentName ?: "Kanal ${result.size + 1}"
            result.add(TvChannel(name = name, streamUrl = line, group = currentGroup))
            currentName = null
        }
    }
    return result
}

@Composable
fun IsikTvApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("isik_tv_prefs", Context.MODE_PRIVATE) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var savedM3uUrl by remember { mutableStateOf(prefs.getString("m3u_url", "") ?: "") }
    var channels by remember { mutableStateOf(getDefaultChannels()) }
    var selectedIndex by remember { mutableIntStateOf(0) }

    // Arayüz Görünürlükleri
    var isChannelDrawerOpen by remember { mutableStateOf(true) }
    var isControlsVisible by remember { mutableStateOf(true) }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    // Oynatıcı Durumları
    var isPlaying by remember { mutableStateOf(true) }
    var streamStatusText by remember { mutableStateOf("Canlı") }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var currentVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var gestureIndicatorText by remember { mutableStateOf<String?>(null) }
    var orientationMode by remember { mutableStateOf(prefs.getString("orientation", "auto") ?: "auto") }

    // Güncelleme Durumu
    var updateStatus by remember { mutableStateOf("Sürüm kontrol edilmedi") }
    var latestReleaseUrl by remember { mutableStateOf<String?>(null) }

    var inputUrl by remember { mutableStateOf(savedM3uUrl) }
    var isLoading by remember { mutableStateOf(false) }

    fun applyOrientation(mode: String) {
        orientationMode = mode
        prefs.edit().putString("orientation", mode).apply()
        activity?.requestedOrientation = when (mode) {
            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
    }

    LaunchedEffect(Unit) {
        applyOrientation(orientationMode)
    }

    fun changeVolume(delta: Int) {
        val newVol = (currentVolume + delta).coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
        currentVolume = newVol
        val pct = ((newVol.toFloat() / maxVolume) * 100).roundToInt()
        gestureIndicatorText = "Ses: %$pct"
    }

    fun changeBrightness(delta: Float) {
        val newBright = (brightness + delta).coerceIn(0.05f, 1.0f)
        brightness = newBright
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = newBright
            win.attributes = lp
        }
        val pct = (newBright * 100).roundToInt()
        gestureIndicatorText = "Parlaklık: %$pct"
    }

    fun openInExternalPlayer(channel: TvChannel) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(channel.streamUrl), "video/*")
                putExtra("title", channel.name)
            }
            val chooser = Intent.createChooser(intent, "Harici Oynatıcı Seç (${channel.name})")
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Harici oynatıcı bulunamadı (VLC / MX Player kurun)", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun loadM3uFromUrl(urlStr: String, showToast: Boolean = true) {
        if (urlStr.isBlank()) {
            channels = getDefaultChannels()
            selectedIndex = 0
            return
        }
        isLoading = true
        try {
            val text = withContext(Dispatchers.IO) {
                URL(urlStr.trim()).readText(Charsets.UTF_8)
            }
            val parsed = parseM3uContent(text)
            if (parsed.isNotEmpty()) {
                channels = parsed
                selectedIndex = 0
                prefs.edit().putString("m3u_url", urlStr.trim()).apply()
                savedM3uUrl = urlStr.trim()
                if (showToast) {
                    Toast.makeText(context, "${parsed.size} kanal yüklendi", Toast.LENGTH_SHORT).show()
                }
            } else if (showToast) {
                Toast.makeText(context, "M3U içinde kanal bulunamadı", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            if (showToast) {
                Toast.makeText(context, "Liste yüklenemedi: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        } finally {
            isLoading = false
        }
    }

    suspend fun checkGitHubUpdate() {
        updateStatus = "GitHub kontrol ediliyor..."
        try {
            val result = withContext(Dispatchers.IO) {
                val url = URL("https://api.github.com/repos/mmsuveren-ctrl/ISIK-TV/releases/latest")
                val conn = url.openConnection() as HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                if (conn.responseCode == 200) {
                    conn.inputStream.bufferedReader().readText()
                } else {
                    null
                }
            }
            if (result != null) {
                val json = JSONObject(result)
                val tagName = json.optString("tag_name", BuildConfig.VERSION_NAME)
                val htmlUrl = json.optString("html_url", "https://github.com/mmsuveren-ctrl/ISIK-TV/releases")
                val cleanTag = tagName.removePrefix("v")
                if (cleanTag != BuildConfig.VERSION_NAME) {
                    updateStatus = "Yeni sürüm bulundu: v$cleanTag"
                    latestReleaseUrl = htmlUrl
                } else {
                    updateStatus = "Uygulamanız güncel (v${BuildConfig.VERSION_NAME})"
                    latestReleaseUrl = null
                }
            } else {
                updateStatus = "Henüz yayınlanmış yeni sürüm yok (Mevcut: v${BuildConfig.VERSION_NAME})"
            }
        } catch (e: Exception) {
            updateStatus = "Güncelleme kontrolü başarısız: Bağlantı hatası"
        }
    }

    LaunchedEffect(Unit) {
        if (savedM3uUrl.isNotBlank()) {
            loadM3uFromUrl(savedM3uUrl, showToast = false)
        }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    streamStatusText = "Yayın açılmadı (Link değişmiş olabilir - Harici oynatıcı veya M3U deneyin)"
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    streamStatusText = when (playbackState) {
                        Player.STATE_BUFFERING -> "Yükleniyor..."
                        Player.STATE_READY -> "Canlı"
                        else -> streamStatusText
                    }
                }
            })
        }
    }

    LaunchedEffect(selectedIndex, channels) {
        if (channels.isNotEmpty() && selectedIndex in channels.indices) {
            streamStatusText = "Bağlanıyor..."
            val mediaItem = MediaItem.fromUri(channels[selectedIndex].streamUrl)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            isPlaying = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler(enabled = true) {
        when {
            activeDialog != null -> activeDialog = null
            isChannelDrawerOpen -> isChannelDrawerOpen = false
            isControlsVisible -> isControlsVisible = false
            else -> {
                isChannelDrawerOpen = true
                isControlsVisible = true
            }
        }
    }

    val currentChannel = channels.getOrNull(selectedIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (isChannelDrawerOpen) {
                                isChannelDrawerOpen = false
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (!isChannelDrawerOpen && activeDialog == null) {
                                isChannelDrawerOpen = true
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_CHANNEL_UP -> {
                            if (channels.isNotEmpty()) selectedIndex = (selectedIndex + 1) % channels.size
                            true
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            if (channels.isNotEmpty()) {
                                selectedIndex = if (selectedIndex - 1 < 0) channels.size - 1 else selectedIndex - 1
                            }
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { gestureIndicatorText = null },
                    onDragCancel = { gestureIndicatorText = null }
                ) { change, dragAmount ->
                    change.consume()
                    val width = size.width
                    val isLeftSide = change.position.x < width / 2f
                    if (kotlin.math.abs(dragAmount.y) > kotlin.math.abs(dragAmount.x)) {
                        if (isLeftSide) {
                            changeBrightness(-dragAmount.y / 800f)
                        } else {
                            if (dragAmount.y < -25f) changeVolume(1)
                            else if (dragAmount.y > 25f) changeVolume(-1)
                        }
                    }
                }
            }
            .clickable {
                isControlsVisible = !isControlsVisible
                if (!isControlsVisible) isChannelDrawerOpen = false
            }
    ) {
        // Video Oynatıcı
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Ortada Ses / Parlaklık Kaydırma Göstergesi
        if (gestureIndicatorText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC000000), RoundedCornerShape(12.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Text(
                    text = gestureIndicatorText!!,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Üst Bilgi ve Menü Barı
        if (isControlsVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xCC0A0A0A))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = { isChannelDrawerOpen = !isChannelDrawerOpen }) {
                        Icon(Icons.Default.List, contentDescription = "Kanal Listesi", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = currentChannel?.name ?: "IŞIK TV",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${currentChannel?.group ?: "Ulusal"} • $streamStatusText • v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFFAAAAAA),
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { currentChannel?.let { openInExternalPlayer(it) } }
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Harici Oynatıcı", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            val nextMode = when (orientationMode) {
                                "auto" -> "landscape"
                                "landscape" -> "portrait"
                                else -> "auto"
                            }
                            applyOrientation(nextMode)
                            val label = when (nextMode) {
                                "landscape" -> "Yatay Mod"
                                "portrait" -> "Dikey Mod"
                                else -> "Otomatik Döndürme"
                            }
                            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Default.ScreenRotation, contentDescription = "Ekran Döndür", tint = Color.White)
                    }
                    IconButton(
                        onClick = { activeDialog = "menu" }
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Menü ve Ayarlar", tint = Color.White)
                    }
                }
            }

            // Alt Oynatma Kontrolleri
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0xCC0A0A0A))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (channels.isNotEmpty()) {
                            selectedIndex = if (selectedIndex - 1 < 0) channels.size - 1 else selectedIndex - 1
                        }
                    }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Önceki Kanal", tint = Color.White)
                    }

                    IconButton(onClick = { changeVolume(-1) }) {
                        Icon(Icons.Default.VolumeDown, contentDescription = "Ses Azalt", tint = Color.White)
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                                isPlaying = false
                            } else {
                                exoPlayer.play()
                                isPlaying = true
                            }
                        },
                        modifier = Modifier
                            .background(Color(0xFFE50914), CircleShape)
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Oynat/Duraklat",
                            tint = Color.White
                        )
                    }

                    IconButton(onClick = { changeVolume(1) }) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Ses Artır", tint = Color.White)
                    }

                    IconButton(onClick = {
                        val nextB = if (brightness >= 0.9f) 0.25f else brightness + 0.25f
                        changeBrightness(nextB - brightness)
                    }) {
                        Icon(Icons.Default.BrightnessMedium, contentDescription = "Parlaklık", tint = Color.White)
                    }

                    IconButton(onClick = {
                        if (channels.isNotEmpty()) {
                            selectedIndex = (selectedIndex + 1) % channels.size
                        }
                    }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Sonraki Kanal", tint = Color.White)
                    }
                }
            }
        }

        // Sol Kanal Listesi Paneli
        if (isChannelDrawerOpen) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(290.dp)
                    .background(Color(0xEB0D0D0D))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "IŞIK TV (${channels.size})",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        inputUrl = savedM3uUrl
                        activeDialog = "m3u"
                    }) {
                        Text("+ M3U", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                    }
                }

                if (isLoading) {
                    Text("Liste yükleniyor...", color = Color.Gray, fontSize = 12.sp)
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(channels) { index, channel ->
                        var isFocused by remember { mutableStateOf(false) }
                        val isSelected = index == selectedIndex

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isFocused = it.isFocused }
                                .focusable()
                                .background(
                                    color = when {
                                        isFocused -> Color(0xFFE50914)
                                        isSelected -> Color(0xFF2C2C2C)
                                        else -> Color(0xFF191919)
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .border(
                                    width = if (isFocused) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedIndex = index }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}. ${channel.name}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = channel.group,
                                    color = Color.Gray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // MENÜ SAYFASI
        if (activeDialog == "menu") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("IŞIK TV Menü", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuRowButton("M3U Oynatma Listesi Ekle / Düzenle") {
                            inputUrl = savedM3uUrl
                            activeDialog = "m3u"
                        }
                        MenuRowButton("Harici Oynatıcıda Aç (VLC / MX)") {
                            activeDialog = null
                            currentChannel?.let { openInExternalPlayer(it) }
                        }
                        MenuRowButton("Ayarlar ve Güncelleme") {
                            activeDialog = "settings"
                        }
                        MenuRowButton("Değişiklik Geçmişi (Changelog)") {
                            activeDialog = "changelog"
                        }
                        MenuRowButton("Hakkında & Sürüm Bilgisi") {
                            activeDialog = "about"
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("Kapat", color = Color.LightGray)
                    }
                }
            )
        }

        // AYARLAR & OTOMATİK GÜNCELLEME SAYFASI
        if (activeDialog == "settings") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("Ayarlar", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Text("Ekran Yönü:", color = Color.LightGray, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { applyOrientation("auto") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (orientationMode == "auto") Color(0xFFE50914) else Color(0xFF2C2C2C)
                                )
                            ) { Text("Otomatik", fontSize = 12.sp) }
                            Button(
                                onClick = { applyOrientation("landscape") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (orientationMode == "landscape") Color(0xFFE50914) else Color(0xFF2C2C2C)
                                )
                            ) { Text("Yatay", fontSize = 12.sp) }
                            Button(
                                onClick = { applyOrientation("portrait") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (orientationMode == "portrait") Color(0xFFE50914) else Color(0xFF2C2C2C)
                                )
                            ) { Text("Dikey", fontSize = 12.sp) }
                        }

                        HorizontalDivider(color = Color.DarkGray)

                        Text("Otomatik Güncelleme (GitHub):", color = Color.LightGray, fontSize = 13.sp)
                        Text(updateStatus, color = Color.White, fontSize = 13.sp)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { scope.launch { checkGitHubUpdate() } },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C2C))
                            ) {
                                Text("Güncellemeleri Denetle", color = Color.White, fontSize = 12.sp)
                            }
                            if (latestReleaseUrl != null) {
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(latestReleaseUrl))
                                        context.startActivity(intent)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914))
                                ) {
                                    Text("İndir", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = "menu" }) {
                        Text("Geri", color = Color.LightGray)
                    }
                }
            )
        }

        // HAKKINDA SAYFASI
        if (activeDialog == "about") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("Hakkında", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("IŞIK TV", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Versiyon: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", color = Color(0xFFE50914), fontSize = 14.sp)
                        Text(
                            "Android telefonlar ve Google TV / Android TV cihazları için geliştirilmiş reklamsız M3U / HLS canlı yayın oynatıcısı.",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                        Text("Altyapı: Media3 ExoPlayer & Jetpack Compose", color = Color.Gray, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = "menu" }) {
                        Text("Geri", color = Color.LightGray)
                    }
                }
            )
        }

        // CHANGELOG SAYFASI
        if (activeDialog == "changelog") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("Değişiklik Geçmişi", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Text("v1.1 (Güncel)", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                        Text(
                            "• 37 ulusal, haber, spor, belgesel ve çocuk kanalı eklendi\n" +
                            "• Oynatıcı kontrolleri eklendi (Ses +/-, Parlaklık, Önceki/Sonraki Kanal, Duraklat/Oynat)\n" +
                            "• Ekranda yukarı/aşağı kaydırma ile ses ve parlaklık ayarı eklendi\n" +
                            "• Menü, Ayarlar, Hakkında ve Changelog sayfaları eklendi\n" +
                            "• Harici oynatıcı (VLC / MX Player) desteği eklendi\n" +
                            "• Yatay / Dikey / Otomatik ekran döndürme desteği eklendi\n" +
                            "• GitHub üzerinden otomatik güncelleme kontrolü eklendi",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                        HorizontalDivider(color = Color.DarkGray)
                        Text("v1.0", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "• İlk sürüm: Temel M3U/M3U8 oynatıcı ve TRT kanal listesi.",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = "menu" }) {
                        Text("Geri", color = Color.LightGray)
                    }
                }
            )
        }

        // M3U URL EKLEME SAYFASI
        if (activeDialog == "m3u") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("M3U / M3U8 Oynatma Listesi", color = Color.White) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Kendi M3U linkinizi yapıştırın veya alttan hazır Türkiye listesini tek tıkla doldurun:",
                            color = Color(0xFFCCCCCC),
                            fontSize = 13.sp
                        )
                        OutlinedTextField(
                            value = inputUrl,
                            onValueChange = { inputUrl = it },
                            singleLine = true,
                            placeholder = { Text("https://.../tr.m3u", color = Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFE50914),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(
                            onClick = {
                                inputUrl = "https://iptv-org.github.io/iptv/countries/tr.m3u"
                            }
                        ) {
                            Text("Hazır Liste Doldur (iptv-org Türkiye)", color = Color(0xFF64B5F6), fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeDialog = null
                            if (inputUrl.isBlank()) {
                                prefs.edit().remove("m3u_url").apply()
                                savedM3uUrl = ""
                                channels = getDefaultChannels()
                                selectedIndex = 0
                            } else {
                                scope.launch { loadM3uFromUrl(inputUrl) }
                            }
                        }
                    ) {
                        Text("Kaydet ve Yükle", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("İptal", color = Color.LightGray)
                    }
                }
            )
        }
    }
}

@Composable
fun MenuRowButton(title: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(
                color = if (focused) Color(0xFFE50914) else Color(0xFF262626),
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = Color.White,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
