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
import androidx.compose.material.icons.outlined.StarOutline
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
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

data class TvChannel(
    val id: String,
    val name: String,
    val streamUrl: String,
    val group: String = "Ulusal",
    val isFavorite: Boolean = false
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

// Türksat Standart Ulusal Kanal Sıralaması
val TURKSAT_ORDER = listOf(
    "trt 1", "trt1",
    "atv",
    "show tv", "show",
    "star tv", "star",
    "kanal d", "kanald",
    "now", "now tv", "fox", "fox tv",
    "tv8", "tv 8",
    "tv8.5", "tv 8.5", "tv8,5",
    "kanal 7", "kanal7",
    "beyaz tv", "beyaz",
    "360", "360 tv", "tv 360",
    "teve2", "teve 2",
    "tlc",
    "dmax",
    "a2",
    "trt haber",
    "haberturk", "habertürk",
    "ntv",
    "cnn turk", "cnn türk",
    "a haber", "ahaber",
    "sozcu tv", "sözcü tv", "szc",
    "halk tv",
    "tv100", "tv 100",
    "24 tv", "kanal 24",
    "bloomberg ht",
    "trt spor",
    "trt spor yildiz", "trt spor yıldız",
    "a spor", "aspor",
    "trt belgesel",
    "trt cocuk", "trt çocuk",
    "minika cocuk", "minika çocuk",
    "minika go",
    "trt muzik", "trt müzik",
    "dream turk", "dream türk",
    "kral pop", "kral tv",
    "trt turk", "trt türk",
    "trt avaz",
    "trt kurdi", "trt kürdi",
    "trt world",
    "trt eba"
)

fun getTurksatRank(name: String): Int {
    val clean = name.lowercase(Locale("tr", "TR"))
        .replace("hd", "")
        .replace("tr", "")
        .replace("(", "")
        .replace(")", "")
        .trim()
    val idx = TURKSAT_ORDER.indexOfFirst { key ->
        clean == key || clean.startsWith("$key ") || clean.contains(key)
    }
    return if (idx == -1) 999 else idx
}

fun sortByTurksat(list: List<TvChannel>): List<TvChannel> {
    return list.sortedWith(compareBy<TvChannel> { getTurksatRank(it.name) })
}

fun getDefaultChannels(): List<TvChannel> = listOf(
    TvChannel("c1", "TRT 1", "https://tv-trt1.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("c2", "ATV", "https://trkvz-live.ercdn.net/atvhd/atvhd.m3u8", "Ulusal"),
    TvChannel("c3", "Show TV", "https://ciner-live.ercdn.net/showtv/showtv.m3u8", "Ulusal"),
    TvChannel("c4", "Star TV", "https://dogus-live.daioncdn.net/startv/startv.m3u8", "Ulusal"),
    TvChannel("c5", "Kanal D", "https://demiroren-live.daioncdn.net/kanald/kanald.m3u8", "Ulusal"),
    TvChannel("c6", "NOW TV", "https://uyum-live.ercdn.net/foxtv/foxtv.m3u8", "Ulusal"),
    TvChannel("c7", "TV8", "https://tv8-live.daioncdn.net/tv8/tv8.m3u8", "Ulusal"),
    TvChannel("c8", "TV8.5", "https://tv8-live.daioncdn.net/tv8bucuk/tv8bucuk.m3u8", "Ulusal"),
    TvChannel("c9", "Kanal 7", "https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8", "Ulusal"),
    TvChannel("c10", "Beyaz TV", "https://beyaztv-live.daioncdn.net/beyaztv/beyaztv.m3u8", "Ulusal"),
    TvChannel("c11", "360 TV", "https://turkmedya-live.ercdn.net/tv360/tv360.m3u8", "Ulusal"),
    TvChannel("c12", "Teve2", "https://demiroren-live.daioncdn.net/teve2/teve2.m3u8", "Ulusal"),
    TvChannel("c13", "TLC", "https://dogus-live.daioncdn.net/tlc/tlc.m3u8", "Ulusal"),
    TvChannel("c14", "DMAX", "https://dogus-live.daioncdn.net/dmax/dmax.m3u8", "Ulusal"),
    TvChannel("c15", "A2", "https://trkvz-live.ercdn.net/a2tv/a2tv.m3u8", "Ulusal"),
    TvChannel("c16", "TRT Haber", "https://tv-trthaber.medya.trt.com.tr/master.m3u8", "Haber"),
    TvChannel("c17", "Habertürk", "https://ciner-live.ercdn.net/haberturktv/haberturktv.m3u8", "Haber"),
    TvChannel("c18", "NTV", "https://dogus-live.daioncdn.net/ntv/ntv.m3u8", "Haber"),
    TvChannel("c19", "CNN Türk", "https://demiroren-live.daioncdn.net/cnnturk/cnnturk.m3u8", "Haber"),
    TvChannel("c20", "A Haber", "https://trkvz-live.ercdn.net/ahaberhd/ahaberhd.m3u8", "Haber"),
    TvChannel("c21", "Sözcü TV", "https://szctv-live.ercdn.net/szctv/szctv.m3u8", "Haber"),
    TvChannel("c22", "Halk TV", "https://halktv-live.daioncdn.net/halktv/halktv.m3u8", "Haber"),
    TvChannel("c23", "TV100", "https://tv100-live.daioncdn.net/tv100/tv100.m3u8", "Haber"),
    TvChannel("c24", "24 TV", "https://turkmedya-live.ercdn.net/tv24/tv24.m3u8", "Haber"),
    TvChannel("c25", "Bloomberg HT", "https://ciner-live.ercdn.net/bloomberght/bloomberght.m3u8", "Haber"),
    TvChannel("c26", "TRT Spor", "https://tv-trtspor1.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("c27", "TRT Spor Yıldız", "https://tv-trtspor2.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("c28", "A Spor", "https://trkvz-live.ercdn.net/asporhd/asporhd.m3u8", "Spor"),
    TvChannel("c29", "TRT Belgesel", "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", "Belgesel"),
    TvChannel("c30", "TRT Çocuk", "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", "Çocuk"),
    TvChannel("c31", "Minika Çocuk", "https://trkvz-live.ercdn.net/minikacocuk/minikacocuk.m3u8", "Çocuk"),
    TvChannel("c32", "TRT Müzik", "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8", "Müzik"),
    TvChannel("c33", "Dream Türk", "https://demiroren-live.daioncdn.net/dreamturk/dreamturk.m3u8", "Müzik"),
    TvChannel("c34", "TRT Türk", "https://tv-trtturk.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("c35", "TRT Avaz", "https://tv-trtavaz.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("c36", "TRT Kurdi", "https://tv-trtkurdi.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("c37", "TRT World", "https://tv-trtworld.medya.trt.com.tr/master.m3u8", "Haber")
)

fun saveChannelsToPrefs(prefs: android.content.SharedPreferences, list: List<TvChannel>) {
    val arr = JSONArray()
    list.forEach { ch ->
        val obj = JSONObject()
        obj.put("id", ch.id)
        obj.put("name", ch.name)
        obj.put("url", ch.streamUrl)
        obj.put("group", ch.group)
        obj.put("fav", ch.isFavorite)
        arr.put(obj)
    }
    prefs.edit().putString("saved_channels_json", arr.toString()).apply()
}

fun loadChannelsFromPrefs(prefs: android.content.SharedPreferences): List<TvChannel> {
    val raw = prefs.getString("saved_channels_json", null) ?: return getDefaultChannels()
    return try {
        val arr = JSONArray(raw)
        val out = mutableListOf<TvChannel>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            out.add(
                TvChannel(
                    id = obj.optString("id", "ch_$i"),
                    name = obj.optString("name", "Kanal ${i + 1}"),
                    streamUrl = obj.optString("url", ""),
                    group = obj.optString("group", "Ulusal"),
                    isFavorite = obj.optBoolean("fav", false)
                )
            )
        }
        if (out.isEmpty()) getDefaultChannels() else out
    } catch (e: Exception) {
        getDefaultChannels()
    }
}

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
            result.add(
                TvChannel(
                    id = "m3u_${result.size}_${name.hashCode()}",
                    name = name,
                    streamUrl = line,
                    group = currentGroup
                )
            )
            currentName = null
        }
    }
    // M3U listesini de Türksat sırasına göre diz
    return sortByTurksat(result)
}

