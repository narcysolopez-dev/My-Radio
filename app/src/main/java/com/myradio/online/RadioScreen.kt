package com.myradio.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import androidx.compose.ui.res.painterResource

val Blue = Color(0xFF1E88E5)
private val Coral = Color(0xFFEF6467)
private enum class Tab(val label: String, val icon: ImageVector) {
    Stations("Emisoras", Icons.Rounded.Home), Favorites("Favoritos", Icons.Rounded.Star),
    Categories("Categorías", Icons.Rounded.GridView), Settings("Ajustes", Icons.Rounded.Settings)
}

@Composable
fun Logo(station: Station, modifier: Modifier) {
    AsyncImage(model = station.artworkUri, contentDescription = null, modifier = modifier
        .clip(RoundedCornerShape(9.dp)).background(Color.White), contentScale = ContentScale.Fit,
        placeholder = painterResource(R.drawable.radio), error = painterResource(R.drawable.radio))
}

@Composable
fun RadioScreen(stations: List<Station>, station: Station, playing: Boolean, metadata: String,
                ready: Boolean, favorites: Set<String>, settings: AppSettings, onFavorite: (String) -> Unit,
                onStation: (Station) -> Unit, onToggle: () -> Unit, onStartTimer: (Int) -> Unit) {
    val palette = LocalPalette.current
    var tab by rememberSaveable { mutableStateOf(Tab.Stations) }
    var list by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val favorite = station.id in favorites
    BackHandler(expanded) { expanded = false }
    if (expanded) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            ExpandedPlayer(station, playing, metadata, favorite, ready, settings.clockMode,
                { expanded = false }, onToggle, { onFavorite(station.id) })
        }
        return
    }
    Column(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding().imePadding()) {
        if (tab == Tab.Settings) {
            SettingsScreen(stations, settings, onStartTimer, Modifier.weight(1f).fillMaxWidth())
        } else {
            Row(Modifier.fillMaxWidth().background(palette.panel).padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(46.dp).border(1.dp, Color.Gray, CircleShape).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = palette.secondary)
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(query, { query = it }, Modifier.weight(1f), singleLine = true,
                        textStyle = TextStyle(color = palette.text, fontSize = 16.sp), cursorBrush = SolidColor(Blue),
                        decorationBox = { input -> Box { if (query.isEmpty()) Text("Buscar emisora", color = palette.secondary); input() } })
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Borrar búsqueda") }
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { list = !list }, modifier = Modifier.border(1.dp, palette.card, RoundedCornerShape(10.dp))) {
                    Icon(if (list) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList, if (list) "Ver cuadrícula" else "Ver lista")
                }
            }
            if (tab == Tab.Categories) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(null) + stations.map { it.category }.distinct()).forEach { group ->
                        FilterChip(selected = group == category, onClick = { category = group },
                            label = { Text(group ?: "Todas") })
                    }
                }
            }
            val visible = stations.filter {
                (tab != Tab.Favorites || it.id in favorites) &&
                    (tab != Tab.Categories || category == null || it.category == category) &&
                    (it.name.contains(query.trim(), true) || it.subtitle.contains(query.trim(), true))
            }
            if (visible.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f).padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(if (tab == Tab.Favorites && favorites.isEmpty()) "Toca la estrella para guardar una emisora." else "Sin resultados")
                }
            } else {
                LazyVerticalGrid(GridCells.Fixed(if (list) 1 else 4), Modifier.weight(1f),
                    state = gridState, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visible, key = { it.id }) { item ->
                        val tile = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(palette.card)
                            .clickable(enabled = ready) { onStation(item) }.padding(4.dp)
                        if (list) Row(tile, verticalAlignment = Alignment.CenterVertically) {
                            Logo(item, Modifier.size(56.dp))
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(item.name, fontWeight = FontWeight.Bold)
                                Text(item.subtitle, color = palette.secondary)
                            }
                        } else Column(tile, horizontalAlignment = Alignment.CenterHorizontally) {
                            Logo(item, Modifier.fillMaxWidth().aspectRatio(1f))
                            Text(item.name, Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
                                fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            MiniPlayer(station, metadata, playing, favorite, ready, { expanded = true }, onToggle, { onFavorite(station.id) })
        }
        Row(Modifier.fillMaxWidth().background(palette.bar).padding(vertical = 5.dp)) {
            Tab.entries.forEach { item ->
                val active = tab == item
                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { tab = item }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(44.dp, 31.dp).background(if (active) Coral else palette.panel, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center) { Icon(item.icon, null, tint = if (active) Color.White else palette.secondary) }
                    Text(item.label, color = if (active) Coral else palette.secondary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(station: Station, metadata: String, playing: Boolean, favorite: Boolean, ready: Boolean,
                       expand: () -> Unit, toggle: () -> Unit, star: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(103.dp).pointerInput(Unit) {
        var distance = 0f
        detectVerticalDragGestures(onDragStart = { distance = 0f }, onDragEnd = { if (distance < -20.dp.toPx()) expand() }) {
            change, delta -> change.consume(); distance += delta
        }
    }.clickable(onClickLabel = "Abrir reproductor", onClick = expand)) {
        Row(Modifier.fillMaxSize().padding(top = 9.dp).background(Blue, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(station, Modifier.size(68.dp))
            Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                Text(station.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(metadata.ifBlank { station.subtitle }, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = toggle, enabled = ready, modifier = Modifier.size(54.dp).background(Color.White, CircleShape)) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pausar" else "Reproducir",
                    Modifier.size(39.dp), tint = Color(0xFF13A850))
            }
            StarButton(favorite, star)
        }
        Box(Modifier.align(Alignment.TopCenter).size(40.dp, 22.dp).background(Blue, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.KeyboardArrowUp, null)
        }
    }
}

@Composable
fun StarButton(favorite: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            if (favorite) "Quitar de Favoritos" else "Agregar a Favoritos", Modifier.size(30.dp),
            tint = if (favorite) Color(0xFFFFD54F) else Color.White)
    }
}
