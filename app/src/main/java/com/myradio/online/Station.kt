package com.myradio.online

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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
    val rows = context.assets.open("radios.json").bufferedReader().use { JSONArray(it.readText()) }
    return List(rows.length()) { i ->
        val row = rows.getJSONObject(i)
        Station(row.get("id").toString(), row.getString("name"), row.optString("subtitle", ""),
            row.optString("category", ""), row.optString("frequency", ""), row.getString("streamUrl"))
    }
}
