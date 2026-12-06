package com.myradio.online

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest

// The activity and playback service run in the same process. The service owns expiration.
object SleepTimer {
    val deadline = MutableStateFlow(0L)
    fun setMinutes(minutes: Int) {
        deadline.value = if (minutes == 0) 0L else SystemClock.elapsedRealtime() + minutes * 60_000L
    }
}

// Silencio independiente del volumen del sistema: actúa sobre el volumen del reproductor.
object PlayerMute {
    val muted = MutableStateFlow(false)
}

@androidx.annotation.OptIn(UnstableApi::class)
class RadioService : MediaSessionService() {
    private lateinit var session: MediaSession
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_NETWORK)
        }
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player).setSessionActivity(openApp).build()
        scope.launch {
            PlayerMute.muted.collect { player.volume = if (it) 0f else 1f }
        }
        scope.launch {
            SleepTimer.deadline.collectLatest { end ->
                if (end > 0) {
                    delay((end - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                    player.stop()
                    SleepTimer.setMinutes(0)
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        SleepTimer.setMinutes(0)
        PlayerMute.muted.value = false
        session.player.release()
        session.release()
        super.onDestroy()
    }
}
