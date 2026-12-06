package com.myradio.online

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Logo local de radios.json (drawable) o el del paquete offline stations_pack.dat; null si no hay ninguno. */
@Composable
fun rememberLogoModel(station: Station): Any? {
    val packed by produceState<Bitmap?>(LogoPack.cachedBitmap(station.id), station.id) {
        if (value == null && station.artworkUri == null) {
            value = withContext(Dispatchers.Default) { LogoPack.bitmap(station.id) }
        }
    }
    return station.artworkUri ?: packed
}

@Composable
fun Logo(station: Station, modifier: Modifier) {
    val model = rememberLogoModel(station)
    val shape = RoundedCornerShape(9.dp)
    if (model == null) {
        LogoAvatar(station, modifier.clip(shape))
        return
    }
    SubcomposeAsyncImage(model = model, contentDescription = null,
        modifier = modifier.clip(shape).background(Color.White), contentScale = ContentScale.Fit,
        loading = { LogoAvatar(station, Modifier.fillMaxSize()) },
        error = { LogoAvatar(station, Modifier.fillMaxSize()) })
}

/** Avatar por defecto: degradado azul oscuro con las iniciales de la emisora. */
@Composable
fun LogoAvatar(station: Station, modifier: Modifier) {
    val initials = station.name.split(" ").filter { it.isNotBlank() && !it.equals("Radio", true) }
        .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "R" }
    BoxWithConstraints(modifier.background(Brush.linearGradient(listOf(Color(0xFF0B1F44), Color(0xFF1E5FAE)))),
        contentAlignment = Alignment.Center) {
        Text(initials, color = Color.White, fontWeight = FontWeight.Bold,
            fontSize = (maxWidth.value * .38f).coerceAtLeast(12f).sp)
    }
}
