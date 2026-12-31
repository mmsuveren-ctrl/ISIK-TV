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
    TvChannel("TRT 1", "https://tv-trt1.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("TRT Haber", "https://tv-trthaber.medya.trt.com.tr/master.m3u8", "Haber"),
    TvChannel("TRT Spor", "https://tv-trtspor1.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("TRT Spor Yıldız", "https://tv-trtspor2.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("TRT Belgesel", "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", "Belgesel"),
    TvChannel("TRT Çocuk", "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", "Çocuk"),
    TvChannel("TRT Müzik", "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8", "Müzik"),
    TvChannel("TRT Türk", "https://tv-trtturk.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("TRT Avaz", "https://tv-trtavaz.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("TRT Kurdi", "https://tv-trtkurdi.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("TRT World", "https://tv-trtworld.medya.trt.com.tr/master.m3u8", "Haber"),
    TvChannel("TRT EBA", "https://tv-eba.medya.trt.com.tr/master.m3u8", "Eğitim")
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
    var activeDialog by remember { mutableStateOf<String?>(null) } // "menu", "settings", "about", "changelog", "m3u"

    // Oynatıcı Durumları
    var isPlaying by remember { mutableStateOf(true) }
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
        }
    }

    LaunchedEffect(selectedIndex, channels) {
        if (channels.isNotEmpty() && selectedIndex in channels.indices) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isChannelDrawerOpen = !isChannelDrawerOpen }) {
                        Icon(Icons.Default.List, contentDescription = "Kanal Listesi", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = currentChannel?.name ?: "IŞIK TV",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${currentChannel?.group ?: "Canlı"} • v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFFAAAAAA),
                            fontSize = 12.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Harici Oynatıcı Butonu
                    IconButton(
                        onClick = { currentChannel?.let { openInExternalPlayer(it) } }
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Harici Oynatıcı", tint = Color.White)
                    }
                    // Ekran Döndürme Butonu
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
                    // Ana Menü / Ayarlar Butonu
                    IconButton(
                        onClick = { activeDialog = "menu" }
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Menü ve Ayarlar", tint = Color.White)
                    }
                }
            }

            // Alt Oynatma Kontrolleri (Önceki, Oynat/Duraklat, Sonraki, Ses -/+, Parlaklık -/+)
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
                    // Önceki Kanal
                    IconButton(onClick = {
                        if (channels.isNotEmpty()) {
                            selectedIndex = if (selectedIndex - 1 < 0) channels.size - 1 else selectedIndex - 1
                        }
                    }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Önceki Kanal", tint = Color.White)
                    }

                    // Ses Azalt
                    IconButton(onClick = { changeVolume(-1) }) {
                        Icon(Icons.Default.VolumeDown, contentDescription = "Ses Azalt", tint = Color.White)
                    }

                    // Oynat / Duraklat
                    IconButton(
                        on
