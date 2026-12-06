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
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/**
 * Resuelve el logo de cada emisora, en este orden:
 *  1. Recurso local o URL definida en `logo` de radios.json (lo resuelve [loadStations]).
 *  2. Imagen oficial en el repositorio: logos/<id>.png (solo si responde HTTP 200).
 *  3. Radio Browser, únicamente por la URL exacta del stream (`byurl`), con favicon https:// válido.
 *  4. Si no hay ninguno, la UI muestra el avatar con iniciales.
 * Los aciertos se guardan en SharedPreferences ("logo_v2_<id>"); los fallos, con fecha ("logo_v2_miss_<id>"),
 * para volver a intentarlo pasados unos días (por ejemplo cuando se suba un PNG nuevo a GitHub).
 */
object LogoRepository {
    private const val HIT = "logo_v2_"
    private const val MISS = "logo_v2_miss_"
    private const val RETRY_MS = 3L * 24 * 60 * 60 * 1000
    private const val REPO_LOGOS = "https://raw.githubusercontent.com/narcysolopez-dev/My-Radio/main/logos/"
    private const val BY_URL = "https://de1.api.radio-browser.info/json/stations/byurl?url="

    private val state = MutableStateFlow<Map<String, String>>(emptyMap())
    private var started = false

    /** id de emisora -> URL del logo resuelto. */
    val urls: StateFlow<Map<String, String>> = state

    fun cached(id: String): String? = state.value[id]?.takeIf { it.isNotBlank() }

    fun start(context: Context, stations: List<Station>) {
        if (started) return
        started = true
        val prefs = context.applicationContext.getSharedPreferences("radio", Context.MODE_PRIVATE)
        // Invalida la caché de la versión 1.8 (logos equivocados por búsqueda por nombre).
        val stale = prefs.all.keys.filter { it.startsWith("logo_cache_") }
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach { remove(it) } }.apply()

        val known = stations.mapNotNull { s ->
            prefs.getString(HIT + s.id, null)?.takeIf { it.isNotBlank() }?.let { s.id to it }
        }.toMap()
        state.value = known
        val now = System.currentTimeMillis()
        val pending = stations.filter { s ->
            s.artworkUri == null && s.id !in known && now - prefs.getLong(MISS + s.id, 0L) > RETRY_MS
        }
        if (pending.isEmpty()) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (station in pending) {
                // Si falla la red no se guarda nada y se reintenta en el próximo inicio.
                val outcome = runCatching { find(station) }
                if (outcome.isFailure) continue
                val url = outcome.getOrNull()
                if (url != null) {
                    prefs.edit().putString(HIT + station.id, url).remove(MISS + station.id).apply()
                    state.update { it + (station.id to url) }
                } else {
                    prefs.edit().putLong(MISS + station.id, System.currentTimeMillis()).apply()
                }
            }
        }
    }

    /** URL del logo, o null si ninguna fuente tiene uno válido. Lanza IOException si falla la red. */
    private fun find(station: Station): String? {
        val hosted = REPO_LOGOS + URLEncoder.encode(station.id, "UTF-8") + ".png"
        if (status(hosted) == 200) return hosted
        val rows = JSONArray(fetchText("$BY_URL${URLEncoder.encode(station.streamUrl, "UTF-8")}"))
        for (i in 0 until rows.length()) {
            val favicon = rows.getJSONObject(i).optString("favicon").trim()
            if (isValidHttps(favicon)) return favicon
        }
        return null
    }

    private fun isValidHttps(url: String): Boolean {
        if (url.isEmpty() || !url.startsWith("https://", ignoreCase = true)) return false
        return runCatching { URI(url).host?.isNotBlank() == true }.getOrDefault(false)
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.setRequestProperty("User-Agent", "MyRadio/1.9")
        return connection
    }

    /** Código HTTP de la URL; un 404 no es error, un 5xx sí. */
    private fun status(url: String): Int {
        val connection = open(url, "HEAD")
        try {
            val code = connection.responseCode
            if (code >= 500) throw IOException("HTTP $code")
            return code
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchText(url: String): String {
        val connection = open(url, "GET")
        try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
