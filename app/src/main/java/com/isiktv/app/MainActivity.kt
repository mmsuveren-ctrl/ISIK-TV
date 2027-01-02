package com.isiktv.app

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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
    val pin: String = "",
    val channels: List<TvChannel> = emptyList()
)

enum class ConnectionQuality {
    GOOD,
    MODERATE,
    POOR
}

enum class VideoAspectMode(val code: String, val label: String) {
    FIT("fit", "Sığdır (Orijinal)"),
    FILL("fill", "Tam Ekran (Doldur)"),
    RATIO_16_9("16_9", "16:9 Geniş"),
    RATIO_4_3("4_3", "4:3 Klasik"),
    ZOOM("zoom", "Yakınlaştır (Zoom)")
}

enum class RecordingFormat(val ext: String, val label: String, val mimeType: String) {
    MP4("mp4", "MP4 (Evrensel - Galeri/TV/WhatsApp)", "video/mp4"),
    TS("ts", "TS (Ham Yayın Akışı)", "video/mp2t")
}

enum class RecordingLocationPreset(val code: String, val label: String) {
    DOWNLOADS("downloads", "Downloads / ISIK-TV (Varsayılan)"),
    MOVIES("movies", "Movies / ISIK-TV (Galeri)"),
    CUSTOM("custom", "Özel Klasör Seç...")
}

const val LIVE_TURKEY_M3U_URL = "https://iptv-org.github.io/iptv/countries/tr.m3u"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            IsikTvApp()
        }
    }
}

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

fun cleanDisplayChannelName(rawName: String): String {
    var s = rawName
    s = s.replace(Regex("\\([^)]*\\)"), " ")
    s = s.replace(Regex("\\[[^\\]]*\\]"), " ")
    s = s.replace(Regex("\\b(Turkiye|Türkiye)\\b", RegexOption.IGNORE_CASE), " ")
    s = s.replace(Regex("\\s+"), " ").trim()
    return s.ifBlank { rawName.trim() }
}

fun normalizeForSearch(rawName: String): String {
    return rawName.lowercase(Locale("tr", "TR"))
        .replace("ı", "i")
        .replace("İ", "i")
        .replace("ş", "s")
        .replace("ğ", "g")
        .replace("ü", "u")
        .replace("ö", "o")
        .replace("ç", "c")
        .trim()
}

fun normalizeChannelNameForSort(rawName: String): String {
    var s = cleanDisplayChannelName(rawName).lowercase(Locale("tr", "TR"))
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
    s = s.replace(Regex("\\b(hd|fhd|uhd|4k|sd|tr)\\b"), " ")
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

fun getFallbackChannels(): List<TvChannel> = listOf(
    TvChannel("fb_1", "TRT 1", "https://tv-trt1.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("fb_2", "ATV", "https://trkvz-live.ercdn.net/atvhd/atvhd.m3u8", "Ulusal"),
    TvChannel("fb_3", "Show TV", "https://ciner-live.ercdn.net/showtv/showtv.m3u8", "Ulusal"),
    TvChannel("fb_4", "Star TV", "https://dogus-live.daioncdn.net/startv/startv.m3u8", "Ulusal"),
    TvChannel("fb_5", "Kanal D", "https://demiroren-live.daioncdn.net/kanald/kanald.m3u8", "Ulusal"),
    TvChannel("fb_6", "NOW TV", "https://uyum-live.ercdn.net/foxtv/foxtv.m3u8", "Ulusal"),
    TvChannel("fb_7", "TV8", "https://tv8-live.daioncdn.net/tv8/tv8.m3u8", "Ulusal"),
    TvChannel("fb_8", "TV8.5", "https://tv8-live.daioncdn.net/tv8bucuk/tv8bucuk.m3u8", "Ulusal"),
    TvChannel("fb_9", "Kanal 7", "https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8", "Ulusal"),
    TvChannel("fb_10", "Beyaz TV", "https://beyaztv-live.daioncdn.net/beyaztv/beyaztv.m3u8", "Ulusal"),
    TvChannel("fb_11", "360 TV", "https://turkmedya-live.ercdn.net/tv360/tv360.m3u8", "Ulusal"),
    TvChannel("fb_12", "Teve2", "https://demiroren-live.daioncdn.net/teve2/teve2.m3u8", "Ulusal"),
    TvChannel("fb_13", "TLC", "https://dogus-live.daioncdn.net/tlc/tlc.m3u8", "Ulusal"),
    TvChannel("fb_14", "DMAX", "https://dogus-live.daioncdn.net/dmax/dmax.m3u8", "Ulusal"),
    TvChannel("fb_15", "A2", "https://trkvz-live.ercdn.net/a2tv/a2tv.m3u8", "Ulusal"),
    TvChannel("fb_16", "TRT Haber", "https://tv-trthaber.medya.trt.com.tr/master.m3u8", "Haber"),
    TvChannel("fb_17", "Habertürk", "https://ciner-live.ercdn.net/haberturktv/haberturktv.m3u8", "Haber"),
    TvChannel("fb_18", "NTV", "https://dogus-live.daioncdn.net/ntv/ntv.m3u8", "Haber"),
    TvChannel("fb_19", "CNN Türk", "https://demiroren-live.daioncdn.net/cnnturk/cnnturk.m3u8", "Haber"),
    TvChannel("fb_20", "A Haber", "https://trkvz-live.ercdn.net/ahaberhd/ahaberhd.m3u8", "Haber"),
    TvChannel("fb_21", "Sözcü TV", "https://szctv-live.ercdn.net/szctv/szctv.m3u8", "Haber"),
    TvChannel("fb_22", "Halk TV", "https://halktv-live.daioncdn.net/halktv/halktv.m3u8", "Haber"),
    TvChannel("fb_23", "TV100", "https://tv100-live.daioncdn.net/tv100/tv100.m3u8", "Haber"),
    TvChannel("fb_24", "24 TV", "https://turkmedya-live.ercdn.net/tv24/tv24.m3u8", "Haber"),
    TvChannel("fb_25", "Bloomberg HT", "https://ciner-live.ercdn.net/bloomberght/bloomberght.m3u8", "Haber"),
    TvChannel("fb_26", "TRT Spor", "https://tv-trtspor1.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("fb_27", "TRT Spor Yıldız", "https://tv-trtspor2.medya.trt.com.tr/master.m3u8", "Spor"),
    TvChannel("fb_28", "A Spor", "https://trkvz-live.ercdn.net/asporhd/asporhd.m3u8", "Spor"),
    TvChannel("fb_29", "HT Spor", "https://ciner-live.ercdn.net/htspor/htspor.m3u8", "Spor"),
    TvChannel("fb_30", "Sports TV", "https://live.sportstv.com.tr/hls/low/sportstv_fhd/index.m3u8", "Spor"),
    TvChannel("fb_31", "TRT Belgesel", "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", "Belgesel"),
    TvChannel("fb_32", "TRT Çocuk", "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", "Çocuk"),
    TvChannel("fb_33", "Minika Çocuk", "https://trkvz-live.ercdn.net/minikacocuk/minikacocuk.m3u8", "Çocuk"),
    TvChannel("fb_34", "TRT Müzik", "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8", "Müzik"),
    TvChannel("fb_35", "Dream Türk", "https://demiroren-live.daioncdn.net/dreamturk/dreamturk.m3u8", "Müzik"),
    TvChannel("fb_36", "TRT Türk", "https://tv-trtturk.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("fb_37", "TRT Avaz", "https://tv-trtavaz.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("fb_38", "TRT Kurdi", "https://tv-trtkurdi.medya.trt.com.tr/master.m3u8", "Ulusal"),
    TvChannel("fb_39", "TRT World", "https://tv-trtworld.medya.trt.com.tr/master.m3u8", "Haber")
)

fun translateGroupName(rawGroup: String): String {
    val g = rawGroup.trim().lowercase(Locale.ENGLISH)
    return when {
        g.contains("news") -> "Haber"
        g.contains("sport") -> "Spor"
        g.contains("kid") || g.contains("anim") -> "Çocuk"
        g.contains("music") -> "Müzik"
        g.contains("doc") -> "Belgesel"
        g.contains("movie") || g.contains("cinema") -> "Sinema"
        g.contains("entertain") || g.contains("general") || g == "undefined" || g.isBlank() -> "Ulusal"
        else -> rawGroup.split(";").firstOrNull()?.ifBlank { "Ulusal" } ?: "Ulusal"
    }
}

fun parseM3uContent(content: String, prefixId: String, existingFavorites: Set<String> = emptySet()): List<TvChannel> {
    val result = mutableListOf<TvChannel>()
    val seenNames = mutableSetOf<String>()
    val lines = content.lines()
    var currentName: String? = null
    var currentGroup = "Ulusal"

    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#EXTINF:")) {
            val commaIndex = line.lastIndexOf(',')
            val rawTitle = if (commaIndex != -1 && commaIndex < line.length - 1) {
                line.substring(commaIndex + 1).trim()
            } else {
                "Kanal ${result.size + 1}"
            }
            currentName = cleanDisplayChannelName(rawTitle)
            val groupMatch = Regex("group-title=\"([^\"]*)\"").find(line)
            currentGroup = translateGroupName(groupMatch?.groupValues?.get(1) ?: "Ulusal")
        } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
            val cleanName = currentName ?: "Kanal ${result.size + 1}"
            val normKey = normalizeChannelNameForSort(cleanName)
            if (normKey.isNotEmpty() && !seenNames.contains(normKey)) {
                seenNames.add(normKey)
                result.add(
                    TvChannel(
                        id = "${prefixId}_${normKey.hashCode()}",
                        name = cleanName,
                        streamUrl = line,
                        group = currentGroup,
                        isFavorite = existingFavorites.contains(normKey)
                    )
                )
            }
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
    prefs.edit().putString("m3u_sources_v22", arr.toString()).apply()
}

fun loadSourcesFromPrefs(prefs: android.content.SharedPreferences): List<M3uSource> {
    val raw = prefs.getString("m3u_sources_v22", null)
        ?: prefs.getString("m3u_sources_v21", null)
        ?: prefs.getString("m3u_sources_v20", null)
        ?: prefs.getString("m3u_sources_v19", null)
    if (raw == null) {
        return listOf(
            M3uSource(
                id = "src_default",
                title = "Türkiye (Güncel)",
                url = LIVE_TURKEY_M3U_URL,
                pin = "",
                channels = getFallbackChannels()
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
            listOf(M3uSource("src_default", "Türkiye (Güncel)", LIVE_TURKEY_M3U_URL, "", getFallbackChannels()))
        } else out
    } catch (e: Exception) {
        listOf(M3uSource("src_default", "Türkiye (Güncel)", LIVE_TURKEY_M3U_URL, "", getFallbackChannels()))
    }
}

fun keyCodeToDigit(keyCode: Int): String? = when (keyCode) {
    KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> "0"
    KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> "1"
    KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> "2"
    KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> "3"
    KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> "4"
    KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> "5"
    KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> "6"
    KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> "7"
    KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> "8"
    KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> "9"
    else -> null
}

fun isSelectOrOkKey(keyCode: Int): Boolean {
    return keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
        keyCode == KeyEvent.KEYCODE_BUTTON_A
}

fun isNetworkAvailable(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } else {
        @Suppress("DEPRECATION")
        val netInfo = cm.activeNetworkInfo
        @Suppress("DEPRECATION")
        return netInfo != null && netInfo.isConnected
    }
}

fun isRemoteVersionNewer(remoteVer: String, localVer: String): Boolean {
    val rParts = remoteVer.removePrefix("v").trim().split(".").map { it.toIntOrNull() ?: 0 }
    val lParts = localVer.removePrefix("v").trim().split(".").map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(rParts.size, lParts.size)
    for (i in 0 until maxLen) {
        val r = rParts.getOrElse(i) { 0 }
        val l = lParts.getOrElse(i) { 0 }
        if (r > l) return true
        if (r < l) return false
    }
    return false
}

suspend fun downloadAndInstallApk(
    context: Context,
    apkUrl: String,
    onProgress: (Int) -> Unit,
    onError: (String) -> Unit
) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Lütfen IŞIK TV için 'Bilinmeyen uygulamaları yükle' iznini açın ve tekrar deneyin", Toast.LENGTH_LONG).show()
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
            }
            return
        }

        val apkFile = withContext(Dispatchers.IO) {
            var currentUrl = apkUrl
            var conn: HttpURLConnection
            var redirects = 0
            while (true) {
                conn = URL(currentUrl).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                val code = conn.responseCode
                if (code in 301..308 && redirects < 6) {
                    val loc = conn.getHeaderField("Location") ?: break
                    currentUrl = loc
                    redirects++
                } else {
                    break
                }
            }

            val totalBytes = conn.contentLength.toLong()
            val outDir = context.getExternalFilesDir(null) ?: context.cacheDir
            val targetFile = File(outDir, "ISIK-TV-update.apk")
            if (targetFile.exists()) targetFile.delete()

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var downloaded = 0L
                    var lastPct = -1
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloaded += bytesRead
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                }
            }
            targetFile
        }

        withContext(Dispatchers.Main) {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            onError("İndirme hatası: ${e.localizedMessage ?: "Bağlantı kesildi"}")
        }
    }
}

