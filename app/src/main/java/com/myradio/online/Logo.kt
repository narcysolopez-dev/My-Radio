package com.myradio.online

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage

/**
 * Logo local de radios.json (drawable) o el del paquete offline; null si no hay ninguno.
 * Es síncrono y va ligado a station.id, así que cambia en el mismo frame que el nombre de la emisora.
 */
@Composable
fun rememberLogoModel(station: Station): Any? =
    remember(station.id) { station.artworkUri ?: LogoPack.bitmap(station.id) }

@Composable
fun Logo(station: Station, modifier: Modifier) {
    key(station.id) {
        val shape = RoundedCornerShape(9.dp)
        val bitmap = remember { if (station.artworkUri == null) LogoPack.bitmap(station.id) else null }
        val local = station.artworkUri
        when {
            bitmap != null -> {
                val image = remember(bitmap) { bitmap.asImageBitmap() }
                Image(image, contentDescription = null, modifier = modifier.clip(shape).background(Color.White),
                    contentScale = ContentScale.Fit)
            }
            local != null -> SubcomposeAsyncImage(model = local, contentDescription = null,
                modifier = modifier.clip(shape).background(Color.White), contentScale = ContentScale.Fit,
                loading = { LogoAvatar(station, Modifier.fillMaxSize()) },
                error = { LogoAvatar(station, Modifier.fillMaxSize()) })
            else -> LogoAvatar(station, modifier.clip(shape))
        }
    }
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
