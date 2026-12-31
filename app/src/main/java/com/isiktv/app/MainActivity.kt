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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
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

data class M3uSource(
    val id: String,
    val title: String,
    val url: String,
    val pin: String = "", // Boşsa şifresiz, 4 haneli rakamsa şifreli
    val channels: List<TvChannel> = emptyList()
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

// Gelişmiş Türksat Standart Sıralama Listesi
val TURKSAT_EXACT_ORDER = listOf(
    "trt 1", "trt1",
    "atv",
    "show tv", "show",
    "star tv", "star",
    "kanal d", "kanald",
    "now", "now tv", "fox", "fox tv",
    "tv8", "tv 8",
    "tv8 5", "tv 8 5", "tv8bucuk", "tv8 buçuk",
    "kanal 7", "kanal7",
    "beyaz tv", "beyaz",
    "360", "360 tv", "tv 360",
    "teve2", "teve 2",
    "tlc",
    "dmax",
    "a2", "a2 tv",
    "trt haber",
    "haberturk", "habertürk", "haberturk tv",
    "ntv",
    "cnn turk", "cnn türk",
    "a haber", "ahaber",
    "sozcu tv", "sözcü tv", "szc tv",
    "halk tv",
    "tv100", "tv 100",
    "24 tv", "24", "kanal 24",
    "bloomberg ht",
    "cnbc e", "cnbce",
    "ulke tv", "ülke tv",
    "kanal 24",
    "tgrt haber",
    "benguturk", "bengütürk", "benguturk tv",
    "trt spor",
    "trt spor yildiz", "trt spor yıldız",
    "a spor", "aspor",
    "ht spor",
    "sports tv", "sportstv",
    "fb tv", "fbtv",
    "gs tv", "gstv",
    "bjk tv", "bjktv",
    "trt belgesel",
    "dmax",
    "tlc",
    "yaban tv",
    "trt cocuk", "trt çocuk",
    "minika cocuk", "minika çocuk",
    "minika go",
    "cartoon network",
    "disney junior", "disney jr",
    "trt muzik", "trt müzik",
    "dream turk", "dream türk",
    "kral pop", "kral pop tv",
    "kral tv",
    "number1", "number 1", "nr1",
    "powerturk", "powertürk",
    "trt turk", "trt türk",
    "trt avaz",
    "trt kurdi", "trt kürdi",
    "trt world",
    "trt eba"
)

fun normalizeChannelNameForSort(rawName: String): String {
    var s = rawName.lowercase(Locale("tr", "TR"))
    // Parantez (...) ve köşeli parantez [...] içindeki (1080p), (720p), [Not 24/7], [Geo-blocked] etiketlerini sil
    s = s.replace(Regex("\\([^)]*\\)"), " ")
    s = s.replace(Regex("\\[[^\\]]*\\]"), " ")
    // Türkçe karakterleri ve noktalama işaretlerini sadeleştir
    s = s.replace("ı", "i")
        .replace("İ", "i")
        .replace("ş", "s")
        .replace("ğ", "g")
        .replace("ü", "u")
        .replace("ö", "o")
        .replace("ç", "c")
        .replace(".", " ")
        .replace("-", " ")
        .replace("_", " ")
    // Sona eklenen HD, FHD, SD, TR, Turkiye kelimelerini temizle
    s = s.replace(Regex("\\b(hd|fhd|uhd|4k|sd|tr|turkiye|turkey)\\b"), " ")
    return s.replace(Regex("\\s+"), " ").trim()
}

fun getTurksatRank(name: String): Int {
    val clean = normalizeChannelNameForSort(name)
    if (clean.isEmpty()) return 9999
    val exactIdx = TURKSAT_EXACT_ORDER.indexOf(clean)
    if (exactIdx != -1) return exactIdx

    val prefixIdx = TURKSAT_EXACT_ORDER.indexOfFirst { key ->
        clean.startsWith("$key ") || clean == key
    }
    if (prefixIdx != -1) return prefixIdx + 200

    return 5000
}

fun sortByTurksat(list: List<TvChannel>): List<TvChannel> {
    return list.sortedWith(
        compareBy<TvChannel> { getTurksatRank(it.name) }
            .thenBy { normalizeChannelNameForSort(it.name) }
    )
}

fun getDefaultChannels(): List<TvChannel> = listOf(
    TvChannel("def_1", "TRT 1", "https://tv-trt1.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("def_2", "ATV", "https://trkvz-live.ercdn.net/atvhd/atvhd.m3u8", "Ulusal"),
    TvChannel("def_3", "Show TV", "https://ciner-live.ercdn.net/showtv/showtv.m3u8", "Ulusal"),
    TvChannel("def_4", "Star TV", "https://dogus-live.daioncdn.net/startv/startv.m3u8", "Ulusal"),
    TvChannel("def_5", "Kanal D", "https://demiroren-live.daioncdn.net/kanald/kanald.m3u8", "Ulusal"),
    TvChannel("def_6", "NOW TV", "https://uyum-live.ercdn.net/foxtv/foxtv.m3u8", "Ulusal"),
    TvChannel("def_7", "TV8", "https://tv8-live.daioncdn.net/tv8/tv8.m3u8", "Ulusal"),
    TvChannel("def_8", "TV8.5", "https://tv8-live.daioncdn.net/tv8bucuk/tv8bucuk.m3u8", "Ulusal"),
    TvChannel("def_9", "Kanal 7", "https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8", "Ulusal"),
    TvChannel("def_10", "Beyaz TV", "https://beyaztv-live.daioncdn.net/beyaztv/beyaztv.m3u8", "Ulusal"),
    TvChannel("def_11", "360 TV", "https://turkmedya-live.ercdn.net/tv360/tv360.m3u8", "Ulusal"),
    TvChannel("def_12", "Teve2", "https://demiroren-live.daioncdn.net/teve2/teve2.m3u8", "Ulusal"),
    TvChannel("def_13", "TLC", "https://dogus-live.daioncdn.net/tlc/tlc.m3u8", "Ulusal"),
    TvChannel("def_14", "DMAX", "https://dogus-live.daioncdn.net/dmax/dmax.m3u8", "Ulusal"),
    TvChannel("def_15", "A2", "https://trkvz-live.ercdn.net/a2tv/a2tv.m3u8", "Ulusal"),
    TvChannel("def_16", "TRT Haber", "https://tv-trthaber.medya.trt.com.tr/master.m3u8", "Haber"),
    TvChannel("def_17", "Habertürk", "https://ciner-live.ercdn.net/haberturktv/haberturktv.m3u8", "Haber"),
    TvChannel("def_18", "NTV", "https://dogus-live.daioncdn.net/ntv/ntv.m3u8", "Haber"),
    TvChannel("def_19", "CNN Türk", "https://demiroren-live.daioncdn.net/cnnturk/cnnturk.m3u8", "Haber"),
    TvChannel("def_20", "A Haber", "https://trkvz-live.ercdn.net/ahaberhd/ahaberhd.m3u8", "Haber"),
    TvChannel("def_21", "Sözcü TV", "https://szctv-live.ercdn.net/szctv/szctv.m3u8", "Haber"),
    TvChannel("def_22", "Halk TV", "https://halktv-live.daioncdn.net/halktv/halktv.m3u8", "Haber"),
    TvChannel("def_23", "TV100", "https://tv100-live.daioncdn.net/tv100/tv100.m3u8", "Haber"),
    TvChannel("def_24", "24 TV", "https://turkmedya-live.ercdn.net/tv24/tv24.m3u8", "Haber"),
    TvChannel("def_25", "Bloomberg HT", "https://ciner-live.ercdn.net/bloomberght/bloomberght.m3u8", "Haber"),
    TvChannel("def_26", "TRT Spor", "https://tv-trtspor1.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("def_27", "TRT Spor Yıldız", "https://tv-trtspor2.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("def_28", "A Spor", "https://trkvz-live.ercdn.net/asporhd/asporhd.m3u8", "Spor"),
    TvChannel("def_29", "HT Spor", "https://ciner-live.ercdn.net/htspor/htspor.m3u8", "Spor"),
    TvChannel("def_30", "Sports TV", "https://live.sportstv.com.tr/hls/low/sportstv_fhd/index.m3u8", "Spor"),
    TvChannel("def_31", "TRT Belgesel", "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", "Belgesel"),
    TvChannel("def_32", "TRT Çocuk", "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", "Çocuk"),
    TvChannel("def_33", "Minika Çocuk", "https://trkvz-live.ercdn.net/minikacocuk/minikacocuk.m3u8", "Çocuk"),
    TvChannel("def_34", "TRT Müzik", "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8", "Müzik"),
    TvChannel("def_35", "Dream Türk", "https://demiroren-live.daioncdn.net/dreamturk/dreamturk.m3u8", "Müzik"),
    TvChannel("def_36", "TRT Türk", "https://tv-trtturk.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("def_37", "TRT Avaz", "https://tv-trtavaz.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("def_38", "TRT Kurdi", "https://tv-trtkurdi.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("def_39", "TRT World", "https://tv-trtworld.medya.trt.com.tr/master.m3u8", "Haber")
)

fun parseM3uContent(content: String, prefixId: String): List<TvChannel> {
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
                    id = "${prefixId}_${result.size}_${name.hashCode()}",
                    name = name,
                    streamUrl = line,
                    group = currentGroup
                )
            )
            currentName = null
        }
    }
    return sortByTurksat(result)
}

