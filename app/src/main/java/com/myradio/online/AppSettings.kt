package com.myradio.online

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Calendar

const val THEME_NIGHT = "night"
const val THEME_DAY = "day"
const val THEME_AUTO = "auto"

/** Preferencias de la app (SharedPreferences "radio") expuestas como estado de Compose. */
class AppSettings(context: Context) {
    private val app = context.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences("radio", Context.MODE_PRIVATE)

    var alarmEnabled by mutableStateOf(prefs.getBoolean("alarm_enabled", false))
        private set
    var alarmHour by mutableIntStateOf(prefs.getInt("alarm_hour", 8))
        private set
    var alarmMinute by mutableIntStateOf(prefs.getInt("alarm_minute", 0))
        private set
    var alarmDays by mutableStateOf(
        prefs.getStringSet("alarm_days", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
    )
        private set
    var alarmStation by mutableStateOf(prefs.getString("alarm_station", "").orEmpty())
        private set
    var timerMinutes by mutableIntStateOf(prefs.getInt("timer_minutes", 15))
        private set
    var timerStation by mutableStateOf(prefs.getString("timer_station", "").orEmpty())
        private set
    var clockMode by mutableStateOf(prefs.getBoolean("clock_mode", true))
        private set
    var theme by mutableStateOf(prefs.getString("theme", THEME_NIGHT).orEmpty())
        private set

    private fun save(block: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs.edit()
        editor.block()
        editor.apply()
    }

    fun updateAlarmEnabled(value: Boolean) {
        alarmEnabled = value
        save { putBoolean("alarm_enabled", value) }
        Alarms.schedule(app)
    }

    fun setAlarmTime(hour: Int, minute: Int) {
        alarmHour = hour
        alarmMinute = minute
        save { putInt("alarm_hour", hour); putInt("alarm_minute", minute) }
        Alarms.schedule(app)
    }

    /** [day] usa los valores de [Calendar.DAY_OF_WEEK] (domingo = 1 … sábado = 7). */
    fun toggleAlarmDay(day: Int) {
        alarmDays = if (day in alarmDays) alarmDays - day else alarmDays + day
        save { putStringSet("alarm_days", alarmDays.map { it.toString() }.toSet()) }
        Alarms.schedule(app)
    }

    fun updateAlarmStation(id: String) {
        alarmStation = id
        save { putString("alarm_station", id) }
    }

    fun updateTimerMinutes(minutes: Int) {
        timerMinutes = minutes
        save { putInt("timer_minutes", minutes) }
    }

    fun updateTimerStation(id: String) {
        timerStation = id
        save { putString("timer_station", id) }
    }

    fun updateClockMode(value: Boolean) {
        clockMode = value
        save { putBoolean("clock_mode", value) }
    }

    fun updateTheme(value: String) {
        theme = value
        save { putString("theme", value) }
    }

    /** Se llama cuando la alarma suena: programa la siguiente o, si era de una sola vez, la apaga. */
    fun onAlarmFired() {
        if (alarmDays.isEmpty()) updateAlarmEnabled(false) else Alarms.schedule(app)
    }
}

object Alarms {
    const val EXTRA = "com.myradio.online.ALARM"
    private const val REQUEST_FIRE = 4001
    private const val REQUEST_SHOW = 4002

    private fun fireIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, REQUEST_FIRE,
        Intent(context, MainActivity::class.java).putExtra(EXTRA, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun showIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, REQUEST_SHOW, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Cancela y vuelve a programar la alarma según las preferencias guardadas. */
    fun schedule(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val operation = fireIntent(app)
        manager.cancel(operation)
        val prefs = app.getSharedPreferences("radio", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("alarm_enabled", false)) return
        val days = prefs.getStringSet("alarm_days", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        val at = nextTrigger(prefs.getInt("alarm_hour", 8), prefs.getInt("alarm_minute", 0), days, System.currentTimeMillis())
        // setAlarmClock es exacto, atraviesa Doze y no requiere conceder SCHEDULE_EXACT_ALARM.
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(app)), operation)
    }

    /** Próxima hora de disparo estrictamente posterior a [now]; sin días elegidos es una alarma de una sola vez. */
    fun nextTrigger(hour: Int, minute: Int, days: Set<Int>, now: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        repeat(8) {
            if (cal.timeInMillis > now && (days.isEmpty() || cal.get(Calendar.DAY_OF_WEEK) in days)) return cal.timeInMillis
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }
}

/** Reprograma la alarma después de reiniciar el teléfono. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Alarms.schedule(context)
    }
}
