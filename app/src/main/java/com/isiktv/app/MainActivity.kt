package com.isiktv.app

import android.content.Context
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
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
import java.net.URL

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
    TvChannel("TRT 1", "https://tv-trt1.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Haber", "https://tv-trthaber.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Spor", "https://tv-trtspor1.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Spor Yıldız", "https://tv-trtspor2.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Belgesel", "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Çocuk", "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Müzik", "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Türk", "https://tv-trtturk.medya.trt.com.tr/master.m3u8"),
    TvChannel("TRT Avaz", "https://tv-trtavaz.medya.trt.com.tr/master.m3u8")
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
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("isik_tv_prefs", Context.MODE_PRIVATE) }

    var savedM3uUrl by remember { mutableStateOf(prefs.getString("m3u_url", "") ?: "") }
    var channels by remember { mutableStateOf(getDefaultChannels()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var isMenuVisible by remember { mutableStateOf(true) }
    var showM3uDialog by remember { mutableStateOf(false) }
    var inputUrl by remember { mutableStateOf(savedM3uUrl) }
    var isLoading by remember { mutableStateOf(false) }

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
                Toast.makeText(context, "M3U içinde geçerli kanal bulunamadı", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            if (showToast) {
                Toast.makeText(context, "Liste yüklenemedi: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        } finally {
            isLoading = false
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
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    // TV Kumandası Geri Tuşu: Menü kapalıysa açar, açıksa kapatır
    BackHandler(enabled = true) {
        if (showM3uDialog) {
            showM3uDialog = false
        } else {
            isMenuVisible = !isMenuVisible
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
                            if (isMenuVisible) {
                                isMenuVisible = false
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (!isMenuVisible) {
                                isMenuVisible = true
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_CHANNEL_UP -> {
                            if (channels.isNotEmpty()) {
                                selectedIndex = (selectedIndex + 1) % channels.size
                            }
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
            .clickable { isMenuVisible = !isMenuVisible }
    ) {
        // Tam Ekran Video Oynatıcı
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Sol Kanal Paneli
        if (isMenuVisible) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(310.dp)
                    .background(Color(0xE60D0D0D))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "IŞIK TV",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    var btnFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .onFocusChanged { btnFocused = it.isFocused }
                            .focusable()
                            .background(
                                color = if (btnFocused) Color(0xFFE50914) else Color(0xFF262626),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .border(
                                width = if (btnFocused) 2.dp else 0.dp,
                                color = Color.White,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                inputUrl = savedM3uUrl
                                showM3uDialog = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "+ M3U Ekle",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (isLoading) {
                    Text(
                        text = "M3U listesi yükleniyor...",
                        color = Color(0xFFAAAAAA),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                        else -> Color(0xFF1A1A1A)
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .border(
                                    width = if (isFocused) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    selectedIndex = index
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "${index + 1}. ${channel.name}",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // M3U URL Ekleme Penceresi
        if (showM3uDialog) {
            AlertDialog(
                onDismissRequest = { showM3uDialog = false },
                containerColor = Color(0xFF1C1C1C),
                title = {
                    Text("M3U / M3U8 Oynatma Listesi", color = Color.White)
                },
                text = {
                    Column {
                        Text(
                            text = "M3U linkini yapıştırın (Boş bırakıp Kaydet derseniz varsayılan TRT listesine döner):",
                            color = Color(0xFFCCCCCC),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        OutlinedTextField(
                            value = inputUrl,
                            onValueChange = { inputUrl = it },
                            singleLine = true,
                            placeholder = { Text("https://.../liste.m3u", color = Color.Gray) },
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
                    TextButton(
                        onClick = {
                            showM3uDialog = false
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
                    TextButton(onClick = { showM3uDialog = false }) {
                        Text("İptal", color = Color.LightGray)
                    }
                }
            )
        }
    }
}
