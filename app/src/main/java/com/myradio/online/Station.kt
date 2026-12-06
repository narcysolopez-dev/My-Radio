package com.myradio.online

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray

data class Station(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: String,
    val streamUrl: String,
    val logoUrl: String
) {
    fun mediaItem() = MediaItem.Builder()
        .setMediaId(id)
        .setUri(streamUrl)
        .setMediaMetadata(MediaMetadata.Builder()
            .setDisplayTitle(name)
            .setArtist(subtitle)
            .setStation(name)
            .setArtworkUri(Uri.parse(logoUrl))
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .build())
        .build()
}

fun loadStations(context: Context): List<Station> {
    val rows = context.assets.open("radios.json").bufferedReader().use { JSONArray(it.readText()) }
    return List(rows.length()) { i ->
        val row = rows.getJSONObject(i)
        Station(row.getString("id"), row.getString("name"), row.getString("subtitle"),
            row.getString("category"), row.getString("streamUrl"), row.getString("logoUrl"))
    }
}
