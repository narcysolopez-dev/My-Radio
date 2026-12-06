package com.myradio.online

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

/**
 * Logos de las emisoras empaquetados y ofuscados en assets/stations_pack.dat.
 *
 * Formato (tras revertir el XOR con [KEY], repetida byte a byte sobre todo el archivo):
 *   "MRP1" | count u16 | count x (len u8 | id utf8 | offset u32 | length u32) | datos WebP
 * Todo se lee y se descifra en memoria; no se escribe nada en disco ni se usa la red.
 */
object LogoPack {
    private val KEY = "MyRadio-2.0#k3y!".toByteArray(Charsets.US_ASCII)
    private val MAGIC = "MRP1".toByteArray(Charsets.US_ASCII)

    private var appContext: Context? = null
    @Volatile private var index: Map<String, ByteArray>? = null
    /** Logos ya decodificados: una vez en el mapa se devuelven al instante, sin releer ni descifrar nada. */
    private val bitmaps = ConcurrentHashMap<String, Bitmap>()

    /** Debe llamarse una vez al iniciar; también borra las cachés de logos de versiones anteriores. */
    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences("radio", Context.MODE_PRIVATE)
        val stale = prefs.all.keys.filter { it.startsWith("logo_cache_") || it.startsWith("logo_v2_") }
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach { remove(it) } }.apply()
        preload()
    }

    /** Lee el paquete y decodifica todos los logos en segundo plano para que la UI nunca espere. */
    private fun preload() {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            load().keys.forEach { bitmap(it) }
        }
    }

    /** Imagen WebP (descifrada) de la emisora [id], o null si no tiene logo empaquetado. */
    fun bytes(id: String): ByteArray? = load()[id]

    fun cachedBitmap(id: String): Bitmap? = bitmaps[id]

    fun bitmap(id: String): Bitmap? {
        bitmaps[id]?.let { return it }
        val data = bytes(id) ?: return null
        val decoded = BitmapFactory.decodeByteArray(data, 0, data.size) ?: return null
        return bitmaps.putIfAbsent(id, decoded) ?: decoded
    }

    private fun load(): Map<String, ByteArray> {
        index?.let { return it }
        synchronized(this) {
            index?.let { return it }
            val parsed = runCatching { parse(requireNotNull(appContext) { "LogoPack.init no se llamó" }) }
                .getOrDefault(emptyMap())
            index = parsed
            return parsed
        }
    }

    private fun parse(context: Context): Map<String, ByteArray> {
        val raw = context.assets.open("stations_pack.dat").use { it.readBytes() }
        for (n in raw.indices) raw[n] = (raw[n].toInt() xor KEY[n % KEY.size].toInt()).toByte()
        require(raw.size > 6 && raw.copyOfRange(0, 4).contentEquals(MAGIC)) { "stations_pack.dat inválido" }
        val buffer = ByteBuffer.wrap(raw) // big-endian
        val count = buffer.getShort(4).toInt() and 0xFFFF
        val map = HashMap<String, ByteArray>(count)
        var pos = 6
        repeat(count) {
            val length = raw[pos].toInt() and 0xFF
            val id = String(raw, pos + 1, length, Charsets.UTF_8)
            val offset = buffer.getInt(pos + 1 + length)
            val size = buffer.getInt(pos + 5 + length)
            map[id] = raw.copyOfRange(offset, offset + size)
            pos += 9 + length
        }
        return map
    }
}
