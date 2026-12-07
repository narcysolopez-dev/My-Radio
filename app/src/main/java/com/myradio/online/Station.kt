package com.myradio.online

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.security.MessageDigest
import org.json.JSONArray

data class Station(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: String,
    val frequency: String,
    val streamUrl: String
) {
    fun mediaItem() = MediaItem.Builder()
        .setMediaId(id)
        .setUri(streamUrl)
        .setMediaMetadata(MediaMetadata.Builder()
            .setDisplayTitle(name)
            .setArtist(subtitle)
            .setStation(name)
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .apply { LogoPack.bytes(id)?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
            .build())
        .build()
}

fun loadStations(context: Context): List<Station> {
    val bytes = context.assets.open("catalog.dat").use { it.readBytes() }
    val mask = MessageDigest.getInstance("SHA-256")
        .digest(byteArrayOf(0x29, 0x5d, 0x6e, 0x0f, 0x41, 0x72, 0x7b, 0x34))
    for (i in bytes.indices) {
        bytes[i] = (bytes[i].toInt() xor mask[i % mask.size].toInt()).toByte()
    }
    val rows = JSONArray(bytes.toString(Charsets.UTF_8))
    return List(rows.length()) { i ->
        val row = rows.getJSONObject(i)
        Station(row.get("id").toString(), row.getString("name"), row.optString("subtitle", ""),
            row.optString("category", ""), row.optString("frequency", ""), row.getString("streamUrl"))
    }
}
