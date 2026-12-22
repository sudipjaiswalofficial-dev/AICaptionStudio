package com.sudip.caption

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

private val Purple = Color(0xFF7B2FFF)
private val Muted = Color(0xFFB9AEE0)
private val Cyan = Color(0xFF00C2FF)
private val Pink = Color(0xFFFF2D78)

@Composable
fun Root() {
    var screen by remember { mutableStateOf("splash") }
    var video by remember { mutableStateOf<Uri?>(null) }
    fun open(u: Uri) { video = u; screen = "editor" }
    when (screen) {
        "splash" -> Splash { screen = "home" }
        "home" -> Home(::open)
        else -> { BackHandler { screen = "home" }; App(video) }
    }
}

@Composable
private fun Backdrop(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0620))) {
        Image(painterResource(R.drawable.bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        content()
    }
}

@Composable
private fun Brand(logo: Dp) {
    Image(painterResource(R.drawable.logo), null, Modifier.size(logo))
    Text("AI Caption\nStudio", color = Color.White, fontSize = 38.sp, lineHeight = 41.sp,
        fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    Box(Modifier.padding(vertical = 10.dp).size(110.dp, 4.dp).background(Brush.horizontalGradient(listOf(Pink, Cyan))))
    Text("Auto Captions  •  Stunning Templates", color = Color.White, fontSize = 14.sp)
    Text("Make Your Videos Viral!", color = Muted, fontSize = 14.sp)
}

@Composable
private fun Splash(done: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(1800, easing = LinearEasing)); done() }
    Backdrop {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Brand(220.dp)
            Box(Modifier.padding(top = 48.dp).size(190.dp, 8.dp).clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(p.value)
                    .background(Brush.horizontalGradient(listOf(Purple, Cyan))))
            }
            Text("Loading...", Modifier.padding(top = 10.dp), color = Muted, fontSize = 12.sp)
        }
        Text("Made by Sudip Kumar Chaudhary",
            Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp), color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Home(open: (Uri) -> Unit) {
    val c = LocalContext.current
    fun say(s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()
    val later = { say("Ye screen agle stage me aayegi") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(open) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        it.data?.data?.let(open)
    }
    Backdrop {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Brand(120.dp) }
                Wide("Upload Video", R.drawable.home_upload, listOf(Purple, Color(0xFF2D8CFF), Cyan)) {
                    pick.launch(arrayOf("video/*"))
                }
                Wide("Record Video", R.drawable.home_record_camera, listOf(Pink, Color(0xFFFF6B35))) {
                    try { camera.launch(Intent(MediaStore.ACTION_VIDEO_CAPTURE)) }
                    catch (e: Exception) { say("Camera app nahi mila") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("Caption\nTemplates", R.drawable.home_templates_star, listOf(Color(0xFFFF8A00), Color(0xFFFF6B35)), later)
                    Tile("Recent\nProjects", R.drawable.home_recent_projects_folder, listOf(Color(0xFF2D8CFF), Purple), later)
                    Tile("Export\nVideo", R.drawable.home_export_share, listOf(Color(0xFF00A896), Cyan), later)
                }
                Text("Made by Sudip Kumar Chaudhary", color = Muted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF120A2A)).padding(vertical = 10.dp)) {
                listOf("Home" to R.drawable.nav_home, "Projects" to R.drawable.nav_projects,
                    "Templates" to R.drawable.nav_templates, "Settings" to R.drawable.nav_settings)
                    .forEachIndexed { i, (name, icon) ->
                        val tint = if (i == 0) Purple else Muted
                        Column(Modifier.weight(1f).clickable { if (i != 0) later() },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(icon), null, Modifier.size(26.dp), colorFilter = ColorFilter.tint(tint))
                            Text(name, color = tint, fontSize = 12.sp)
                        }
                    }
            }
        }
    }
}

@Composable
private fun Wide(text: String, icon: Int, colors: List<Color>, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(18.dp))
        .background(Brush.horizontalGradient(colors)).clickable(onClick = onClick),
        Arrangement.Center, Alignment.CenterVertically) {
        Image(painterResource(icon), null, Modifier.size(30.dp))
        Text(text, Modifier.padding(start = 12.dp), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RowScope.Tile(text: String, icon: Int, colors: List<Color>, onClick: () -> Unit) {
    Column(Modifier.weight(1f).height(120.dp).clip(RoundedCornerShape(18.dp))
        .background(Brush.linearGradient(colors)).clickable(onClick = onClick),
        Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(icon), null, Modifier.size(34.dp))
        Text(text, Modifier.padding(top = 8.dp), color = Color.White, fontSize = 14.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}