fun saveSourcesToPrefs(prefs: android.content.SharedPreferences, sources: List<M3uSource>) {
    val arr = JSONArray()
    sources.forEach { src ->
        val obj = JSONObject()
        obj.put("id", src.id)
        obj.put("title", src.title)
        obj.put("url", src.url)
        obj.put("pin", src.pin)
        val chArr = JSONArray()
        src.channels.forEach { ch ->
            val chObj = JSONObject()
            chObj.put("id", ch.id)
            chObj.put("name", ch.name)
            chObj.put("url", ch.streamUrl)
            chObj.put("group", ch.group)
            chObj.put("fav", ch.isFavorite)
            chArr.put(chObj)
        }
        obj.put("channels", chArr)
        arr.put(obj)
    }
    prefs.edit().putString("m3u_sources_v13", arr.toString()).apply()
}

fun loadSourcesFromPrefs(prefs: android.content.SharedPreferences): List<M3uSource> {
    val raw = prefs.getString("m3u_sources_v13", null)
    if (raw == null) {
        return listOf(
            M3uSource(
                id = "src_default",
                title = "Varsayılan Türksat",
                url = "",
                pin = "",
                channels = getDefaultChannels()
            )
        )
    }
    return try {
        val arr = JSONArray(raw)
        val out = mutableListOf<M3uSource>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val chArr = obj.optJSONArray("channels") ?: JSONArray()
            val chList = mutableListOf<TvChannel>()
            for (j in 0 until chArr.length()) {
                val c = chArr.getJSONObject(j)
                chList.add(
                    TvChannel(
                        id = c.optString("id", "ch_${i}_$j"),
                        name = c.optString("name", "Kanal ${j + 1}"),
                        streamUrl = c.optString("url", ""),
                        group = c.optString("group", "Ulusal"),
                        isFavorite = c.optBoolean("fav", false)
                    )
                )
            }
            out.add(
                M3uSource(
                    id = obj.optString("id", "src_$i"),
                    title = obj.optString("title", "Liste ${i + 1}"),
                    url = obj.optString("url", ""),
                    pin = obj.optString("pin", ""),
                    channels = chList
                )
            )
        }
        if (out.isEmpty()) {
            listOf(M3uSource("src_default", "Varsayılan Türksat", "", "", getDefaultChannels()))
        } else out
    } catch (e: Exception) {
        listOf(M3uSource("src_default", "Varsayılan Türksat", "", "", getDefaultChannels()))
    }
}