fun remuxTsToMp4(tsFile: File, mp4File: File): Boolean {
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    return try {
        extractor.setDataSource(tsFile.absolutePath)
        val trackCount = extractor.trackCount
        if (trackCount <= 0) return false

        muxer = MediaMuxer(mp4File.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val indexMap = HashMap<Int, Int>(trackCount)
        var maxInputSize = 256 * 1024

        for (i in 0 until trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                extractor.selectTrack(i)
                val dstIndex = muxer.addTrack(format)
                indexMap[i] = dstIndex
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    val size = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                    if (size > maxInputSize) maxInputSize = size
                }
            }
        }

        if (indexMap.isEmpty()) return false

        val buffer = ByteBuffer.allocate(maxInputSize)
        val bufferInfo = MediaCodec.BufferInfo()
        val firstPtsMap = HashMap<Int, Long>()

        muxer.start()
        while (true) {
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val trackIndex = extractor.sampleTrackIndex
            val dstTrack = indexMap[trackIndex]
            if (dstTrack != null) {
                val rawPts = extractor.sampleTime
                val basePts = firstPtsMap.getOrPut(trackIndex) { rawPts }
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = (rawPts - basePts).coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(dstTrack, buffer, bufferInfo)
            }
            extractor.advance()
        }
        muxer.stop()
        true
    } catch (_: Exception) {
        false
    } finally {
        try { muxer?.release() } catch (_: Exception) {}
        try { extractor.release() } catch (_: Exception) {}
    }
}

suspend fun recordOrDownloadStream(
    context: Context,
    channel: TvChannel,
    format: RecordingFormat,
    locationPreset: RecordingLocationPreset,
    customTreeUriStr: String,
    onStatusUpdate: (Long) -> Unit,
    onFinished: (String) -> Unit
) {
    val safeName = channel.name.replace(Regex("[^a-zA-Z0-9ğüşöçıİĞÜŞÖÇ_-]"), "_")
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val urlLower = channel.streamUrl.lowercase(Locale.ENGLISH)

    if (!urlLower.contains(".m3u8")) {
        withContext(Dispatchers.Main) {
            try {
                val ext = when {
                    urlLower.contains(".mkv") -> "mkv"
                    urlLower.contains(".ts") -> "ts"
                    else -> "mp4"
                }
                val fileName = "${safeName}_$stamp.$ext"
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val req = DownloadManager.Request(Uri.parse(channel.streamUrl))
                    .setTitle("IŞIK TV: ${channel.name}")
                    .setDescription("Yayın indiriliyor...")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "ISIK-TV/$fileName")
                dm.enqueue(req)
                onFinished("İndirme başlatıldı: Downloads/ISIK-TV/$fileName")
            } catch (e: Exception) {
                onFinished("İndirme başlatılamadı: ${e.localizedMessage}")
            }
        }
        return
    }

    withContext(Dispatchers.IO) {
        val tempTsFile = File(context.cacheDir, "rec_${safeName}_$stamp.ts")
        val tempMp4File = File(context.cacheDir, "rec_${safeName}_$stamp.mp4")
        val downloadedSegments = LinkedHashSet<String>()
        var totalBytes = 0L
        var isFirstPoll = true

        try {
            FileOutputStream(tempTsFile).use { fos ->
                while (isActive) {
                    var playlistUrl = channel.streamUrl
                    var playlistText = readUrlText(playlistUrl)

                    if (playlistText.contains("#EXT-X-STREAM-INF")) {
                        val subLine = playlistText.lines()
                            .map { it.trim() }
                            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                        if (subLine != null) {
                            playlistUrl = resolveRelativeUrl(playlistUrl, subLine)
                            playlistText = readUrlText(playlistUrl)
                        }
                    }

                    val allSegLines = playlistText.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }

                    val segLinesToProcess = if (isFirstPoll && allSegLines.size > 1) {
                        val oldOnes = allSegLines.dropLast(1)
                        oldOnes.forEach { oldSeg ->
                            downloadedSegments.add(resolveRelativeUrl(playlistUrl, oldSeg))
                        }
                        listOf(allSegLines.last())
                    } else {
                        allSegLines
                    }
                    isFirstPoll = false

                    for (seg in segLinesToProcess) {
                        if (!isActive) break
                        val segUrl = resolveRelativeUrl(playlistUrl, seg)
                        if (!downloadedSegments.contains(segUrl)) {
                            downloadedSegments.add(segUrl)
                            if (downloadedSegments.size > 400) {
                                val first = downloadedSegments.first()
                                downloadedSegments.remove(first)
                            }
                            try {
                                val bytes = readUrlBytes(segUrl)
                                fos.write(bytes)
                                fos.flush()
                                totalBytes += bytes.size
                                withContext(Dispatchers.Main) {
                                    onStatusUpdate(totalBytes)
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                    delay(2000)
                }
            }
        } catch (_: Exception) {
        }

        if (!tempTsFile.exists() || tempTsFile.length() == 0L) {
            tempTsFile.delete()
            withContext(Dispatchers.Main) {
                onFinished("Kayıt verisi alınamadı")
            }
            return@withContext
        }

        val finalFileToSave: File
        val finalExt: String
        val finalMime: String

        if (format == RecordingFormat.MP4 && remuxTsToMp4(tempTsFile, tempMp4File) && tempMp4File.length() > 0L) {
            tempTsFile.delete()
            finalFileToSave = tempMp4File
            finalExt = "mp4"
            finalMime = "video/mp4"
        } else {
            tempMp4File.delete()
            finalFileToSave = tempTsFile
            finalExt = "ts"
            finalMime = "video/mp2t"
        }

        val finalFileName = "${safeName}_$stamp.$finalExt"
        var savedLocationLabel = ""

        try {
            if (locationPreset == RecordingLocationPreset.CUSTOM && customTreeUriStr.isNotBlank()) {
                val treeUri = Uri.parse(customTreeUriStr)
                val pickedDir = DocumentFile.fromTreeUri(context, treeUri)
                val docFile = pickedDir?.createFile(finalMime, finalFileName)
                if (docFile != null) {
                    context.contentResolver.openOutputStream(docFile.uri)?.use { out ->
                        FileInputStream(finalFileToSave).use { inp ->
                            inp.copyTo(out)
                        }
                    }
                    savedLocationLabel = "Özel Klasör/$finalFileName"
                }
            }

            if (savedLocationLabel.isEmpty()) {
                val basePublicDir = if (locationPreset == RecordingLocationPreset.MOVIES) {
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                } else {
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                }
                val targetFolder = File(basePublicDir, "ISIK-TV")
                if (!targetFolder.exists()) targetFolder.mkdirs()
                val destFile = File(targetFolder, finalFileName)
                FileInputStream(finalFileToSave).use { inp ->
                    FileOutputStream(destFile).use { out ->
                        inp.copyTo(out)
                    }
                }
                MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(finalMime), null)
                val folderPrefix = if (locationPreset == RecordingLocationPreset.MOVIES) "Movies/ISIK-TV" else "Downloads/ISIK-TV"
                savedLocationLabel = "$folderPrefix/$finalFileName"
            }
        } catch (e: Exception) {
            savedLocationLabel = "Kayıt hatası: ${e.localizedMessage}"
        } finally {
            finalFileToSave.delete()
        }

        withContext(Dispatchers.Main) {
            onFinished("Kaydedildi: $savedLocationLabel")
        }
    }
}

private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
    return if (relative.startsWith("http://") || relative.startsWith("https://")) {
        relative
    } else {
        URL(URL(baseUrl), relative).toString()
    }
}

private fun readUrlText(urlStr: String): String {
    val conn = URL(urlStr).openConnection() as HttpURLConnection
    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    return conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
}

private fun readUrlBytes(urlStr: String): ByteArray {
    val conn = URL(urlStr).openConnection() as HttpURLConnection
    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    return conn.inputStream.use { it.readBytes() }
}