@Composable
fun IsikTvApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("isik_tv_prefs", Context.MODE_PRIVATE) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var savedM3uUrl by remember { mutableStateOf(prefs.getString("m3u_url", "") ?: "") }
    var channels by remember { mutableStateOf(loadChannelsFromPrefs(prefs)) }
    var showOnlyFavorites by remember { mutableStateOf(false) }
    var activeChannelId by remember { mutableStateOf(channels.firstOrNull()?.id ?: "") }

    // Filtrelenmiş aktif liste (Tümü veya Favoriler)
    val displayedChannels = remember(channels, showOnlyFavorites) {
        if (showOnlyFavorites) {
            val favs = channels.filter { it.isFavorite }
            if (favs.isEmpty()) channels else favs
        } else {
            channels
        }
    }

    val selectedIndex = remember(displayedChannels, activeChannelId) {
        val idx = displayedChannels.indexOfFirst { it.id == activeChannelId }
        if (idx >= 0) idx else 0
    }

    var isChannelDrawerOpen by remember { mutableStateOf(true) }
    var isControlsVisible by remember { mutableStateOf(true) }
    var activeDialog by remember { mutableStateOf<String?>(null) } // "menu", "settings", "about", "changelog", "m3u", "edit_channels", "exit_confirm"

    // Kanal Düzenleme Seçili Kanal
    var editingChannel by remember { mutableStateOf<TvChannel?>(null) }
    var editingNameInput by remember { mutableStateOf("") }

    var isPlaying by remember { mutableStateOf(true) }
    var streamStatusText by remember { mutableStateOf("Canlı") }

    // Pürüzsüz (Float tabanlı) Ses ve Parlaklık Kontrolü
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var smoothVolumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat())
    }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var gestureIndicatorText by remember { mutableStateOf<String?>(null) }
    var orientationMode by remember { mutableStateOf(prefs.getString("orientation", "auto") ?: "auto") }

    var updateStatus by remember { mutableStateOf("Sürüm kontrol edilmedi") }
    var latestReleaseUrl by remember { mutableStateOf<String?>(null) }

    var inputUrl by remember { mutableStateOf(savedM3uUrl) }
    var isLoading by remember { mutableStateOf(false) }

    fun updateChannelsList(newList: List<TvChannel>) {
        channels = newList
        saveChannelsToPrefs(prefs, newList)
    }

    fun toggleFavorite(channelId: String) {
        val updated = channels.map {
            if (it.id == channelId) it.copy(isFavorite = !it.isFavorite) else it
        }
        updateChannelsList(updated)
        if (showOnlyFavorites && updated.none { it.isFavorite }) {
            showOnlyFavorites = false
        }
    }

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

    // Takılma yapmayan akıcı ses ayarı
    fun setSmoothVolume(newFraction: Float) {
        val clamped = newFraction.coerceIn(0f, 1f)
        smoothVolumeLevel = clamped
        val targetStep = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
        if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) != targetStep) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        }
        val pct = (clamped * 100).roundToInt()
        gestureIndicatorText = "Ses: %$pct"
    }

    fun stepVolume(deltaStep: Int) {
        val currentStep = (smoothVolumeLevel * maxVolume).roundToInt()
        val nextStep = (currentStep + deltaStep).coerceIn(0, maxVolume)
        setSmoothVolume(nextStep.toFloat() / maxVolume.toFloat())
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
            val def = getDefaultChannels()
            updateChannelsList(def)
            activeChannelId = def.first().id
            return
        }
        isLoading = true
        try {
            val text = withContext(Dispatchers.IO) {
                URL(urlStr.trim()).readText(Charsets.UTF_8)
            }
            val parsed = parseM3uContent(text)
            if (parsed.isNotEmpty()) {
                updateChannelsList(parsed)
                activeChannelId = parsed.first().id
                showOnlyFavorites = false
                prefs.edit().putString("m3u_url", urlStr.trim()).apply()
                savedM3uUrl = urlStr.trim()
                if (showToast) {
                    Toast.makeText(context, "${parsed.size} kanal Türksat sırasıyla yüklendi", Toast.LENGTH_SHORT).show()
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

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    streamStatusText = "Yayın açılmadı (Harici oynatıcı veya M3U deneyin)"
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

    fun exitApplication() {
        try {
            exoPlayer.stop()
            exoPlayer.release()
        } catch (_: Exception) {
        }
        activity?.finishAffinity()
    }

    val currentChannel = displayedChannels.getOrNull(selectedIndex)

    LaunchedEffect(currentChannel?.id, currentChannel?.streamUrl) {
        if (currentChannel != null) {
            streamStatusText = "Bağlanıyor..."
            val mediaItem = MediaItem.fromUri(currentChannel.streamUrl)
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
            editingChannel != null -> editingChannel = null
            activeDialog != null -> activeDialog = null
            isChannelDrawerOpen -> isChannelDrawerOpen = false
            isControlsVisible -> isControlsVisible = false
            else -> activeDialog = "exit_confirm"
        }
    }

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
                            if (displayedChannels.isNotEmpty()) {
                                val nextIdx = (selectedIndex + 1) % displayedChannels.size
                                activeChannelId = displayedChannels[nextIdx].id
                            }
                            true
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            if (displayedChannels.isNotEmpty()) {
                                val prevIdx = if (selectedIndex - 1 < 0) displayedChannels.size - 1 else selectedIndex - 1
                                activeChannelId = displayedChannels[prevIdx].id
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
                            setSmoothVolume(smoothVolumeLevel + (-dragAmount.y / 800f))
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

        // Ses / Parlaklık Kaydırma Göstergesi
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

        // Üst Bilgi ve Kontrol Çubuğu
        if (isControlsVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xCC0A0A0A))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = currentChannel?.name ?: "IŞIK TV",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${currentChannel?.group ?: "Ulusal"} • $streamStatusText • v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFFAAAAAA),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Favori Yıldızı
                    if (currentChannel != null) {
                        IconButton(onClick = { toggleFavorite(currentChannel.id) }) {
                            Icon(
                                imageVector = if (currentChannel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favori",
                                tint = if (currentChannel.isFavorite) Color(0xFFFFD54F) else Color.White
                            )
                        }
                    }
                    // Harici Oynatıcı
                    IconButton(onClick = { currentChannel?.let { openInExternalPlayer(it) } }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Harici Oynatıcı", tint = Color.White)
                    }
                    // Ekran Döndür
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
                    // Menü
                    IconButton(onClick = { activeDialog = "menu" }) {
                        Icon(Icons.Default.Settings, contentDescription = "Menü", tint = Color.White)
                    }
                    // Uygulamadan Çıkış Butonu
                    IconButton(onClick = { activeDialog = "exit_confirm" }) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = "Çıkış", tint = Color(0xFFFF5252))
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
                        if (displayedChannels.isNotEmpty()) {
                            val prevIdx = if (selectedIndex - 1 < 0) displayedChannels.size - 1 else selectedIndex - 1
                            activeChannelId = displayedChannels[prevIdx].id
                        }
                    }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Önceki Kanal", tint = Color.White)
                    }

                    IconButton(onClick = { stepVolume(-1) }) {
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

                    IconButton(onClick = { stepVolume(1) }) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Ses Artır", tint = Color.White)
                    }

                    IconButton(onClick = {
                        val nextB = if (brightness >= 0.9f) 0.25f else brightness + 0.25f
                        changeBrightness(nextB - brightness)
                    }) {
                        Icon(Icons.Default.BrightnessMedium, contentDescription = "Parlaklık", tint = Color.White)
                    }

                    IconButton(onClick = {
                        if (displayedChannels.isNotEmpty()) {
                            val nextIdx = (selectedIndex + 1) % displayedChannels.size
                            activeChannelId = displayedChannels[nextIdx].id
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
                    .width(305.dp)
                    .background(Color(0xEE0D0D0D))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "IŞIK TV (${displayedChannels.size})",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        IconButton(
                            onClick = { activeDialog = "edit_channels" },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Kanalları Düzenle", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                        }
                        TextButton(onClick = {
                            inputUrl = savedM3uUrl
                            activeDialog = "m3u"
                        }) {
                            Text("+ M3U", color = Color(0xFFE50914), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // Tümü / Favoriler Sekmeleri
                val favCount = remember(channels) { channels.count { it.isFavorite } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChipButton(
                        label = "Tümü (${channels.size})",
                        selected = !showOnlyFavorites,
                        onClick = { showOnlyFavorites = false },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChipButton(
                        label = "Favoriler ($favCount)",
                        selected = showOnlyFavorites,
                        onClick = {
                            if (favCount == 0) {
                                Toast.makeText(context, "Önce kanal yanındaki yıldıza basıp favori ekleyin", Toast.LENGTH_SHORT).show()
                            } else {
                                showOnlyFavorites = true
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isLoading) {
                    Text("Liste yükleniyor...", color = Color.Gray, fontSize = 12.sp)
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(displayedChannels) { index, channel ->
                        var isFocused by remember { mutableStateOf(false) }
                        val isSelected = channel.id == activeChannelId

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
                                .clickable { activeChannelId = channel.id }
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. ${channel.name}",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = channel.group,
                                        color = Color.Gray,
                                        fontSize = 10.sp
                                    )
                                }
                                IconButton(
                                    onClick = { toggleFavorite(channel.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Favoriye Ekle",
                                        tint = if (channel.isFavorite) Color(0xFFFFD54F) else Color.Gray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
                        MenuRowButton("Kanal Listesini Düzenle (Sırala / Ad Değiştir / Sil)") {
                            activeDialog = "edit_channels"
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
                        MenuRowButton("Uygulamadan Çıkış Yap", isDanger = true) {
                            exitApplication()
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

        // KANAL DÜZENLEME SAYFASI
        if (activeDialog == "edit_channels") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Kanal Düzenleme", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        TextButton(onClick = {
                            val sorted = sortByTurksat(channels)
                            updateChannelsList(sorted)
                            Toast.makeText(context, "Türksat sırasına göre dizildi", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Türksat Sırala", color = Color(0xFF64B5F6), fontSize = 12.sp)
                        }
                    }
                },
                text = {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(340.dp)
                    ) {
                        itemsIndexed(channels) { idx, ch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF242424), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${idx + 1}. ${ch.name}",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    // Yukarı Taşı
                                    IconButton(
                                        onClick = {
                                            if (idx > 0) {
                                                val mutable = channels.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx - 1, item)
                                                updateChannelsList(mutable)
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı", tint = Color.White)
                                    }
                                    // Aşağı Taşı
                                    IconButton(
                                        onClick = {
                                            if (idx < channels.lastIndex) {
                                                val mutable = channels.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx + 1, item)
                                                updateChannelsList(mutable)
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı", tint = Color.White)
                                    }
                                    // Adını Düzenle
                                    IconButton(
                                        onClick = {
                                            editingChannel = ch
                                            editingNameInput = ch.name
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Ad Değiştir", tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                                    }
                                    // Sil
                                    IconButton(
                                        onClick = {
                                            if (channels.size > 1) {
                                                val mutable = channels.toMutableList()
                                                mutable.removeAt(idx)
                                                updateChannelsList(mutable)
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = "menu" }) {
                        Text("Tamam", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        val def = getDefaultChannels()
                        updateChannelsList(def)
                        Toast.makeText(context, "Varsayılan Türksat listesine sıfırlandı", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Varsayılana Sıfırla", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
            )
        }

        // TEK KANAL ADI DÜZENLEME PENCERESİ
        if (editingChannel != null) {
            AlertDialog(
                onDismissRequest = { editingChannel = null },
                containerColor = Color(0xFF202020),
                title = { Text("Kanal Adını Düzenle", color = Color.White) },
                text = {
                    OutlinedTextField(
                        value = editingNameInput,
                        onValueChange = { editingNameInput = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFE50914),
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = editingChannel
                        if (target != null && editingNameInput.isNotBlank()) {
                            val updated = channels.map {
                                if (it.id == target.id) it.copy(name = editingNameInput.trim()) else it
                            }
                            updateChannelsList(updated)
                        }
                        editingChannel = null
                    }) {
                        Text("Kaydet", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingChannel = null }) {
                        Text("İptal", color = Color.LightGray)
                    }
                }
            )
        }

        // ÇIKIŞ ONAY PENCERESİ
        if (activeDialog == "exit_confirm") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("Uygulamadan Çıkış", color = Color.White, fontWeight = FontWeight.Bold) },
                text = { Text("IŞIK TV uygulamasını kapatmak istiyor musunuz?", color = Color.LightGray) },
                confirmButton = {
                    TextButton(onClick = { exitApplication() }) {
                        Text("Evet, Çıkış Yap", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("İptal", color = Color.LightGray)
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
                        Text("v1.2 (Güncel)", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                        Text(
                            "• Ses kaydırma hassasiyeti düzeltildi (parlaklık gibi akıcı hale getirildi)\n" +
                            "• Standart Türksat kanal sıralaması eklendi (M3U yüklemelerinde de otomatik uygulanır)\n" +
                            "• Favori kanallar (yıldızlama ve Favoriler filtresi) eklendi\n" +
                            "• Kanal düzenleme ekranı eklendi (yukarı/aşağı taşıma, ad değiştirme, silme)\n" +
                            "• Uygulamadan çıkış butonu eklendi",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                        HorizontalDivider(color = Color.DarkGray)
                        Text("v1.1", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "• Özel logo, 37 ulusal kanal, Menü, Ayarlar, Harici Oynatıcı, Ekran Döndürme ve Güncelleme kontrolü.",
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
                            text = "M3U linkini yapıştırın; kanallar otomatik Türksat sırasıyla dizilir:",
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
                                val def = getDefaultChannels()
                                updateChannelsList(def)
                                activeChannelId = def.first().id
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
fun FilterChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                color = if (selected) Color(0xFFE50914) else Color(0xFF242424),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun MenuRowButton(title: String, isDanger: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(
                color = when {
                    focused -> Color(0xFFE50914)
                    isDanger -> Color(0xFF3A1518)
                    else -> Color(0xFF262626)
                },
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
        Text(
            text = title,
            color = if (isDanger && !focused) Color(0xFFFF8A80) else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