@Composable
fun IsikTvApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("isik_tv_prefs", Context.MODE_PRIVATE) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var sources by remember { mutableStateOf(loadSourcesFromPrefs(prefs)) }
    var activeSourceId by remember { mutableStateOf(sources.firstOrNull()?.id ?: "src_default") }
    var unlockedSourceIds by remember { mutableStateOf(setOf<String>()) }
    var showOnlyFavorites by remember { mutableStateOf(false) }

    val activeSource = remember(sources, activeSourceId) {
        sources.find { it.id == activeSourceId } ?: sources.first()
    }

    val isActiveSourceLocked = remember(activeSource, unlockedSourceIds) {
        activeSource.pin.isNotBlank() && !unlockedSourceIds.contains(activeSource.id)
    }

    val currentSourceChannels = remember(activeSource, isActiveSourceLocked) {
        if (isActiveSourceLocked) emptyList() else activeSource.channels
    }

    val displayedChannels = remember(currentSourceChannels, showOnlyFavorites) {
        if (showOnlyFavorites) {
            val favs = currentSourceChannels.filter { it.isFavorite }
            if (favs.isEmpty()) currentSourceChannels else favs
        } else {
            currentSourceChannels
        }
    }

    var activeChannelId by remember { mutableStateOf(displayedChannels.firstOrNull()?.id ?: "") }

    LaunchedEffect(activeSourceId, isActiveSourceLocked) {
        if (!isActiveSourceLocked && displayedChannels.isNotEmpty() && displayedChannels.none { it.id == activeChannelId }) {
            activeChannelId = displayedChannels.first().id
        }
    }

    val selectedIndex = remember(displayedChannels, activeChannelId) {
        val idx = displayedChannels.indexOfFirst { it.id == activeChannelId }
        if (idx >= 0) idx else 0
    }

    var isChannelDrawerOpen by remember { mutableStateOf(true) }
    var isControlsVisible by remember { mutableStateOf(true) }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    // Çoklu M3U Ekleme State'leri
    var newM3uTitle by remember { mutableStateOf("") }
    var newM3uUrl by remember { mutableStateOf("") }
    var newM3uPin by remember { mutableStateOf("") }
    var isLoadingM3u by remember { mutableStateOf(false) }

    // PIN Kilidi Açma Penceresi
    var pendingUnlockSource by remember { mutableStateOf<M3uSource?>(null) }
    var pinEntryInput by remember { mutableStateOf("") }

    // Kanal Düzenleme
    var editingChannel by remember { mutableStateOf<TvChannel?>(null) }
    var editingNameInput by remember { mutableStateOf("") }

    var isPlaying by remember { mutableStateOf(true) }
    var streamStatusText by remember { mutableStateOf("Canlı") }

    // Pürüzsüz Ses & Parlaklık
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var smoothVolumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat())
    }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var gestureIndicatorText by remember { mutableStateOf<String?>(null) }
    var orientationMode by remember { mutableStateOf(prefs.getString("orientation", "auto") ?: "auto") }

    var updateStatus by remember { mutableStateOf("Sürüm kontrol edilmedi") }
    var latestReleaseUrl by remember { mutableStateOf<String?>(null) }

    fun updateSources(newSources: List<M3uSource>) {
        sources = newSources
        saveSourcesToPrefs(prefs, newSources)
    }

    fun updateActiveSourceChannels(newChannels: List<TvChannel>) {
        val updated = sources.map {
            if (it.id == activeSource.id) it.copy(channels = newChannels) else it
        }
        updateSources(updated)
    }

    fun toggleFavorite(channelId: String) {
        val updated = activeSource.channels.map {
            if (it.id == channelId) it.copy(isFavorite = !it.isFavorite) else it
        }
        updateActiveSourceChannels(updated)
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

    suspend fun addNewM3uSource(title: String, urlStr: String, pin: String) {
        if (urlStr.isBlank()) return
        isLoadingM3u = true
        try {
            val newId = "src_${System.currentTimeMillis()}"
            val text = withContext(Dispatchers.IO) {
                URL(urlStr.trim()).readText(Charsets.UTF_8)
            }
            val parsed = parseM3uContent(text, newId)
            if (parsed.isNotEmpty()) {
                val finalTitle = title.trim().ifBlank { "M3U Liste ${sources.size + 1}" }
                val cleanPin = pin.trim().filter { it.isDigit() }.take(4)
                val newSource = M3uSource(
                    id = newId,
                    title = finalTitle,
                    url = urlStr.trim(),
                    pin = cleanPin,
                    channels = parsed
                )
                val updated = sources + newSource
                updateSources(updated)
                if (cleanPin.isEmpty()) {
                    activeSourceId = newId
                    activeChannelId = parsed.first().id
                }
                showOnlyFavorites = false
                Toast.makeText(context, "'$finalTitle' eklendi (${parsed.size} kanal)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "M3U içinde kanal bulunamadı", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Liste indirilemedi: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        } finally {
            isLoadingM3u = false
        }
    }

    suspend fun refreshM3uSource(source: M3uSource) {
        if (source.url.isBlank()) return
        isLoadingM3u = true
        try {
            val text = withContext(Dispatchers.IO) {
                URL(source.url).readText(Charsets.UTF_8)
            }
            val parsed = parseM3uContent(text, source.id)
            if (parsed.isNotEmpty()) {
                val updated = sources.map {
                    if (it.id == source.id) it.copy(channels = parsed) else it
                }
                updateSources(updated)
                Toast.makeText(context, "'${source.title}' güncellendi (${parsed.size} kanal)", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Yenileme başarısız", Toast.LENGTH_SHORT).show()
        } finally {
            isLoadingM3u = false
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
                    streamStatusText = "Yayın açılmadı (Harici oynatıcı veya başka M3U deneyin)"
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
            pendingUnlockSource != null -> pendingUnlockSource = null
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeSource.title} • $streamStatusText • v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFFAAAAAA),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (currentChannel != null) {
                        IconButton(onClick = { toggleFavorite(currentChannel.id) }) {
                            Icon(
                                imageVector = if (currentChannel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favori",
                                tint = if (currentChannel.isFavorite) Color(0xFFFFD54F) else Color.White
                            )
                        }
                    }
                    IconButton(onClick = { currentChannel?.let { openInExternalPlayer(it) } }) {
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
                    IconButton(onClick = { activeDialog = "menu" }) {
                        Icon(Icons.Default.Settings, contentDescription = "Menü", tint = Color.White)
                    }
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
                    .width(310.dp)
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
                            newM3uTitle = ""
                            newM3uUrl = ""
                            newM3uPin = ""
                            activeDialog = "m3u_manager"
                        }) {
                            Text("+ M3U", color = Color(0xFFE50914), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // Çoklu M3U Liste Seçici Şeridi (Yatay Kaydırmalı)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sources.forEach { src ->
                        val isLocked = src.pin.isNotBlank() && !unlockedSourceIds.contains(src.id)
                        val isSelectedSrc = src.id == activeSource.id
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (isSelectedSrc) Color(0xFFE50914) else Color(0xFF222222),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    if (isLocked) {
                                        pinEntryInput = ""
                                        pendingUnlockSource = src
                                    } else {
                                        activeSourceId = src.id
                                        showOnlyFavorites = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (src.pin.isNotBlank()) {
                                    Icon(
                                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = "Kilitli Liste",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = src.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelectedSrc) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Tümü / Favoriler Sekmeleri
                val favCount = remember(currentSourceChannels) { currentSourceChannels.count { it.isFavorite } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChipButton(
                        label = "Tümü (${currentSourceChannels.size})",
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

                if (isLoadingM3u) {
                    Text("M3U listesi indiriliyor...", color = Color(0xFFFFD54F), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                }

                if (isActiveSourceLocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A1A), RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFE50914), modifier = Modifier.size(32.dp))
                        Text("Bu M3U listesi PIN korumalıdır", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = {
                                pinEntryInput = ""
                                pendingUnlockSource = activeSource
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914))
                        ) {
                            Text("PIN Girerek Aç", color = Color.White)
                        }
                    }
                } else {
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
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
        }

        // PIN KİLİDİ AÇMA PENCERESİ
        if (pendingUnlockSource != null) {
            val targetSrc = pendingUnlockSource!!
            AlertDialog(
                onDismissRequest = { pendingUnlockSource = null },
                containerColor = Color(0xFF181818),
                title = { Text("Şifreli Liste: ${targetSrc.title}", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Bu listeyi görüntülemek için 4 haneli PIN şifrenizi girin:", color = Color.LightGray, fontSize = 13.sp)
                        OutlinedTextField(
                            value = pinEntryInput,
                            onValueChange = { if (it.length <= 4) pinEntryInput = it.filter { ch -> ch.isDigit() } },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            placeholder = { Text("****", color = Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFE50914),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (pinEntryInput == targetSrc.pin) {
                            unlockedSourceIds = unlockedSourceIds + targetSrc.id
                            activeSourceId = targetSrc.id
                            showOnlyFavorites = false
                            pendingUnlockSource = null
                            Toast.makeText(context, "Kilit açıldı", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Hatalı PIN!", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("Kilidi Aç", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingUnlockSource = null }) {
                        Text("İptal", color = Color.LightGray)
                    }
                }
            )
        }

        // ÇOKLU M3U YÖNETİCİSİ PENCERESİ
        if (activeDialog == "m3u_manager") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("M3U Listeleri Yöneticisi", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Text("Yeni M3U Listesi Ekle:", color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = newM3uTitle,
                            onValueChange = { newM3uTitle = it },
                            singleLine = true,
                            placeholder = { Text("Liste Adı (Örn: Spor, Ulusal, Özel)", color = Color.Gray, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFE50914),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newM3uUrl,
                            onValueChange = { newM3uUrl = it },
                            singleLine = true,
                            placeholder = { Text("https://.../liste.m3u", color = Color.Gray, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFE50914),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newM3uPin,
                            onValueChange = { if (it.length <= 4) newM3uPin = it.filter { ch -> ch.isDigit() } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            placeholder = { Text("İsteğe Bağlı 4 Haneli PIN (Boş = Şifresiz)", color = Color.Gray, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFE50914),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Tek Tıkla Hazır Listeler
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                newM3uTitle = "Türkiye M3U"
                                newM3uUrl = "https://iptv-org.github.io/iptv/countries/tr.m3u"
                            }) {
                                Text("+ Türkiye M3U", color = Color(0xFF64B5F6), fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                newM3uTitle = "Açık Spor Kanalları"
                                newM3uUrl = "https://iptv-org.github.io/iptv/categories/sports.m3u"
                            }) {
                                Text("+ Açık Spor Listesi", color = Color(0xFF81C784), fontSize = 11.sp)
                            }
                        }

                        Button(
                            onClick = {
                                val t = newM3uTitle
                                val u = newM3uUrl
                                val p = newM3uPin
                                activeDialog = null
                                scope.launch { addNewM3uSource(t, u, p) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Listeyi İndir ve Kaydet", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = Color.DarkGray)
                        Text("Kayıtlı M3U Listeleri (${sources.size}):", color = Color.LightGray, fontSize = 12.sp)

                        sources.forEach { src ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF242424), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${src.title} (${src.channels.size})" + if (src.pin.isNotBlank()) " 🔒" else "",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row {
                                    if (src.url.isNotBlank()) {
                                        IconButton(
                                            onClick = { scope.launch { refreshM3uSource(src) } },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Yenile", tint = Color(0xFF64B5F6), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (sources.size > 1) {
                                        IconButton(
                                            onClick = {
                                                val updated = sources.filterNot { it.id == src.id }
                                                updateSources(updated)
                                                if (activeSourceId == src.id) {
                                                    activeSourceId = updated.first().id
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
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

        // MENÜ SAYFASI
        if (activeDialog == "menu") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("IŞIK TV Menü", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuRowButton("M3U Listeleri Ekle / Şifrele / Yönet") {
                            newM3uTitle = ""
                            newM3uUrl = ""
                            newM3uPin = ""
                            activeDialog = "m3u_manager"
                        }
                        MenuRowButton("Aktif Kanal Listesini Düzenle (Sırala / Sil)") {
                            activeDialog = "edit_channels"
                        }
                        MenuRowButton("Harici Oynatıcıda Aç (VLC / MX)") {
                            activeDialog = null
                            currentChannel?.let { openInExternalPlayer(it) }
                        }
                        MenuRowButton("Ayarlar ve Sürüm Kontrolü") {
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
            val editableList = activeSource.channels
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Kanal Düzenleme", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        TextButton(onClick = {
                            val sorted = sortByTurksat(editableList)
                            updateActiveSourceChannels(sorted)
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
                        itemsIndexed(editableList) { idx, ch ->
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
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            if (idx > 0) {
                                                val mutable = editableList.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx - 1, item)
                                                updateActiveSourceChannels(mutable)
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı", tint = Color.White)
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx < editableList.lastIndex) {
                                                val mutable = editableList.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx + 1, item)
                                                updateActiveSourceChannels(mutable)
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı", tint = Color.White)
                                    }
                                    IconButton(
                                        onClick = {
                                            editingChannel = ch
                                            editingNameInput = ch.name
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Ad Değiştir", tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (editableList.size > 1) {
                                                val mutable = editableList.toMutableList()
                                                mutable.removeAt(idx)
                                                updateActiveSourceChannels(mutable)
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
                    if (activeSource.id == "src_default") {
                        TextButton(onClick = {
                            val def = getDefaultChannels()
                            updateActiveSourceChannels(def)
                            Toast.makeText(context, "Varsayılan Türksat listesine sıfırlandı", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Sıfırla", color = Color.LightGray, fontSize = 12.sp)
                        }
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
                            val updated = activeSource.channels.map {
                                if (it.id == target.id) it.copy(name = editingNameInput.trim()) else it
                            }
                            updateActiveSourceChannels(updated)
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

        // AYARLAR SAYFASI ("Dikey" butonu taşma düzeltmeli)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OrientationChoiceChip("Oto", orientationMode == "auto", Modifier.weight(1f)) {
                                applyOrientation("auto")
                            }
                            OrientationChoiceChip("Yatay", orientationMode == "landscape", Modifier.weight(1f)) {
                                applyOrientation("landscape")
                            }
                            OrientationChoiceChip("Dikey", orientationMode == "portrait", Modifier.weight(1f)) {
                                applyOrientation("portrait")
                            }
                        }

                        HorizontalDivider(color = Color.DarkGray)

                        Text("Sürüm Kontrolü (GitHub):", color = Color.LightGray, fontSize = 13.sp)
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
                            "Android telefonlar ve Google TV / Android TV cihazları için geliştirilmiş reklamsız, çoklu M3U ve PIN korumalı canlı yayın oynatıcısı.",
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
                        Text("v1.3 (Güncel)", color = Color(0xFFE50914), fontWeight = FontWeight.Bold)
                        Text(
                            "• Gelişmiş Türksat sıralaması: (1080p), [Not 24/7] gibi etiketleri temizleyip kanalları tam Türksat sırasına dizer\n" +
                            "• Çoklu M3U Yöneticisi eklendi: Sınırsız M3U listesi ekleme ve listeler arası hızlı geçiş\n" +
                            "• PIN Şifreli M3U listesi koruması eklendi (Özel/Yetişkin listeler için 4 haneli kilit)\n" +
                            "• Açık Spor kanalları (HT Spor, Sports TV vb.) ve hazır spor listesi kısayolu eklendi\n" +
                            "• Ayarlar ekranındaki Dikey butonunun metin taşması düzeltildi",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                        HorizontalDivider(color = Color.DarkGray)
                        Text("v1.2", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "• Akıcı ses kaydırma, favori kanallar, kanal düzenleme ve çıkış butonu.",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                        HorizontalDivider(color = Color.DarkGray)
                        Text("v1.1", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "• Özel logo, ulusal kanallar, Menü, Ayarlar, Harici Oynatıcı ve Ekran Döndürme.",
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
    }
}

@Composable
fun OrientationChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(
                color = if (selected) Color(0xFFE50914) else Color(0xFF2C2C2C),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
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
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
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