// Hem dokunmatik tıklamayı hem TV Box kumandasının OK (DPAD_CENTER / ENTER) tuşunu eksiksiz yakalayan yardımcı
fun Modifier.tvAndTouchClickable(
    onFocusChange: (Boolean) -> Unit = {},
    onActivate: () -> Unit
): Modifier = composed {
    this
        .onFocusChanged { onFocusChange(it.isFocused) }
        .focusable()
        .onKeyEvent { event ->
            if (isSelectOrOkKey(event.nativeKeyEvent.keyCode)) {
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP) {
                    onActivate()
                }
                true
            } else {
                false
            }
        }
        .clickable { onActivate() }
}

@Composable
fun TvFocusableIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    bgColor: Color = Color.Transparent,
    size: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val baseMod = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    Box(
        modifier = baseMod
            .size(size)
            .background(
                color = if (isFocused) Color(0xFFE50914) else bgColor,
                shape = CircleShape
            )
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = Color.White,
                shape = CircleShape
            )
            .tvAndTouchClickable(
                onFocusChange = { isFocused = it },
                onActivate = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) Color.White else tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun TvFocusableActionButton(
    text: String,
    containerColor: Color = Color(0xFF2C2C2C),
    textColor: Color = Color.White,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val baseMod = if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier
    Box(
        modifier = baseMod
            .background(
                color = if (isFocused) Color(0xFFE50914) else containerColor,
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = Color.White,
                shape = RoundedCornerShape(8.dp)
            )
            .tvAndTouchClickable(
                onFocusChange = { isFocused = it },
                onActivate = onClick
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isFocused) Color.White else textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun IsikTvApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("isik_tv_prefs", Context.MODE_PRIVATE) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    val rootFocusRequester = remember { FocusRequester() }
    val activeChannelFocusRequester = remember { FocusRequester() }
    val unlockButtonFocusRequester = remember { FocusRequester() }
    val settingsButtonFocusRequester = remember { FocusRequester() }
    val menuFirstItemFocusRequester = remember { FocusRequester() }
    val settingsFirstItemFocusRequester = remember { FocusRequester() }
    val m3uFirstItemFocusRequester = remember { FocusRequester() }
    val editFirstItemFocusRequester = remember { FocusRequester() }
    val exitConfirmFocusRequester = remember { FocusRequester() }
    val channelListState = rememberLazyListState()

    var sources by remember { mutableStateOf(loadSourcesFromPrefs(prefs)) }
    var startupSourceId by remember { mutableStateOf(prefs.getString("startup_source_id", "src_default") ?: "src_default") }
    var activeSourceId by remember {
        val savedStartup = prefs.getString("startup_source_id", "src_default") ?: "src_default"
        val loaded = loadSourcesFromPrefs(prefs)
        val validId = if (loaded.any { it.id == savedStartup }) savedStartup else loaded.first().id
        mutableStateOf(validId)
    }
    var unlockedSourceIds by remember { mutableStateOf(setOf<String>()) }
    var showOnlyFavorites by remember { mutableStateOf(false) }
    var syncStatusBadge by remember { mutableStateOf("Canlı Liste") }

    var channelSearchQuery by remember { mutableStateOf("") }

    var aspectMode by remember {
        val savedCode = prefs.getString("video_aspect_mode", "fit") ?: "fit"
        mutableStateOf(VideoAspectMode.entries.find { it.code == savedCode } ?: VideoAspectMode.FIT)
    }

    var recordingFormat by remember {
        val savedFmt = prefs.getString("recording_format", "mp4") ?: "mp4"
        mutableStateOf(RecordingFormat.entries.find { it.ext == savedFmt } ?: RecordingFormat.MP4)
    }
    var recordingLocationPreset by remember {
        val savedLoc = prefs.getString("recording_location_preset", "downloads") ?: "downloads"
        mutableStateOf(RecordingLocationPreset.entries.find { it.code == savedLoc } ?: RecordingLocationPreset.DOWNLOADS)
    }
    var customRecordingUriStr by remember {
        mutableStateOf(prefs.getString("custom_recording_uri", "") ?: "")
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            customRecordingUriStr = uri.toString()
            recordingLocationPreset = RecordingLocationPreset.CUSTOM
            prefs.edit()
                .putString("custom_recording_uri", uri.toString())
                .putString("recording_location_preset", RecordingLocationPreset.CUSTOM.code)
                .apply()
            Toast.makeText(context, "Özel kayıt klasörü seçildi", Toast.LENGTH_SHORT).show()
        }
    }

    var recordingJob by remember { mutableStateOf<Job?>(null) }
    var recordingChannelName by remember { mutableStateOf<String?>(null) }
    var recordedBytes by remember { mutableLongStateOf(0L) }

    var isTouchGesturesEnabled by remember {
        mutableStateOf(prefs.getBoolean("touch_gestures_enabled", true))
    }

    var typedChannelDigits by remember { mutableStateOf("") }
    var channelOsdBannerText by remember { mutableStateOf<String?>(null) }

    var connectionQuality by remember { mutableStateOf(ConnectionQuality.MODERATE) }
    var hasTriedBackupStream by remember { mutableStateOf(false) }

    var availableUpdateVersion by remember { mutableStateOf<String?>(null) }
    var availableUpdateUrl by remember { mutableStateOf<String?>(null) }
    var availableUpdateNotes by remember { mutableStateOf("") }
    var showUpdatePopup by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgressPct by remember { mutableIntStateOf(0) }

    val activeSource = remember(sources, activeSourceId) {
        sources.find { it.id == activeSourceId } ?: sources.first()
    }

    val isActiveSourceLocked = remember(activeSource, unlockedSourceIds) {
        activeSource.pin.isNotBlank() && !unlockedSourceIds.contains(activeSource.id)
    }

    val currentSourceChannels = remember(activeSource, isActiveSourceLocked) {
        if (isActiveSourceLocked) emptyList() else activeSource.channels
    }

    val displayedChannels = remember(currentSourceChannels, showOnlyFavorites, channelSearchQuery) {
        val baseList = if (showOnlyFavorites) {
            val favs = currentSourceChannels.filter { it.isFavorite }
            if (favs.isEmpty()) currentSourceChannels else favs
        } else {
            currentSourceChannels
        }
        val q = normalizeForSearch(channelSearchQuery)
        if (q.length >= 3) {
            baseList.filter { ch ->
                normalizeForSearch(ch.name).contains(q) || normalizeForSearch(ch.group).contains(q)
            }
        } else {
            baseList
        }
    }

    var activeChannelId by remember { mutableStateOf(displayedChannels.firstOrNull()?.id ?: "") }

    LaunchedEffect(activeSourceId, isActiveSourceLocked) {
        if (!isActiveSourceLocked && currentSourceChannels.isNotEmpty() && currentSourceChannels.none { it.id == activeChannelId }) {
            activeChannelId = currentSourceChannels.first().id
        }
    }

    val playingChannel = remember(currentSourceChannels, activeChannelId) {
        currentSourceChannels.find { it.id == activeChannelId } ?: currentSourceChannels.firstOrNull()
    }

    val selectedIndexInDisplayed = remember(displayedChannels, activeChannelId) {
        val idx = displayedChannels.indexOfFirst { it.id == activeChannelId }
        if (idx >= 0) idx else 0
    }

    val selectedIndexInFull = remember(currentSourceChannels, activeChannelId) {
        val idx = currentSourceChannels.indexOfFirst { it.id == activeChannelId }
        if (idx >= 0) idx else 0
    }

    var isChannelDrawerOpen by remember { mutableStateOf(true) }
    var isControlsVisible by remember { mutableStateOf(true) }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    var focusRequestTrigger by remember { mutableIntStateOf(0) }
    var uiInteractionTick by remember { mutableIntStateOf(0) }

    var newM3uTitle by remember { mutableStateOf("") }
    var newM3uUrl by remember { mutableStateOf("") }
    var newM3uPin by remember { mutableStateOf("") }
    var isLoadingM3u by remember { mutableStateOf(false) }

    var pendingUnlockSource by remember { mutableStateOf<M3uSource?>(null) }
    var pinEntryInput by remember { mutableStateOf("") }

    var editingChannel by remember { mutableStateOf<TvChannel?>(null) }
    var editingNameInput by remember { mutableStateOf("") }

    var isPlaying by remember { mutableStateOf(true) }
    var streamStatusText by remember { mutableStateOf("Canlı") }

    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var smoothVolumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat())
    }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var gestureIndicatorText by remember { mutableStateOf<String?>(null) }
    var gestureIndicatorTrigger by remember { mutableIntStateOf(0) }
    var orientationMode by remember { mutableStateOf(prefs.getString("orientation", "auto") ?: "auto") }

    var updateStatus by remember { mutableStateOf("Sürüm kontrol ediliyor...") }
    var latestReleaseUrl by remember { mutableStateOf<String?>(null) }

    val isAnyModalOpen = activeDialog != null || pendingUnlockSource != null || editingChannel != null || showUpdatePopup

    fun registerUserActivity() {
        uiInteractionTick++
    }

    // 2. Menü / Kontrol çubuğu / Kanal listesi 6 saniye işlem görmezse otomatik kapanıp tam ekran yayına döner
    LaunchedEffect(isControlsVisible, isChannelDrawerOpen, uiInteractionTick, isAnyModalOpen, channelSearchQuery) {
        if ((isControlsVisible || isChannelDrawerOpen) && !isAnyModalOpen && channelSearchQuery.isEmpty()) {
            delay(6000)
            isControlsVisible = false
            isChannelDrawerOpen = false
            delay(50)
            try { rootFocusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    LaunchedEffect(gestureIndicatorTrigger) {
        if (gestureIndicatorText != null) {
            delay(1500)
            gestureIndicatorText = null
        }
    }

    fun showTransientIndicator(text: String) {
        gestureIndicatorText = text
        gestureIndicatorTrigger++
    }

    fun setVideoAspectMode(mode: VideoAspectMode, showToast: Boolean = true) {
        aspectMode = mode
        prefs.edit().putString("video_aspect_mode", mode.code).apply()
        if (showToast) {
            showTransientIndicator("Format: ${mode.label}")
        }
    }

    fun cycleVideoAspectMode() {
        val all = VideoAspectMode.entries
        val next = all[(all.indexOf(aspectMode) + 1) % all.size]
        setVideoAspectMode(next, showToast = true)
    }

    fun setRecordingFormat(fmt: RecordingFormat) {
        recordingFormat = fmt
        prefs.edit().putString("recording_format", fmt.ext).apply()
        Toast.makeText(context, "Kayıt formatı: .${fmt.ext.uppercase()}", Toast.LENGTH_SHORT).show()
    }

    fun setRecordingLocationPreset(preset: RecordingLocationPreset) {
        if (preset == RecordingLocationPreset.CUSTOM) {
            folderPickerLauncher.launch(null)
        } else {
            recordingLocationPreset = preset
            prefs.edit().putString("recording_location_preset", preset.code).apply()
            Toast.makeText(context, "Kayıt yeri: ${preset.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleStreamDownload(channel: TvChannel) {
        if (recordingJob != null) {
            recordingJob?.cancel()
            recordingJob = null
            recordingChannelName = null
            Toast.makeText(context, "Kayıt durduruluyor, dosya hazırlanıyor...", Toast.LENGTH_SHORT).show()
        } else {
            recordingChannelName = channel.name
            recordedBytes = 0L
            Toast.makeText(context, "'${channel.name}' canlı kaydı başladı (.${recordingFormat.ext})", Toast.LENGTH_SHORT).show()
            recordingJob = scope.launch {
                recordOrDownloadStream(
                    context = context,
                    channel = channel,
                    format = recordingFormat,
                    locationPreset = recordingLocationPreset,
                    customTreeUriStr = customRecordingUriStr,
                    onStatusUpdate = { bytes -> recordedBytes = bytes },
                    onFinished = { msg ->
                        recordingJob = null
                        recordingChannelName = null
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }

    fun toggleTouchGestures(enabled: Boolean) {
        isTouchGesturesEnabled = enabled
        prefs.edit().putBoolean("touch_gestures_enabled", enabled).apply()
        val msg = if (enabled) "Kaydırma kontrolleri: AÇIK" else "Kaydırma kontrolleri: KİLİTLİ"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(isChannelDrawerOpen, activeSourceId, isActiveSourceLocked, focusRequestTrigger) {
        if (isChannelDrawerOpen && activeDialog == null && pendingUnlockSource == null) {
            delay(100)
            if (isActiveSourceLocked) {
                try { unlockButtonFocusRequester.requestFocus() } catch (_: Exception) {}
            } else if (displayedChannels.isNotEmpty()) {
                val targetIdx = selectedIndexInDisplayed.coerceIn(0, displayedChannels.lastIndex)
                try {
                    channelListState.scrollToItem(targetIdx)
                    delay(50)
                    activeChannelFocusRequester.requestFocus()
                } catch (_: Exception) {}
            }
        }
    }

    LaunchedEffect(activeDialog) {
        delay(80)
        try {
            when (activeDialog) {
                "menu" -> menuFirstItemFocusRequester.requestFocus()
                "settings" -> settingsFirstItemFocusRequester.requestFocus()
                "m3u_manager" -> m3uFirstItemFocusRequester.requestFocus()
                "edit_channels" -> editFirstItemFocusRequester.requestFocus()
                "exit_confirm" -> exitConfirmFocusRequester.requestFocus()
                null -> {
                    if (!isChannelDrawerOpen && !isControlsVisible) {
                        rootFocusRequester.requestFocus()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun openDrawerWithFocus() {
        isChannelDrawerOpen = true
        registerUserActivity()
        focusRequestTrigger++
    }

    fun closeDrawerAndRestoreFocus() {
        isChannelDrawerOpen = false
        if (!isControlsVisible) {
            scope.launch {
                delay(50)
                try { rootFocusRequester.requestFocus() } catch (_: Exception) {}
            }
        }
    }

    fun jumpToChannelNumber(number1Based: Int) {
        val list = if (displayedChannels.isNotEmpty()) displayedChannels else currentSourceChannels
        if (list.isEmpty()) return
        val targetIndex = number1Based - 1
        if (targetIndex in list.indices) {
            val targetChannel = list[targetIndex]
            activeChannelId = targetChannel.id
            channelOsdBannerText = "${number1Based}. ${targetChannel.name}"
            scope.launch {
                if (isChannelDrawerOpen && targetIndex in displayedChannels.indices) {
                    channelListState.animateScrollToItem(targetIndex)
                }
            }
        } else {
            Toast.makeText(context, "Kanal $number1Based bulunamadı (Toplam: ${list.size})", Toast.LENGTH_SHORT).show()
        }
    }

    fun switchToNextChannel() {
        val list = if (displayedChannels.isNotEmpty()) displayedChannels else currentSourceChannels
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == activeChannelId }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % list.size
        val nextCh = list[nextIdx]
        activeChannelId = nextCh.id
        channelOsdBannerText = "${nextIdx + 1}. ${nextCh.name}"
        if (isChannelDrawerOpen && nextIdx in displayedChannels.indices) {
            scope.launch { channelListState.animateScrollToItem(nextIdx) }
        }
    }

    fun switchToPreviousChannel() {
        val list = if (displayedChannels.isNotEmpty()) displayedChannels else currentSourceChannels
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == activeChannelId }
        val prevIdx = when {
            currentIdx < 0 -> 0
            currentIdx - 1 < 0 -> list.size - 1
            else -> currentIdx - 1
        }
        val prevCh = list[prevIdx]
        activeChannelId = prevCh.id
        channelOsdBannerText = "${prevIdx + 1}. ${prevCh.name}"
        if (isChannelDrawerOpen && prevIdx in displayedChannels.indices) {
            scope.launch { channelListState.animateScrollToItem(prevIdx) }
        }
    }

    LaunchedEffect(typedChannelDigits) {
        if (typedChannelDigits.isNotEmpty()) {
            delay(1500)
            val num = typedChannelDigits.toIntOrNull()
            typedChannelDigits = ""
            if (num != null && num > 0) {
                jumpToChannelNumber(num)
            }
        }
    }

    LaunchedEffect(channelOsdBannerText) {
        if (channelOsdBannerText != null) {
            delay(2000)
            channelOsdBannerText = null
        }
    }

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

    fun setStartupSource(sourceId: String) {
        startupSourceId = sourceId
        prefs.edit().putString("startup_source_id", sourceId).apply()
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

    suspend fun syncDefaultTurkeySource(silent: Boolean = true) {
        val defSrc = sources.find { it.id == "src_default" } ?: return
        val targetUrl = defSrc.url.ifBlank { LIVE_TURKEY_M3U_URL }
        if (!silent) isLoadingM3u = true
        syncStatusBadge = "Güncelleniyor..."
        try {
            val text = withContext(Dispatchers.IO) {
                val conn = URL(targetUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            }
            val existingFavs = defSrc.channels.filter { it.isFavorite }
                .map { normalizeChannelNameForSort(it.name) }
                .toSet()
            val freshChannels = parseM3uContent(text, "src_default", existingFavs)
            if (freshChannels.isNotEmpty()) {
                val updated = sources.map {
                    if (it.id == "src_default") it.copy(channels = freshChannels) else it
                }
                updateSources(updated)
                if (activeSourceId == "src_default" && freshChannels.none { it.id == activeChannelId }) {
                    activeChannelId = freshChannels.first().id
                }
                syncStatusBadge = "Güncel"
                if (!silent) {
                    Toast.makeText(context, "Türkiye listesi güncellendi (${freshChannels.size} kanal)", Toast.LENGTH_SHORT).show()
                }
            } else {
                val fallback = if (defSrc.channels.isNotEmpty()) defSrc.channels else getFallbackChannels()
                val updated = sources.map {
                    if (it.id == "src_default") it.copy(channels = fallback) else it
                }
                updateSources(updated)
                syncStatusBadge = "Yedek Liste"
            }
        } catch (e: Exception) {
            val fallback = if (defSrc.channels.isNotEmpty()) defSrc.channels else getFallbackChannels()
            val updated = sources.map {
                if (it.id == "src_default") it.copy(channels = fallback) else it
            }
            updateSources(updated)
            syncStatusBadge = "Çevrimdışı Yedek"
            if (!silent) {
                Toast.makeText(context, "Sunucuya erişilemedi, yerleşik yedek liste kullanılıyor", Toast.LENGTH_SHORT).show()
            }
        } finally {
            if (!silent) isLoadingM3u = false
        }
    }

    suspend fun checkGitHubUpdate(showPopupIfNew: Boolean = false) {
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
                val bodyText = json.optString("body", "Yeni sürüm iyileştirmeleri ve hata düzeltmeleri.")
                var downloadUrl = json.optString("html_url", "https://github.com/mmsuveren-ctrl/ISIK-TV/releases")

                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            downloadUrl = asset.optString("browser_download_url", downloadUrl)
                            break
                        }
                    }
                }

                val cleanTag = tagName.removePrefix("v").trim()
                if (cleanTag.isNotEmpty() && isRemoteVersionNewer(cleanTag, BuildConfig.VERSION_NAME)) {
                    updateStatus = "Yeni sürüm mevcut: v$cleanTag"
                    latestReleaseUrl = downloadUrl
                    availableUpdateVersion = "v$cleanTag"
                    availableUpdateUrl = downloadUrl
                    availableUpdateNotes = bodyText
                    if (showPopupIfNew) {
                        showUpdatePopup = true
                    }
                } else {
                    updateStatus = "Uygulamanız güncel (v${BuildConfig.VERSION_NAME})"
                    latestReleaseUrl = null
                }
            } else {
                updateStatus = "Uygulamanız güncel (v${BuildConfig.VERSION_NAME})"
            }
        } catch (e: Exception) {
            updateStatus = "Güncelleme kontrolü yapılamadı (Mevcut: v${BuildConfig.VERSION_NAME})"
        }
    }

    LaunchedEffect(Unit) {
        applyOrientation(orientationMode)
        launch { syncDefaultTurkeySource(silent = true) }
        launch { checkGitHubUpdate(showPopupIfNew = true) }
    }

    fun setSmoothVolume(newFraction: Float) {
        val clamped = newFraction.coerceIn(0f, 1f)
        smoothVolumeLevel = clamped
        val targetStep = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
        if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) != targetStep) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        }
        val pct = (clamped * 100).roundToInt()
        showTransientIndicator("Ses: %$pct")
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
        showTransientIndicator("Parlaklık: %$pct")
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
                    channelSearchQuery = ""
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
        if (source.id == "src_default") {
            syncDefaultTurkeySource(silent = false)
            return
        }
        if (source.url.isBlank()) return
        isLoadingM3u = true
        try {
            val text = withContext(Dispatchers.IO) {
                URL(source.url).readText(Charsets.UTF_8)
            }
            val existingFavs = source.channels.filter { it.isFavorite }
                .map { normalizeChannelNameForSort(it.name) }
                .toSet()
            val parsed = parseM3uContent(text, source.id, existingFavs)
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

    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(8000, 25000, 600, 1200)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(8000)

        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // 3. Uygulama arka plana atıldığında (Home tuşu / uygulama değiştirme) sesi ve yayını otomatik duraklat
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    try {
                        exoPlayer.playWhenReady = false
                        exoPlayer.pause()
                        isPlaying = false
                    } catch (_: Exception) {
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    try {
                        if (playingChannel != null) {
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                            exoPlayer.play()
                            isPlaying = true
                        }
                    } catch (_: Exception) {
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(exoPlayer, playingChannel?.id) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val norm = normalizeChannelNameForSort(playingChannel?.name ?: "")
                if (!hasTriedBackupStream && norm.contains("show")) {
                    hasTriedBackupStream = true
                    streamStatusText = "Yedek sunucuya geçiliyor..."
                    connectionQuality = ConnectionQuality.MODERATE
                    exoPlayer.setMediaItem(MediaItem.fromUri("https://ciner-live.ercdn.net/showtv/showtv.m3u8"))
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } else {
                    streamStatusText = "Yayın açılmadı (Bağlantı zayıf veya kaynak kapalı)"
                    connectionQuality = ConnectionQuality.POOR
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        streamStatusText = "Yükleniyor..."
                        connectionQuality = if (isNetworkAvailable(context)) ConnectionQuality.MODERATE else ConnectionQuality.POOR
                    }
                    Player.STATE_READY -> {
                        streamStatusText = "Canlı"
                        connectionQuality = ConnectionQuality.GOOD
                    }
                    Player.STATE_ENDED -> {
                        streamStatusText = "Yayın sonlandı"
                        connectionQuality = ConnectionQuality.POOR
                    }
                    else -> {}
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(2000)
            if (!isNetworkAvailable(context)) {
                connectionQuality = ConnectionQuality.POOR
            } else if (exoPlayer.playerError != null) {
                connectionQuality = ConnectionQuality.POOR
            } else if (exoPlayer.playbackState == Player.STATE_BUFFERING) {
                val bufferedAheadMs = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
                connectionQuality = if (bufferedAheadMs < 500L) ConnectionQuality.POOR else ConnectionQuality.MODERATE
            } else if (exoPlayer.playbackState == Player.STATE_READY && exoPlayer.isPlaying) {
                val bufferedAheadMs = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
                connectionQuality = when {
                    bufferedAheadMs >= 1500L -> ConnectionQuality.GOOD
                    bufferedAheadMs >= 400L -> ConnectionQuality.MODERATE
                    else -> ConnectionQuality.POOR
                }
            }
        }
    }

    fun exitApplication() {
        try {
            recordingJob?.cancel()
            exoPlayer.stop()
            exoPlayer.release()
        } catch (_: Exception) {
        }
        activity?.finishAffinity()
    }

    LaunchedEffect(playingChannel?.id, playingChannel?.streamUrl) {
        if (playingChannel != null) {
            hasTriedBackupStream = false
            streamStatusText = "Bağlanıyor..."
            connectionQuality = if (isNetworkAvailable(context)) ConnectionQuality.MODERATE else ConnectionQuality.POOR
            val mediaItem = MediaItem.fromUri(playingChannel.streamUrl)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            isPlaying = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recordingJob?.cancel()
            exoPlayer.release()
        }
    }

    BackHandler(enabled = true) {
        when {
            typedChannelDigits.isNotEmpty() -> typedChannelDigits = ""
            showUpdatePopup -> showUpdatePopup = false
            pendingUnlockSource != null -> pendingUnlockSource = null
            editingChannel != null -> editingChannel = null
            activeDialog != null -> activeDialog = null
            channelSearchQuery.isNotEmpty() -> channelSearchQuery = ""
            isChannelDrawerOpen -> closeDrawerAndRestoreFocus()
            isControlsVisible -> {
                isControlsVisible = false
                scope.launch {
                    delay(50)
                    try { rootFocusRequester.requestFocus() } catch (_: Exception) {}
                }
            }
            else -> activeDialog = "exit_confirm"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (isAnyModalOpen) return@onPreviewKeyEvent false
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val code = event.nativeKeyEvent.keyCode

                    // Kullanıcı kumandada herhangi bir tuşa bastığında 6 sn otomatik kapanma sayacını sıfırla
                    if (isControlsVisible || isChannelDrawerOpen) {
                        registerUserActivity()
                    }

                    val digit = keyCodeToDigit(code)
                    if (digit != null && !isChannelDrawerOpen) {
                        if (typedChannelDigits.length < 4) {
                            typedChannelDigits += digit
                        } else {
                            typedChannelDigits = digit
                        }
                        return@onPreviewKeyEvent true
                    }

                    when (code) {
                        KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                            switchToNextChannel()
                            true
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                            switchToPreviousChannel()
                            true
                        }
                        KeyEvent.KEYCODE_GUIDE, KeyEvent.KEYCODE_TV -> {
                            if (!isChannelDrawerOpen) {
                                openDrawerWithFocus()
                            } else {
                                closeDrawerAndRestoreFocus()
                            }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            if (!isChannelDrawerOpen && !isControlsVisible) {
                                switchToPreviousChannel()
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!isChannelDrawerOpen && !isControlsVisible) {
                                switchToNextChannel()
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (!isChannelDrawerOpen && !isControlsVisible) {
                                openDrawerWithFocus()
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (!isChannelDrawerOpen && !isControlsVisible) {
                                isControlsVisible = true
                                registerUserActivity()
                                scope.launch {
                                    delay(60)
                                    try { settingsButtonFocusRequester.requestFocus() } catch (_: Exception) {}
                                }
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (typedChannelDigits.isNotEmpty()) {
                                val num = typedChannelDigits.toIntOrNull()
                                typedChannelDigits = ""
                                if (num != null && num > 0) {
                                    jumpToChannelNumber(num)
                                }
                                true
                            } else if (!isChannelDrawerOpen && !isControlsVisible) {
                                isControlsVisible = true
                                registerUserActivity()
                                scope.launch {
                                    delay(60)
                                    try { settingsButtonFocusRequester.requestFocus() } catch (_: Exception) {}
                                }
                                true
                            } else {
                                // Kontroller veya kanal listesi zaten açıksa olayı odaktaki alt butona/kanala bırak
                                false
                            }
                        }
                        KeyEvent.KEYCODE_MENU -> {
                            activeDialog = "menu"
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .pointerInput(isTouchGesturesEnabled) {
                if (isTouchGesturesEnabled) {
                    var totalDragX = 0f
                    var totalDragY = 0f
                    var isHorizontalSwipe: Boolean? = null

                    detectDragGestures(
                        onDragStart = {
                            totalDragX = 0f
                            totalDragY = 0f
                            isHorizontalSwipe = null
                        },
                        onDragEnd = {
                            if (isHorizontalSwipe == true && abs(totalDragX) > 90f) {
                                if (totalDragX < 0f) {
                                    switchToNextChannel()
                                } else {
                                    switchToPreviousChannel()
                                }
                            }
                            totalDragX = 0f
                            totalDragY = 0f
                            isHorizontalSwipe = null
                        },
                        onDragCancel = {
                            totalDragX = 0f
                            totalDragY = 0f
                            isHorizontalSwipe = null
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y

                        if (isHorizontalSwipe == null && (abs(totalDragX) > 24f || abs(totalDragY) > 24f)) {
                            isHorizontalSwipe = abs(totalDragX) > abs(totalDragY)
                        }

                        if (isHorizontalSwipe == false) {
                            val width = size.width
                            val isLeftSide = change.position.x < width / 2f
                            if (isLeftSide) {
                                changeBrightness(-dragAmount.y / 800f)
                            } else {
                                setSmoothVolume(smoothVolumeLevel + (-dragAmount.y / 800f))
                            }
                        }
                    }
                }
            }
            .clickable {
                isControlsVisible = !isControlsVisible
                if (isControlsVisible) {
                    registerUserActivity()
                } else {
                    isChannelDrawerOpen = false
                }
            }
    ) {
        // Video Oynatıcı
        val playerContainerModifier = when (aspectMode) {
            VideoAspectMode.RATIO_16_9 -> Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
            VideoAspectMode.RATIO_4_3 -> Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .aspectRatio(4f / 3f)
            else -> Modifier.fillMaxSize()
        }

        val targetResizeMode = when (aspectMode) {
            VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            VideoAspectMode.FILL, VideoAspectMode.RATIO_16_9, VideoAspectMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = targetResizeMode
                }
            },
            update = { view ->
                if (view.resizeMode != targetResizeMode) {
                    view.resizeMode = targetResizeMode
                }
            },
            modifier = playerContainerModifier
        )

        // Sağ Üst Köşede Minimal Bağlantı Durum Noktası + Kayıt Göstergesi
        val dotColor = when (connectionQuality) {
            ConnectionQuality.GOOD -> Color(0xFF00E676)
            ConnectionQuality.MODERATE -> Color(0xFFFFD600)
            ConnectionQuality.POOR -> Color(0xFFFF1744)
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = if (isControlsVisible) 66.dp else 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (recordingChannelName != null) {
                val mbText = String.format(Locale.US, "%.1f MB", recordedBytes / (1024f * 1024f))
                Row(
                    modifier = Modifier
                        .background(Color(0xCCE50914), RoundedCornerShape(10.dp))
                        .clickable { playingChannel?.let { toggleStreamDownload(it) } }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).background(Color.White, CircleShape))
                    Text("REC (${recordingFormat.ext.uppercase()}) $mbText", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(dotColor, CircleShape)
                    .border(1.dp, Color(0xAA000000), CircleShape)
            )
        }

        // Sağ Üstte Rakam Girişi ve Kanal Geçiş OSD Göstergesi
        if (typedChannelDigits.isNotEmpty() || channelOsdBannerText != null) {
            val previewNum = typedChannelDigits.toIntOrNull()
            val previewChannel = if (previewNum != null && previewNum in 1..displayedChannels.size) {
                displayedChannels[previewNum - 1].name
            } else null

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (isControlsVisible) 88.dp else 34.dp, end = 24.dp)
                    .background(Color(0xE6121212), RoundedCornerShape(12.dp))
                    .border(2.dp, Color(0xFFE50914), RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                if (typedChannelDigits.isNotEmpty()) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "CH $typedChannelDigits",
                            color = Color(0xFFFFD54F),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (previewChannel != null) {
                            Text(
                                text = previewChannel,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else if (channelOsdBannerText != null) {
                    Text(
                        text = channelOsdBannerText!!,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Ses / Parlaklık / Ekran Formatı Geçici Göstergesi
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

        // Üst Bilgi ve Kumanda Odaklı Kontrol Çubuğu
        if (isControlsVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xD90A0A0A))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { registerUserActivity() }
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TvFocusableIconButton(
                        icon = Icons.Default.List,
                        contentDescription = "Kanal Listesi",
                        size = 34.dp,
                        iconSize = 18.dp,
                        onClick = {
                            registerUserActivity()
                            if (isChannelDrawerOpen) closeDrawerAndRestoreFocus()
                            else openDrawerWithFocus()
                        }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "${selectedIndexInFull + 1}. ${playingChannel?.name ?: "IŞIK TV"}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeSource.title} • $streamStatusText • v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFFAAAAAA),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (playingChannel != null) {
                        TvFocusableIconButton(
                            icon = if (playingChannel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Favori",
                            tint = if (playingChannel.isFavorite) Color(0xFFFFD54F) else Color.White,
                            size = 32.dp,
                            iconSize = 17.dp,
                            onClick = {
                                registerUserActivity()
                                toggleFavorite(playingChannel.id)
                            }
                        )
                    }
                    TvFocusableIconButton(
                        icon = if (isTouchGesturesEnabled) Icons.Default.TouchApp else Icons.Default.DoNotTouch,
                        contentDescription = "Kaydırma Kontrollerini Aç/Kapat",
                        tint = if (isTouchGesturesEnabled) Color(0xFF81C784) else Color(0xFFFF8A80),
                        size = 32.dp,
                        iconSize = 17.dp,
                        onClick = {
                            registerUserActivity()
                            toggleTouchGestures(!isTouchGesturesEnabled)
                        }
                    )
                    TvFocusableIconButton(
                        icon = if (recordingChannelName != null) Icons.Default.StopCircle else Icons.Default.Download,
                        contentDescription = "Yayını İndir / Kaydet",
                        tint = if (recordingChannelName != null) Color(0xFFFF5252) else Color(0xFF64B5F6),
                        size = 32.dp,
                        iconSize = 17.dp,
                        onClick = {
                            registerUserActivity()
                            playingChannel?.let { toggleStreamDownload(it) }
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.OpenInNew,
                        contentDescription = "Harici Oynatıcı",
                        size = 32.dp,
                        iconSize = 17.dp,
                        onClick = {
                            registerUserActivity()
                            playingChannel?.let { openInExternalPlayer(it) }
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.ScreenRotation,
                        contentDescription = "Ekran Döndür",
                        size = 32.dp,
                        iconSize = 17.dp,
                        onClick = {
                            registerUserActivity()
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
                            showTransientIndicator(label)
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Menü ve Ayarlar",
                        size = 32.dp,
                        iconSize = 17.dp,
                        focusRequester = settingsButtonFocusRequester,
                        onClick = { activeDialog = "menu" }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.PowerSettingsNew,
                        contentDescription = "Çıkış",
                        tint = Color(0xFFFF5252),
                        size = 32.dp,
                        iconSize = 17.dp,
                        onClick = { activeDialog = "exit_confirm" }
                    )
                }
            }

            // Alt Oynatma Kontrolleri
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0xD90A0A0A))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { registerUserActivity() }
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvFocusableIconButton(
                        icon = Icons.Default.SkipPrevious,
                        contentDescription = "Önceki Kanal",
                        onClick = {
                            registerUserActivity()
                            switchToPreviousChannel()
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.VolumeDown,
                        contentDescription = "Ses Azalt",
                        onClick = {
                            registerUserActivity()
                            stepVolume(-1)
                        }
                    )
                    TvFocusableIconButton(
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Oynat/Duraklat",
                        bgColor = Color(0xFFE50914),
                        size = 44.dp,
                        iconSize = 24.dp,
                        onClick = {
                            registerUserActivity()
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                                isPlaying = false
                            } else {
                                exoPlayer.play()
                                isPlaying = true
                            }
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.VolumeUp,
                        contentDescription = "Ses Artır",
                        onClick = {
                            registerUserActivity()
                            stepVolume(1)
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.BrightnessMedium,
                        contentDescription = "Parlaklık",
                        onClick = {
                            registerUserActivity()
                            val nextB = if (brightness >= 0.9f) 0.25f else brightness + 0.25f
                            changeBrightness(nextB - brightness)
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.AspectRatio,
                        contentDescription = "Ekran Formatı (16:9 / 4:3)",
                        tint = if (aspectMode != VideoAspectMode.FIT) Color(0xFFFFD54F) else Color.White,
                        onClick = {
                            registerUserActivity()
                            cycleVideoAspectMode()
                        }
                    )
                    TvFocusableIconButton(
                        icon = Icons.Default.SkipNext,
                        contentDescription = "Sonraki Kanal",
                        onClick = {
                            registerUserActivity()
                            switchToNextChannel()
                        }
                    )
                }
            }
        }

        // Sol Kanal Listesi Paneli
        if (isChannelDrawerOpen) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(320.dp)
                    .background(Color(0xF20D0D0D))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "IŞIK TV (${displayedChannels.size})",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeSource.id == "src_default") {
                            Text(
                                text = "Durum: $syncStatusBadge",
                                color = if (syncStatusBadge == "Güncel") Color(0xFF81C784) else Color(0xFFFFD54F),
                                fontSize = 10.sp
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TvFocusableIconButton(
                            icon = Icons.Default.Edit,
                            contentDescription = "Kanalları Düzenle",
                            tint = Color.LightGray,
                            size = 34.dp,
                            iconSize = 18.dp,
                            onClick = { activeDialog = "edit_channels" }
                        )
                        TvFocusableActionButton(
                            text = "+ M3U",
                            containerColor = Color(0xFF262626),
                            textColor = Color(0xFFFF5252),
                            onClick = {
                                newM3uTitle = ""
                                newM3uUrl = ""
                                newM3uPin = ""
                                activeDialog = "m3u_manager"
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sources.forEach { src ->
                        var srcFocused by remember { mutableStateOf(false) }
                        val isLocked = src.pin.isNotBlank() && !unlockedSourceIds.contains(src.id)
                        val isSelectedSrc = src.id == activeSource.id
                        Box(
                            modifier = Modifier
                                .background(
                                    color = when {
                                        srcFocused -> Color(0xFFE50914)
                                        isSelectedSrc -> Color(0xFFB71C1C)
                                        else -> Color(0xFF222222)
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .border(
                                    width = if (srcFocused) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .tvAndTouchClickable(
                                    onFocusChange = { srcFocused = it },
                                    onActivate = {
                                        registerUserActivity()
                                        if (isLocked) {
                                            pinEntryInput = ""
                                            pendingUnlockSource = src
                                        } else {
                                            activeSourceId = src.id
                                            showOnlyFavorites = false
                                            channelSearchQuery = ""
                                        }
                                    }
                                )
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
                                    fontWeight = if (isSelectedSrc || srcFocused) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                val favCount = remember(currentSourceChannels) { currentSourceChannels.count { it.isFavorite } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChipButton(
                        label = "Tümü (${currentSourceChannels.size})",
                        selected = !showOnlyFavorites,
                        onClick = {
                            registerUserActivity()
                            showOnlyFavorites = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChipButton(
                        label = "Favoriler ($favCount)",
                        selected = showOnlyFavorites,
                        onClick = {
                            registerUserActivity()
                            if (favCount == 0) {
                                Toast.makeText(context, "Önce kanal yanındaki yıldıza basıp favori ekleyin", Toast.LENGTH_SHORT).show()
                            } else {
                                showOnlyFavorites = true
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!isActiveSourceLocked) {
                    OutlinedTextField(
                        value = channelSearchQuery,
                        onValueChange = {
                            channelSearchQuery = it
                            registerUserActivity()
                        },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Kanal ara (en az 3 harf)...",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Ara",
                                tint = if (channelSearchQuery.trim().length >= 3) Color(0xFFE50914) else Color.Gray,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (channelSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { channelSearchQuery = "" },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Temizle",
                                        tint = Color.LightGray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFE50914),
                            unfocusedBorderColor = Color(0xFF333333),
                            focusedContainerColor = Color(0xFF1A1A1A),
                            unfocusedContainerColor = Color(0xFF161616)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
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
                        TvFocusableActionButton(
                            text = "PIN Girerek Aç",
                            containerColor = Color(0xFFE50914),
                            focusRequester = unlockButtonFocusRequester,
                            onClick = {
                                pinEntryInput = ""
                                pendingUnlockSource = activeSource
                            }
                        )
                    }
                } else if (displayedChannels.isEmpty() && channelSearchQuery.trim().length >= 3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A1A), RoundedCornerShape(8.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "'$channelSearchQuery' ile eşleşen kanal bulunamadı",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = channelListState,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(displayedChannels) { index, channel ->
                            var isFocused by remember { mutableStateOf(false) }
                            val isSelected = channel.id == activeChannelId
                            val itemFocusMod = if (index == selectedIndexInDisplayed) {
                                Modifier.focusRequester(activeChannelFocusRequester)
                            } else {
                                Modifier
                            }

                            Box(
                                modifier = itemFocusMod
                                    .fillMaxWidth()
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
                                    .tvAndTouchClickable(
                                        onFocusChange = { isFocused = it },
                                        onActivate = {
                                            registerUserActivity()
                                            if (activeChannelId == channel.id) {
                                                closeDrawerAndRestoreFocus()
                                                isControlsVisible = false
                                            } else {
                                                activeChannelId = channel.id
                                                channelOsdBannerText = "${index + 1}. ${channel.name}"
                                            }
                                        }
                                    )
                                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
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
                                            color = if (isFocused) Color.White else Color.Gray,
                                            fontSize = 10.sp
                                        )
                                    }
                                    TvFocusableIconButton(
                                        icon = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Favoriye Ekle",
                                        tint = if (channel.isFavorite) Color(0xFFFFD54F) else Color.Gray,
                                        size = 32.dp,
                                        iconSize = 18.dp,
                                        onClick = {
                                            registerUserActivity()
                                            toggleFavorite(channel.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // UYGULAMA İÇİ DOĞRUDAN İNDİRME VE KURULUM PENCERESİ
        if (showUpdatePopup && availableUpdateVersion != null) {
            AlertDialog(
                onDismissRequest = { if (!isDownloadingUpdate) showUpdatePopup = false },
                containerColor = Color(0xFF181818),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color(0xFFE50914))
                        Text("Yeni Güncelleme Var (${availableUpdateVersion})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("IŞIK TV'nin yeni sürümü yayınlandı. Uygulama içinden doğrudan indirip kurabilirsiniz:", color = Color.LightGray, fontSize = 13.sp)
                        Text(availableUpdateNotes, color = Color.White, fontSize = 12.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                        if (isDownloadingUpdate) {
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgressPct / 100f },
                                color = Color(0xFFE50914),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("İndiriliyor: %$downloadProgressPct", color = Color(0xFFFFD54F), fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    if (!isDownloadingUpdate) {
                        TvFocusableActionButton(
                            text = "Şimdi İndir ve Kur",
                            containerColor = Color(0xFFE50914),
                            onClick = {
                                val targetUrl = availableUpdateUrl
                                if (targetUrl != null) {
                                    isDownloadingUpdate = true
                                    downloadProgressPct = 0
                                    scope.launch {
                                        downloadAndInstallApk(
                                            context = context,
                                            apkUrl = targetUrl,
                                            onProgress = { pct -> downloadProgressPct = pct },
                                            onError = { errMsg ->
                                                isDownloadingUpdate = false
                                                Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                            }
                                        )
                                        isDownloadingUpdate = false
                                    }
                                }
                            }
                        )
                    }
                },
                dismissButton = {
                    if (!isDownloadingUpdate) {
                        TvFocusableActionButton(
                            text = "Daha Sonra",
                            containerColor = Color(0xFF2C2C2C),
                            onClick = { showUpdatePopup = false }
                        )
                    }
                }
            )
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
                    TvFocusableActionButton(
                        text = "Kilidi Aç",
                        containerColor = Color(0xFFE50914),
                        onClick = {
                            if (pinEntryInput == targetSrc.pin) {
                                unlockedSourceIds = unlockedSourceIds + targetSrc.id
                                activeSourceId = targetSrc.id
                                showOnlyFavorites = false
                                channelSearchQuery = ""
                                pendingUnlockSource = null
                                Toast.makeText(context, "Kilit açıldı", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Hatalı PIN!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                },
                dismissButton = {
                    TvFocusableActionButton(
                        text = "İptal",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { pendingUnlockSource = null }
                    )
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
                            placeholder = { Text("Liste Adı (Örn: Spor, Özel)", color = Color.Gray, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFE50914),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(m3uFirstItemFocusRequester)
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

                        TvFocusableActionButton(
                            text = "+ Hazır Açık Spor Listesini Doldur",
                            containerColor = Color(0xFF1B3B2B),
                            textColor = Color(0xFF81C784),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                newM3uTitle = "Açık Spor Kanalları"
                                newM3uUrl = "https://iptv-org.github.io/iptv/categories/sports.m3u"
                            }
                        )

                        TvFocusableActionButton(
                            text = "Listeyi İndir ve Kaydet",
                            containerColor = Color(0xFFE50914),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val t = newM3uTitle
                                val u = newM3uUrl
                                val p = newM3uPin
                                activeDialog = null
                                scope.launch { addNewM3uSource(t, u, p) }
                            }
                        )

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
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (src.url.isNotBlank()) {
                                        TvFocusableIconButton(
                                            icon = Icons.Default.Refresh,
                                            contentDescription = "Yenile",
                                            tint = Color(0xFF64B5F6),
                                            size = 30.dp,
                                            iconSize = 16.dp,
                                            onClick = { scope.launch { refreshM3uSource(src) } }
                                        )
                                    }
                                    if (src.id != "src_default") {
                                        TvFocusableIconButton(
                                            icon = Icons.Default.Delete,
                                            contentDescription = "Sil",
                                            tint = Color(0xFFFF5252),
                                            size = 30.dp,
                                            iconSize = 16.dp,
                                            onClick = {
                                                val updated = sources.filterNot { it.id == src.id }
                                                updateSources(updated)
                                                if (activeSourceId == src.id) {
                                                    activeSourceId = updated.first().id
                                                }
                                                if (startupSourceId == src.id) {
                                                    setStartupSource("src_default")
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TvFocusableActionButton(
                        text = "Kapat",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { activeDialog = null }
                    )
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
                        MenuRowButton(
                            title = "M3U Listeleri Ekle / Şifrele / Yönet",
                            focusRequester = menuFirstItemFocusRequester
                        ) {
                            newM3uTitle = ""
                            newM3uUrl = ""
                            newM3uPin = ""
                            activeDialog = "m3u_manager"
                        }
                        MenuRowButton("Aktif Kanal Listesini Düzenle (Sırala / Sil)") {
                            activeDialog = "edit_channels"
                        }
                        MenuRowButton(
                            title = if (recordingChannelName != null) "Yayın Kaydını Durdur ($recordingChannelName)" else "Aktif Yayını Kaydet (.${recordingFormat.ext.uppercase()})"
                        ) {
                            activeDialog = null
                            playingChannel?.let { toggleStreamDownload(it) }
                        }
                        MenuRowButton("Harici Oynatıcıda Aç (VLC / MX)") {
                            activeDialog = null
                            playingChannel?.let { openInExternalPlayer(it) }
                        }
                        MenuRowButton("Ayarlar (Kayıt Yeri/Formatı, 16:9 & Güncelleme)") {
                            activeDialog = "settings"
                        }
                        MenuRowButton("Değişiklik Geçmişi (Changelog)") {
                            activeDialog = "changelog"
                        }
                        MenuRowButton("Hakkında & Geliştirici Bilgileri") {
                            activeDialog = "about"
                        }
                        MenuRowButton("Uygulamadan Çıkış Yap", isDanger = true) {
                            exitApplication()
                        }
                    }
                },
                confirmButton = {
                    TvFocusableActionButton(
                        text = "Kapat",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { activeDialog = null }
                    )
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
                        TvFocusableActionButton(
                            text = "Türksat Sırala",
                            containerColor = Color(0xFF1B2B3B),
                            textColor = Color(0xFF64B5F6),
                            focusRequester = editFirstItemFocusRequester,
                            onClick = {
                                val sorted = sortByTurksat(editableList)
                                updateActiveSourceChannels(sorted)
                                Toast.makeText(context, "Türksat sırasına göre dizildi", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                },
                text = {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(320.dp)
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
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TvFocusableIconButton(
                                        icon = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Yukarı",
                                        size = 30.dp,
                                        iconSize = 18.dp,
                                        onClick = {
                                            if (idx > 0) {
                                                val mutable = editableList.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx - 1, item)
                                                updateActiveSourceChannels(mutable)
                                            }
                                        }
                                    )
                                    TvFocusableIconButton(
                                        icon = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Aşağı",
                                        size = 30.dp,
                                        iconSize = 18.dp,
                                        onClick = {
                                            if (idx < editableList.lastIndex) {
                                                val mutable = editableList.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx + 1, item)
                                                updateActiveSourceChannels(mutable)
                                            }
                                        }
                                    )
                                    TvFocusableIconButton(
                                        icon = Icons.Default.Edit,
                                        contentDescription = "Ad Değiştir",
                                        tint = Color(0xFFFFD54F),
                                        size = 30.dp,
                                        iconSize = 16.dp,
                                        onClick = {
                                            editingChannel = ch
                                            editingNameInput = ch.name
                                        }
                                    )
                                    TvFocusableIconButton(
                                        icon = Icons.Default.Delete,
                                        contentDescription = "Sil",
                                        tint = Color(0xFFFF5252),
                                        size = 30.dp,
                                        iconSize = 16.dp,
                                        onClick = {
                                            if (editableList.size > 1) {
                                                val mutable = editableList.toMutableList()
                                                mutable.removeAt(idx)
                                                updateActiveSourceChannels(mutable)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TvFocusableActionButton(
                        text = "Tamam",
                        containerColor = Color(0xFFE50914),
                        onClick = { activeDialog = "menu" }
                    )
                },
                dismissButton = {
                    if (activeSource.id == "src_default") {
                        TvFocusableActionButton(
                            text = "Canlı Yenile",
                            containerColor = Color(0xFF1B3B2B),
                            textColor = Color(0xFF81C784),
                            onClick = { scope.launch { syncDefaultTurkeySource(silent = false) } }
                        )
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
                    TvFocusableActionButton(
                        text = "Kaydet",
                        containerColor = Color(0xFFE50914),
                        onClick = {
                            val target = editingChannel
                            if (target != null && editingNameInput.isNotBlank()) {
                                val updated = activeSource.channels.map {
                                    if (it.id == target.id) it.copy(name = editingNameInput.trim()) else it
                                }
                                updateActiveSourceChannels(updated)
                            }
                            editingChannel = null
                        }
                    )
                },
                dismissButton = {
                    TvFocusableActionButton(
                        text = "İptal",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { editingChannel = null }
                    )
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
                    TvFocusableActionButton(
                        text = "Evet, Çıkış Yap",
                        containerColor = Color(0xFFE50914),
                        focusRequester = exitConfirmFocusRequester,
                        onClick = { exitApplication() }
                    )
                },
                dismissButton = {
                    TvFocusableActionButton(
                        text = "İptal",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { activeDialog = null }
                    )
                }
            )
        }

        // AYARLAR SAYFASI
        if (activeDialog == "settings") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("Ayarlar", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .height(400.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text("Yayın Kayıt Ayarları:", color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RecordingFormat.entries.forEachIndexed { idx, fmt ->
                                var fmtFocused by remember { mutableStateOf(false) }
                                val isSelFmt = fmt == recordingFormat
                                val itemMod = if (idx == 0) Modifier.focusRequester(settingsFirstItemFocusRequester) else Modifier
                                Row(
                                    modifier = itemMod
                                        .fillMaxWidth()
                                        .background(
                                            color = when {
                                                fmtFocused -> Color(0xFFE50914)
                                                isSelFmt -> Color(0xFF3A1518)
                                                else -> Color(0xFF242424)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = if (fmtFocused) 2.dp else if (isSelFmt) 1.dp else 0.dp,
                                            color = if (fmtFocused) Color.White else Color(0xFFE50914),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .tvAndTouchClickable(
                                            onFocusChange = { fmtFocused = it },
                                            onActivate = { setRecordingFormat(fmt) }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(fmt.label, color = Color.White, fontSize = 12.sp)
                                    if (isSelFmt) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Seçili", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Text("Kayıt Konumu (Klasör):", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RecordingLocationPreset.entries.forEach { preset ->
                                var locFocused by remember { mutableStateOf(false) }
                                val isSelLoc = preset == recordingLocationPreset
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            color = when {
                                                locFocused -> Color(0xFFE50914)
                                                isSelLoc -> Color(0xFF3A1518)
                                                else -> Color(0xFF242424)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = if (locFocused) 2.dp else if (isSelLoc) 1.dp else 0.dp,
                                            color = if (locFocused) Color.White else Color(0xFFE50914),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .tvAndTouchClickable(
                                            onFocusChange = { locFocused = it },
                                            onActivate = { setRecordingLocationPreset(preset) }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.label, color = Color.White, fontSize = 12.sp)
                                        if (preset == RecordingLocationPreset.CUSTOM && customRecordingUriStr.isNotBlank()) {
                                            Text(
                                                text = Uri.decode(customRecordingUriStr).substringAfterLast("/"),
                                                color = Color(0xFF81C784),
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isSelLoc) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Seçili", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = Color.DarkGray)

                        Text("Ekran Formatı (En-Boy Oranı):", color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VideoAspectMode.entries.forEach { mode ->
                                var modeFocused by remember { mutableStateOf(false) }
                                val isSelectedMode = mode == aspectMode
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            color = when {
                                                modeFocused -> Color(0xFFE50914)
                                                isSelectedMode -> Color(0xFF3A1518)
                                                else -> Color(0xFF242424)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = if (modeFocused) 2.dp else if (isSelectedMode) 1.dp else 0.dp,
                                            color = if (modeFocused) Color.White else Color(0xFFE50914),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .tvAndTouchClickable(
                                            onFocusChange = { modeFocused = it },
                                            onActivate = { setVideoAspectMode(mode, showToast = true) }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(mode.label, color = Color.White, fontSize = 12.sp)
                                    if (isSelectedMode) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Seçili", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = Color.DarkGray)

                        Text("Dokunmatik Kaydırma Kontrolleri:", color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        var touchRowFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (touchRowFocused) Color(0xFFE50914) else Color(0xFF242424), RoundedCornerShape(8.dp))
                                .border(
                                    width = if (touchRowFocused) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .tvAndTouchClickable(
                                    onFocusChange = { touchRowFocused = it },
                                    onActivate = { toggleTouchGestures(!isTouchGesturesEnabled) }
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ses, Parlaklık & Sağa/Sola Kanal Geçişi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isTouchGesturesEnabled) "Aktif (Dikey: Parlaklık/Ses, Yatay: Kanal)" else "Kilitli (Yanlış dokunmalar engellendi)",
                                    color = if (isTouchGesturesEnabled) Color(0xFF81C784) else Color(0xFFFF8A80),
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = isTouchGesturesEnabled,
                                onCheckedChange = { toggleTouchGestures(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFFE50914)
                                )
                            )
                        }

                        HorizontalDivider(color = Color.DarkGray)

                        Text("Açılışta Varsayılan Liste:", color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            sources.forEach { src ->
                                var itemFocused by remember { mutableStateOf(false) }
                                val isSelectedStartup = src.id == startupSourceId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            color = when {
                                                itemFocused -> Color(0xFFE50914)
                                                isSelectedStartup -> Color(0xFF3A1518)
                                                else -> Color(0xFF242424)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = if (itemFocused) 2.dp else if (isSelectedStartup) 1.dp else 0.dp,
                                            color = if (itemFocused) Color.White else Color(0xFFE50914),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .tvAndTouchClickable(
                                            onFocusChange = { itemFocused = it },
                                            onActivate = {
                                                setStartupSource(src.id)
                                                Toast.makeText(context, "Açılış listesi: ${src.title}", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(src.title, color = Color.White, fontSize = 12.sp)
                                    if (isSelectedStartup) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Seçili", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = Color.DarkGray)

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

                        Text("Uygulama Güncelleme (GitHub):", color = Color.LightGray, fontSize = 13.sp)
                        Text(updateStatus, color = Color.White, fontSize = 12.sp)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvFocusableActionButton(
                                text = "Güncellemeleri Denetle",
                                containerColor = Color(0xFF2C2C2C),
                                onClick = { scope.launch { checkGitHubUpdate(showPopupIfNew = true) } }
                            )
                            if (latestReleaseUrl != null) {
                                TvFocusableActionButton(
                                    text = "İndir ve Kur",
                                    containerColor = Color(0xFFE50914),
                                    onClick = { showUpdatePopup = true }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TvFocusableActionButton(
                        text = "Geri",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { activeDialog = "menu" }
                    )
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF242424), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0xFFE50914), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Mehmet IŞIK",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Telegram: t.me/incesu571",
                                color = Color(0xFF64B5F6),
                                fontSize = 13.sp
                            )
                            Text(
                                text = "E-posta: incesu571@gmail.com",
                                color = Color(0xFFFFD54F),
                                fontSize = 13.sp
                            )
                        }

                        HorizontalDivider(color = Color.DarkGray)

                        Text("IŞIK TV", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Versiyon: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            color = Color(0xFFE50914),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Android telefonlar ve Google TV / Android TV Box cihazları için geliştirilmiş reklamsız, tam kumanda uyumlu canlı yayın oynatıcısı.",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                        Text("Altyapı: Media3 ExoPlayer & Jetpack Compose", color = Color.Gray, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TvFocusableActionButton(
                        text = "Geri",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { activeDialog = "menu" }
                    )
                }
            )
        }

        // TÜM SÜRÜM GEÇMİŞİ (v1.0 -> v2.2)
        if (activeDialog == "changelog") {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF181818),
                title = { Text("Değişiklik Geçmişi (v1.0 - v2.2)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .height(340.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        ChangelogEntry(
                            version = "v2.2 (Güncel)",
                            isCurrent = true,
                            notes = "• TV Box kumandasının OK (DPAD_CENTER / ENTER) tuşuyla menü seçeneklerinin ve kanal listesinin seçilmeme sorunu çözüldü\n" +
                                    "• Açılan kontrol çubuğu ve kanal listesi 6 saniye işlem görmezse otomatik kapanıp tam ekran yayına döner\n" +
                                    "• Uygulama arka plana atıldığında (Home tuşu) ses ve yayın otomatik durdurulur"
                        )
                        ChangelogEntry(
                            version = "v2.1",
                            notes = "• Tam anlık canlı noktadan kayıt, evrensel .mp4 dönüştürücü, Ayarlar > Kayıt Yeri/Formatı ve sağa/sola kaydırarak kanal değiştirme"
                        )
                        ChangelogEntry(
                            version = "v2.0",
                            notes = "• Ses/parlaklık bildirimi otomatik gizleme, ekran formatları (16:9 / 4:3) ve 3 harf canlı kanal arama eklendi"
                        )
                        ChangelogEntry(
                            version = "v1.9",
                            notes = "• Mobil cihazlar için 'Kaydırarak Ses & Parlaklık' açma/kapama kilidi ve uygulama içi doğrudan APK indirici eklendi"
                        )
                        ChangelogEntry(
                            version = "v1.8",
                            notes = "• Sağ üst köşeye minimal bağlantı hızı durum noktası (Yeşil/Sarı/Kırmızı), Show TV hızlı açılış tamponu ve geliştirici bilgileri eklendi"
                        )
                        ChangelogEntry(
                            version = "v1.7",
                            notes = "• Google TV kumandası sol yön tuşu ve TV rehber tuşuyla kanal listesi açıldığında odağın doğrudan aktif kanala geçmesi sağlandı"
                        )
                        ChangelogEntry(
                            version = "v1.6",
                            notes = "• TV Box D-Pad kumanda odak düzeltmesi: Üst/alt kontrol barı ve tüm menü butonlarına kumandayla erişim"
                        )
                        ChangelogEntry(
                            version = "v1.5",
                            notes = "• Hem CH+/CH- hem de tam ekranda Yukarı/Aşağı ok ile kanal değiştirme, 0-9 rakam tuşlarıyla kanal numarası girme ve OSD kanal kutusu"
                        )
                        ChangelogEntry(
                            version = "v1.4",
                            notes = "• Kendi kendini güncelleyen 'Türkiye (Güncel)' varsayılan listesi, çift kademeli yedekleme, açılış listesi tercihi ve otomatik yeni sürüm uyarısı"
                        )
                        ChangelogEntry(
                            version = "v1.3",
                            notes = "• Çoklu M3U listesi yöneticisi, 4 haneli PIN şifre koruması ve Türksat standart kanal sıralaması"
                        )
                        ChangelogEntry(
                            version = "v1.2",
                            notes = "• Favori kanallar sekmesi, kanal adı düzenleme, manuel kanal sıralama, harici oynatıcı (VLC/MX) ve çıkış onayı"
                        )
                        ChangelogEntry(
                            version = "v1.1",
                            notes = "• Dokunmatik ekran sol taraftan parlaklık, sağ taraftan pürüzsüz ses ayarı ve ekran yönü (Oto/Yatay/Dikey) kilidi"
                        )
                        ChangelogEntry(
                            version = "v1.0",
                            notes = "• IŞIK TV ilk sürüm: Media3 ExoPlayer altyapısı ile reklamsız canlı yayın oynatma ve temel Türksat ulusal kanal listesi"
                        )
                    }
                },
                confirmButton = {
                    TvFocusableActionButton(
                        text = "Geri",
                        containerColor = Color(0xFF2C2C2C),
                        onClick = { activeDialog = "menu" }
                    )
                }
            )
        }
    }
}

@Composable
fun ChangelogEntry(version: String, notes: String, isCurrent: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCurrent) Color(0xFF261618) else Color(0xFF202020), RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = version,
            color = if (isCurrent) Color(0xFFE50914) else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = notes,
            color = if (isCurrent) Color.LightGray else Color.Gray,
            fontSize = 12.sp
        )
    }
}

@Composable
fun OrientationChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .background(
                color = when {
                    focused -> Color(0xFFE50914)
                    selected -> Color(0xFFB71C1C)
                    else -> Color(0xFF2C2C2C)
                },
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = Color.White,
                shape = RoundedCornerShape(8.dp)
            )
            .tvAndTouchClickable(
                onFocusChange = { focused = it },
                onActivate = onClick
            )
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
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .background(
                color = when {
                    focused -> Color(0xFFE50914)
                    selected -> Color(0xFFB71C1C)
                    else -> Color(0xFF242424)
                },
                shape = RoundedCornerShape(6.dp)
            )
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = Color.White,
                shape = RoundedCornerShape(6.dp)
            )
            .tvAndTouchClickable(
                onFocusChange = { focused = it },
                onActivate = onClick
            )
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
fun MenuRowButton(
    title: String,
    isDanger: Boolean = false,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val baseMod = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    Box(
        modifier = baseMod
            .fillMaxWidth()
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
            .tvAndTouchClickable(
                onFocusChange = { focused = it },
                onActivate = onClick
            )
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
