package com.myradio.online

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Busca el favicon oficial de cada emisora sin logo en Radio Browser (radio-browser.info)
 * y lo guarda en SharedPreferences ("logo_cache_<id>") para consultarlo una sola vez.
 */
object LogoRepository {
    private const val API = "https://de1.api.radio-browser.info/json/stations/search"
    private val state = MutableStateFlow<Map<String, String>>(emptyMap())
    private var started = false

    /** id de emisora -> URL del favicon ("" si Radio Browser no tiene uno). */
    val urls: StateFlow<Map<String, String>> = state

    fun cached(id: String): String? = state.value[id]?.takeIf { it.isNotBlank() }

    fun start(context: Context, stations: List<Station>) {
        if (started) return
        started = true
        val prefs = context.applicationContext.getSharedPreferences("radio", Context.MODE_PRIVATE)
        val known = stations.mapNotNull { s -> prefs.getString("logo_cache_${s.id}", null)?.let { s.id to it } }.toMap()
        state.value = known
        val pending = stations.filter { it.artworkUri == null && it.id !in known }
        if (pending.isEmpty()) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (station in pending) {
                // Si falla la red no se guarda nada, así que se reintenta en el próximo inicio.
                val favicon = runCatching { find(station.name) }.getOrNull() ?: continue
                prefs.edit().putString("logo_cache_${station.id}", favicon).apply()
                state.update { it + (station.id to favicon) }
            }
        }
    }

    /** Devuelve el favicon, o "" si la emisora no existe en Radio Browser o no tiene favicon. */
    private fun find(name: String): String {
        val clean = name.replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()
        val query = "$API?name=${URLEncoder.encode(clean, "UTF-8")}&hidebroken=true&limit=1"
        search("$query&countrycode=NI")?.let { return it.optString("favicon").trim() }
        val general = search(query) ?: return ""
        // La búsqueda sin país puede devolver emisoras de otros lugares: exige que el nombre coincida.
        return if (normalize(general.optString("name")).contains(normalize(clean))) general.optString("favicon").trim() else ""
    }

    private fun normalize(text: String) =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    private fun search(url: String): JSONObject? {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "MyRadio/1.8")
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val rows = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            return if (rows.length() > 0) rows.getJSONObject(0) else null
        } finally {
            connection.disconnect()
        }
    }
}
