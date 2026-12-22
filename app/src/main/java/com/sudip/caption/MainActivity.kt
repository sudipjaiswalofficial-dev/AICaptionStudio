package com.sudip.caption

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContent { MaterialTheme(darkColorScheme()) { Surface(Modifier.fillMaxSize()) { Root() } } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(initial: Uri?) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { ExoPlayer.Builder(c).build() }
    var uri by remember { mutableStateOf<Uri?>(null) }
    var caps by remember { mutableStateOf(listOf<Cap>()) }
    var lang by remember { mutableStateOf("auto") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(0L) }
    var ratio by remember { mutableStateOf(1f) }
    var x by remember { mutableStateOf(0f) }
    var y by remember { mutableStateOf(0.3f) }
    var size by remember { mutableStateOf(24f) }
    var color by remember { mutableStateOf(Color.White) }
    var box by remember { mutableStateOf(IntSize(1, 1)) }

    DisposableEffect(Unit) {
        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(v: VideoSize) {
                if (v.height > 0) ratio = v.width * v.pixelWidthHeightRatio / v.height
            }
        })
        onDispose { player.release() }
    }
    LaunchedEffect(Unit) { while (true) { now = player.currentPosition; delay(100) } }

    LaunchedEffect(initial) { initial?.let { uri = it; player.setMediaItem(MediaItem.fromUri(it)); player.prepare() } }

    val pick = rememberLauncherForActivityResult(OpenDocument()) {
        if (it != null) {
            uri = it; caps = emptyList(); status = ""
            player.setMediaItem(MediaItem.fromUri(it)); player.prepare()
        }
    }
    val save = rememberLauncherForActivityResult(CreateDocument("application/x-subrip")) { dest ->
        if (dest != null) {
            fun t(ms: Long) = "%02d:%02d:%02d,%03d".format(ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms % 1000)
            val srt = caps.mapIndexed { i, s -> "${i + 1}\n${t(s.start)} --> ${t(s.end)}\n${s.text}\n" }.joinToString("\n")
            c.contentResolver.openOutputStream(dest)?.use { it.write(srt.toByteArray()) }
        }
    }
    val index = caps.indexOfFirst { now >= it.start && now < it.end }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("AI Caption Studio", style = MaterialTheme.typography.headlineSmall)
        Button({ pick.launch(arrayOf("video/*")) }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Upload Video") }
        if (uri != null) {
            Box(Modifier.fillMaxWidth().aspectRatio(ratio).onSizeChanged { box = it }, Alignment.Center) {
                AndroidView({ PlayerView(it).apply { this.player = player } }, Modifier.fillMaxSize())
                if (index >= 0) Text(caps[index].text,
                    Modifier.offset { IntOffset((x * box.width).toInt(), (y * box.height).toInt()) }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                // pan is local to the text, which is not scaled or rotated
                                x = (x + pan.x / box.width).coerceIn(-0.45f, 0.45f)
                                y = (y + pan.y / box.height).coerceIn(-0.45f, 0.45f)
                                size = (size * zoom).coerceIn(12f, 64f)
                            }
                        }.background(Color.Black.copy(alpha = 0.55f)).padding(8.dp),
                    style = TextStyle(color = color, fontSize = size.sp, lineHeight = (size * 1.3f).sp))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                listOf("auto" to "Auto", "hi" to "हिंदी", "en" to "English", "ne" to "नेपाली", "zh" to "中文",
                    "fr" to "Français", "es" to "Español", "de" to "Deutsch").forEach { (code, name) ->
                    FilterChip(lang == code, { lang = code }, { Text(name) })
                }
            }
            Button({
                busy = true; status = "Captions ban rahe hain… app band na karein"; player.pause()
                scope.launch {
                    try {
                        caps = withContext(Dispatchers.Default) { transcribe(c, uri!!, lang) }
                        status = "${caps.size} captions"
                    } catch (e: Throwable) { status = "Error: ${e.message}" }
                    busy = false
                }
            }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Generate Captions") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(status)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Color.White, Color.Yellow, Color.Green, Color.Cyan, Color.Red).forEach {
                    Box(Modifier.size(36.dp).background(it).clickable { color = it })
                }
            }
            if (index >= 0) OutlinedTextField(caps[index].text,
                { v -> caps = caps.toMutableList().also { it[index] = it[index].copy(text = v) } },
                Modifier.fillMaxWidth(), label = { Text("Caption edit karein") })
            if (caps.isNotEmpty()) Button({ save.launch("captions.srt") }) { Text("Save SRT") }
        }
    }
}
