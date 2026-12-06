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
    val frequency: String,
    val streamUrl: String,
    /** Logo local o remoto definido en radios.json; null si hay que buscarlo en Radio Browser. */
    val artworkUri: Uri?
) {
    fun mediaItem() = MediaItem.Builder()
        .setMediaId(id)
        .setUri(streamUrl)
        .setMediaMetadata(MediaMetadata.Builder()
            .setDisplayTitle(name)
            .setArtist(subtitle)
            .setStation(name)
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .apply {
                if (artworkUri != null) setArtworkUri(artworkUri)
                else LogoPack.bytes(id)?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
            }
            .build())
        .build()
}

fun loadStations(context: Context): List<Station> {
    val rows = context.assets.open("radios.json").bufferedReader().use { JSONArray(it.readText()) }
    return List(rows.length()) { i ->
        val row = rows.getJSONObject(i)
        val logo = row.optString("logo", row.optString("logoUrl", "")).trim()
        val artwork = when {
            logo.isEmpty() -> null
            logo.startsWith("drawable://") -> Uri.Builder().scheme("android.resource").authority(context.packageName)
                .appendPath("drawable").appendPath(logo.removePrefix("drawable://")).build()
            else -> Uri.parse(logo)
        }
        Station(row.get("id").toString(), row.getString("name"), row.optString("subtitle", ""),
            row.optString("category", ""), row.optString("frequency", ""), row.getString("streamUrl"), artwork)
    }
}
