package com.myradio.online

import android.content.ComponentName
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {
    private lateinit var stations: List<Station>
    private lateinit var settings: AppSettings
    private var alarmPending = false
    private var controller by mutableStateOf<MediaController?>(null)
    private var connection: ListenableFuture<MediaController>? = null
    private var current by mutableIntStateOf(0)
    private var playing by mutableStateOf(false)
    private var metadata by mutableStateOf("")
    private var failure by mutableStateOf<String?>(null)
    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = readPlayer(player)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        volumeControlStream = AudioManager.STREAM_MUSIC
        stations = loadStations(this)
        LogoRepository.start(this, stations)
        settings = AppSettings(this)
        val prefs = getSharedPreferences("radio", MODE_PRIVATE)
        current = stations.indexOfFirst { it.id == prefs.getString("station", "") }.coerceAtLeast(0)
        handleIntent(intent)
        setContent {
            val dark = when (settings.theme) {
                THEME_DAY -> false
                THEME_AUTO -> isSystemInDarkTheme()
                else -> true
            }
            val palette = if (dark) NightPalette else DayPalette
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            DisposableEffect(settings.clockMode) {
                if (settings.clockMode) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            val scheme = if (dark) darkColorScheme(primary = Blue, background = palette.background,
                surface = palette.panel, onSurface = palette.text, onBackground = palette.text)
            else lightColorScheme(primary = Blue, background = palette.background,
                surface = palette.panel, onSurface = palette.text, onBackground = palette.text)
            CompositionLocalProvider(LocalPalette provides palette) {
            MaterialTheme(colorScheme = scheme) {
                var favorites by remember {
                    mutableStateOf(prefs.getStringSet("favorites", emptySet()).orEmpty().toSet())
                }
                Surface(color = palette.background, contentColor = palette.text) {
                    RadioScreen(stations, stations[current], playing, metadata, controller != null, favorites, settings,
                        onFavorite = { id ->
                            favorites = if (id in favorites) favorites - id else favorites + id
                            prefs.edit().putStringSet("favorites", favorites).apply()
                        },
                        onStation = { play(it) },
                        onToggle = { if (playing) controller?.pause() else play(stations[current]) },
                        onStartTimer = { minutes -> startTimer(minutes) })
                }
                failure?.let { message ->
                    AlertDialog(onDismissRequest = { failure = null }, title = { Text("Reproducción") },
                        text = { Text(message) }, confirmButton = {
                            TextButton(onClick = { failure = null; if (controller == null) connect() else play(stations[current]) }) {
                                Text("Reintentar")
                            }
                        }, dismissButton = { TextButton(onClick = { failure = null }) { Text("Cerrar") } })
                }
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** Si la app se abrió por la alarma, enciende la pantalla y reproduce la emisora elegida. */
    private fun handleIntent(intent: Intent?) {
        val received = intent ?: return
        if (!received.getBooleanExtra(Alarms.EXTRA, false)) return
        received.removeExtra(Alarms.EXTRA)
        alarmPending = true
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        settings.onAlarmFired()
        playAlarm()
    }

    private fun playAlarm() {
        if (!alarmPending || controller == null) return
        alarmPending = false
        play(stations.firstOrNull { it.id == settings.alarmStation } ?: stations[current])
    }

    private fun startTimer(minutes: Int) {
        play(stations.firstOrNull { it.id == settings.timerStation } ?: stations[current])
        SleepTimer.setMinutes(minutes)
    }

    private fun play(station: Station) {
        val player = controller ?: return
        if (player.currentMediaItem?.mediaId != station.id) player.setMediaItem(station.mediaItem())
        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) player.prepare()
        player.play()
    }

    private fun readPlayer(player: Player) {
        val index = stations.indexOfFirst { it.id == player.currentMediaItem?.mediaId }
        if (index >= 0 && current != index) {
            current = index
            getSharedPreferences("radio", MODE_PRIVATE).edit().putString("station", stations[index].id).apply()
        }
        playing = player.playWhenReady && player.playbackState in listOf(Player.STATE_BUFFERING, Player.STATE_READY)
        metadata = player.mediaMetadata.title?.toString().orEmpty().takeUnless { it == stations[current].name }.orEmpty()
        if (player.playbackState == Player.STATE_BUFFERING && metadata.isBlank()) metadata = "Conectando…"
        player.playerError?.let { failure = "No se pudo reproducir ${stations[current].name}. ${it.errorCodeName}" }
    }

    override fun onStart() {
        super.onStart()
        connect()
    }

    private fun connect() {
        val future = MediaController.Builder(this, SessionToken(this, ComponentName(this, RadioService::class.java))).buildAsync()
        connection = future
        future.addListener({
            if (connection === future) {
                try {
                    controller = future.get().also { it.addListener(listener); readPlayer(it) }
                    playAlarm()
                } catch (_: java.util.concurrent.ExecutionException) {
                    MediaController.releaseFuture(future)
                    connection = null
                    failure = "No se pudo conectar con el reproductor."
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controller?.removeListener(listener)
        val future = connection
        connection = null
        controller = null
        future?.let { MediaController.releaseFuture(it) }
        super.onStop()
    }
}
