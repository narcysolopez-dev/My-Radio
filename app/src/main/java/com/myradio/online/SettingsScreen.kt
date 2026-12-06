package com.myradio.online

import android.app.TimePickerDialog
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar

private enum class SettingsDialog { None, AlarmStation, TimerStation, Minutes, CustomMinutes, Theme }

private val DayLabels = listOf("Do", "Lu", "Ma", "Mi", "Ju", "Vi", "Sá")
private val MinuteOptions = listOf(15, 30, 45, 60, 90)
private const val LAST_LISTENED = "Última escuchada"

fun formatAlarmTime(hour: Int, minute: Int): String {
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    return "$h12:%02d %s".format(minute, if (hour < 12) "AM" else "PM")
}

private fun themeLabel(theme: String) = when (theme) {
    THEME_DAY -> "Día"
    THEME_AUTO -> "Automático (Sistema)"
    else -> "Noche"
}

@Composable
fun SettingsScreen(stations: List<Station>, settings: AppSettings, onStartTimer: (Int) -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    var dialog by remember { mutableStateOf(SettingsDialog.None) }
    val deadline by SleepTimer.deadline.collectAsState()
    val running = deadline > 0
    val remaining by produceState(0L, deadline) {
        while (deadline > 0) {
            value = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            delay(500)
        }
        value = 0L
    }
    fun stationName(id: String) = stations.firstOrNull { it.id == id }?.name ?: LAST_LISTENED
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    Column(modifier.verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
        // 1. Ajustes de alarma
        SectionTitle("Ajustes de alarma")
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(6.dp)).background(palette.chip).clickable {
                TimePickerDialog(context, { _, hour, minute -> settings.setAlarmTime(hour, minute) },
                    settings.alarmHour, settings.alarmMinute, false).show()
            }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(formatAlarmTime(settings.alarmHour, settings.alarmMinute), fontSize = 40.sp)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Edit, "Cambiar hora", Modifier.size(28.dp))
            }
            Spacer(Modifier.weight(1f))
            Switch(settings.alarmEnabled, { settings.updateAlarmEnabled(it) },
                colors = SwitchDefaults.colors(checkedTrackColor = Blue))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DayLabels.forEachIndexed { index, label ->
                val day = index + Calendar.SUNDAY
                val active = day in settings.alarmDays
                Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (active) Blue else palette.chip).clickable { settings.toggleAlarmDay(day) },
                    contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 19.sp, color = if (active) Color.White else palette.text)
                }
            }
        }
        SettingRow("Seleccionar emisora", stationName(settings.alarmStation),
            Modifier.alpha(if (settings.alarmEnabled) 1f else .5f)) { dialog = SettingsDialog.AlarmStation }
        HorizontalDivider(color = palette.card)

        // 2. Tiempo hasta apagar
        Spacer(Modifier.height(20.dp))
        SectionTitle("Tiempo hasta apagar")
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(6.dp)).background(Blue)
                .clickable(enabled = !running) { dialog = SettingsDialog.Minutes }
                .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (running) {
                    val seconds = (remaining + 999) / 1000
                    Text("%d:%02d".format(seconds / 60, seconds % 60), fontSize = 40.sp, color = Color.White)
                } else {
                    Text("${settings.timerMinutes}m", fontSize = 40.sp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Edit, "Cambiar minutos", Modifier.size(28.dp), tint = Color.White)
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(76.dp, 70.dp).background(Blue).clickable {
                if (running) SleepTimer.setMinutes(0) else onStartTimer(settings.timerMinutes)
            }, contentAlignment = Alignment.Center) {
                Icon(if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    if (running) "Detener temporizador" else "Iniciar temporizador", Modifier.size(56.dp), tint = Color.White)
            }
        }
        SettingRow("Seleccionar emisora", stationName(settings.timerStation)) { dialog = SettingsDialog.TimerStation }
        HorizontalDivider(color = palette.card)

        // 3. Modo del reloj
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Modo del reloj", fontSize = 22.sp, modifier = Modifier.weight(1f))
            Switch(settings.clockMode, { settings.updateClockMode(it) }, colors = SwitchDefaults.colors(checkedTrackColor = Blue))
        }
        HorizontalDivider(color = palette.card)

        // 4. Ajustes de inicio
        Spacer(Modifier.height(20.dp))
        SectionTitle("Ajustes de inicio")
        SettingRow("Modo interfaz", themeLabel(settings.theme)) { dialog = SettingsDialog.Theme }
        HorizontalDivider(color = palette.card)

        Text("My Radio · Versión $version", color = palette.secondary, fontSize = 14.sp,
            modifier = Modifier.padding(20.dp))
    }

    when (dialog) {
        SettingsDialog.AlarmStation -> StationDialog(stations, settings.alarmStation,
            onPick = { settings.updateAlarmStation(it); dialog = SettingsDialog.None }, onDismiss = { dialog = SettingsDialog.None })
        SettingsDialog.TimerStation -> StationDialog(stations, settings.timerStation,
            onPick = { settings.updateTimerStation(it); dialog = SettingsDialog.None }, onDismiss = { dialog = SettingsDialog.None })
        SettingsDialog.Minutes -> AlertDialog(onDismissRequest = { dialog = SettingsDialog.None },
            title = { Text("Tiempo hasta apagar") },
            text = {
                Column {
                    MinuteOptions.forEach { minutes ->
                        ChoiceRow("$minutes min", settings.timerMinutes == minutes) {
                            settings.updateTimerMinutes(minutes); dialog = SettingsDialog.None
                        }
                    }
                    ChoiceRow("Personalizado…", settings.timerMinutes !in MinuteOptions) { dialog = SettingsDialog.CustomMinutes }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ dialog = SettingsDialog.None }) { Text("Cancelar") } })
        SettingsDialog.CustomMinutes -> {
            var text by remember { mutableStateOf(settings.timerMinutes.toString()) }
            val value = text.toIntOrNull()
            AlertDialog(onDismissRequest = { dialog = SettingsDialog.None },
                title = { Text("Minutos personalizados") },
                text = {
                    OutlinedTextField(text, { input -> text = input.filter { it.isDigit() }.take(3) }, singleLine = true,
                        label = { Text("Minutos (1–720)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                },
                confirmButton = {
                    TextButton(enabled = value != null && value in 1..720, onClick = {
                        settings.updateTimerMinutes(value ?: 15); dialog = SettingsDialog.None
                    }) { Text("Aceptar") }
                },
                dismissButton = { TextButton({ dialog = SettingsDialog.None }) { Text("Cancelar") } })
        }
        SettingsDialog.Theme -> AlertDialog(onDismissRequest = { dialog = SettingsDialog.None },
            title = { Text("Modo interfaz") },
            text = {
                Column {
                    listOf(THEME_NIGHT, THEME_DAY, THEME_AUTO).forEach { option ->
                        ChoiceRow(themeLabel(option), settings.theme == option) {
                            settings.updateTheme(option); dialog = SettingsDialog.None
                        }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ dialog = SettingsDialog.None }) { Text("Cancelar") } })
        SettingsDialog.None -> Unit
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp))
}

@Composable
private fun SettingRow(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(title, fontSize = 22.sp)
        Text(subtitle, fontSize = 18.sp, color = LocalPalette.current.secondary)
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = Blue))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 17.sp)
    }
}

@Composable
private fun StationDialog(stations: List<Station>, selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Seleccionar emisora") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ChoiceRow(LAST_LISTENED, selected.isEmpty()) { onPick("") }
                stations.forEach { station -> ChoiceRow(station.name, selected == station.id) { onPick(station.id) } }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text("Cancelar") } })
}
