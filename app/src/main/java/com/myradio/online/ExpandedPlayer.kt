package com.myradio.online

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ExpandedPlayer(station: Station, playing: Boolean, metadata: String, favorite: Boolean, ready: Boolean,
                   highlightClock: Boolean, close: () -> Unit, toggle: () -> Unit, star: () -> Unit) {
    val context = LocalContext.current
    var timerMenu by remember { mutableStateOf(false) }
    val deadline by SleepTimer.deadline.collectAsState()
    val clock by produceState(initialValue = "") {
        val format = SimpleDateFormat("h:mm a", Locale.forLanguageTag("es-NI"))
        while (true) {
            val now = System.currentTimeMillis()
            format.timeZone = java.util.TimeZone.getDefault()
            value = format.format(Date(now))
            delay(60_000L - now % 60_000L)
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF202128))) {
        val backdrop = remember(station.artworkUri) { ImageRequest.Builder(context).data(station.artworkUri).size(10, 10).build() }
        AsyncImage(backdrop, null, Modifier.fillMaxSize().blur(48.dp), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .45f),
            Color(0xFF151722).copy(alpha = .66f), Color(0xFF181825).copy(alpha = .78f)))))
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val width = maxWidth
            val height = maxHeight.coerceAtLeast(575.dp)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(height).padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = close) { Icon(Icons.Rounded.Close, "Minimizar", Modifier.size(30.dp)) }
                if (highlightClock) {
                    Text(clock, fontSize = 48.sp, maxLines = 1, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, color = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Logo(station, Modifier.size(minOf(width * .57f, height * .30f, 320.dp))
                    .shadow(15.dp, RoundedCornerShape(10.dp)))
                Spacer(Modifier.weight(.75f))
                Text(metadata.ifBlank { "—" }, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, fontSize = 17.sp)
                Spacer(Modifier.weight(.65f))
                Text(station.name, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(station.subtitle, textAlign = TextAlign.Center, fontSize = 16.sp)
                Spacer(Modifier.weight(.75f))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Spacer(Modifier.width(48.dp))
                        Box {
                            IconButton(onClick = { timerMenu = true }) {
                                Icon(Icons.Rounded.NotificationsNone, "Temporizador de apagado", Modifier.size(30.dp),
                                    tint = if (deadline > 0) Color(0xFFFFD54F) else Color.White)
                            }
                            DropdownMenu(timerMenu, onDismissRequest = { timerMenu = false }) {
                                listOf(0, 15, 30, 45, 60, 90).forEach { minutes ->
                                    DropdownMenuItem(text = { Text(if (minutes == 0) "Desactivar temporizador" else "$minutes minutos") },
                                        onClick = { SleepTimer.setMinutes(minutes); timerMenu = false })
                                }
                            }
                        }
                        RingButton(playing, ready, toggle)
                        StarButton(favorite, star)
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "${station.name}\n${station.streamUrl}")
                            context.startActivity(Intent.createChooser(send, "Compartir emisora"))
                        }) { Icon(Icons.Rounded.Share, "Compartir emisora") }
                    }
                }
                Spacer(Modifier.weight(.55f))
                VolumeSlider()
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun RingButton(playing: Boolean, ready: Boolean, toggle: () -> Unit) {
    val angle = if (playing) {
        val animation = rememberInfiniteTransition(label = "Ondas")
        animation.animateFloat(0f, 360f, infiniteRepeatable(tween(4800, easing = LinearEasing)), label = "Giro").value
    } else 0f
    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            for (ring in 0..2) {
                val inset = ring * 5.dp.toPx() + 2.dp.toPx()
                val bounds = Size(size.width - inset * 2, size.height - inset * 2)
                for (arc in 0..2) drawArc(Color.White, arc * 120f + ring * 27f + angle, 91f, false,
                    Offset(inset, inset), bounds, style = Stroke(1.5.dp.toPx()))
            }
        }
        IconButton(onClick = toggle, enabled = ready) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (playing) "Pausar" else "Reproducir", Modifier.size(33.dp))
        }
    }
}

@Composable
private fun VolumeSlider() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val stream = AudioManager.STREAM_MUSIC
    val maximum = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(stream).toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var previousVolume by remember { mutableIntStateOf(0) }
    val muted = volume.roundToInt() == 0
    fun applyVolume(level: Int) {
        val step = level.coerceIn(0, maximum)
        audio.setStreamVolume(stream, step, 0)
        volume = step.toFloat()
    }
    fun unmute() = applyVolume(if (previousVolume > 0) previousVolume else (maximum / 2).coerceAtLeast(1))
    fun toggleMute() {
        if (muted) unmute() else { previousVolume = volume.roundToInt(); applyVolume(0) }
    }
    LaunchedEffect(dragging) {
        while (!dragging) { volume = audio.getStreamVolume(stream).toFloat(); delay(350) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = ::toggleMute, enabled = !audio.isVolumeFixed) {
            Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeMute,
                if (muted) "Activar sonido" else "Silenciar", tint = if (muted) Color(0xFFFFD54F) else Color.White)
        }
        Slider(value = volume.coerceIn(0f, maximum.toFloat()), onValueChange = {
            dragging = true
            volume = it
            val step = it.roundToInt()
            if (step > 0) previousVolume = step
            if (audio.getStreamVolume(stream) != step) audio.setStreamVolume(stream, step, 0)
        }, onValueChangeFinished = { dragging = false }, valueRange = 0f..maximum.toFloat(),
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp), enabled = !audio.isVolumeFixed,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = .28f)))
        IconButton(onClick = { if (muted) unmute() }, enabled = !audio.isVolumeFixed) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Restaurar volumen")
        }
    }
}
