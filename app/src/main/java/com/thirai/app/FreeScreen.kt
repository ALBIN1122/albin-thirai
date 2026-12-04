package com.thirai.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val Ground = Color(0xFF1A0A0D)
private val Crimson = Color(0xFF8E1426)
private val Marigold = Color(0xFFF2A900)
private val Jasmine = Color(0xFFFFF6E6)
private val Muted = Color(0xFFD9C3B8)
private const val WEEK = 7 * 24 * 3600_000L

@Composable
fun FreeScreen(repo: FreeRepo, tv: Boolean, gutter: androidx.compose.ui.unit.Dp, header: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var channel by rememberSaveable { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    val all = repo.films.value
    val list = all.filter { f ->
        (channel == null || f.channel == channel) &&
            (query.isBlank() || f.raw.contains(query.trim(), ignoreCase = true))
    }
    val fresh = all.count { it.published > now - WEEK }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (tv) 250.dp else 136.dp),
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(start = gutter, end = gutter, top = if (tv) 24.dp else 8.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(if (tv) 20.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (tv) 24.dp else 14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { header() }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Free full films", fontSize = if (tv) 30.sp else 24.sp, fontWeight = FontWeight.Black)
                Text("${all.size} films from ${CHANNELS.size} official studio and TV channels" +
                    if (fresh > 0) " · $fresh new this week" else "", color = Muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val status = when {
                        repo.syncing.value -> "Checking channels for new films…"
                        repo.error.value != null -> repo.error.value!!
                        repo.lastSync.longValue > 0 -> "Updated ${ago(now - repo.lastSync.longValue)}. New films are added automatically."
                        else -> "New films are added automatically."
                    }
                    Text(status, color = if (repo.error.value != null) Marigold else Muted, fontSize = 13.sp,
                        modifier = Modifier.weight(1f))
                    if (repo.syncing.value) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else TextButton(onClick = { scope.launch { runCatching { repo.refresh() } } }) { Text("Check now") }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search film, actor, director") },
                    modifier = if (tv) Modifier.widthIn(max = 560.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
                )
                val chip = FilterChipDefaults.filterChipColors(selectedContainerColor = Marigold, selectedLabelColor = Color(0xFF2A1700))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CHANNELS.values.toList()) { c ->
                        FilterChip(channel == c, { channel = if (channel == c) null else c }, { Text(c) }, colors = chip)
                    }
                }
            }
        }
        val byId = all.associateBy { it.id }
        val resume = repo.recent.value.mapNotNull { byId[it] }
        if (resume.isNotEmpty() && query.isBlank() && channel == null) item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text("Continue watching", fontSize = if (tv) 22.sp else 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(if (tv) 20.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(resume, key = { "r" + it.id }) { f ->
                        FreeCard(f, tv, isNew = false, progress = repo.progress.value[f.id] ?: 0f,
                            modifier = Modifier.width(if (tv) 260.dp else 200.dp)) { play(ctx, f.id, f.name) }
                    }
                }
                Text("All free films", fontSize = if (tv) 22.sp else 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 18.dp))
            }
        }
        if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Text("No free films match. Try another spelling or channel.", color = Muted,
                modifier = Modifier.padding(vertical = 24.dp))
        }
        items(list, key = { it.id }) { f -> FreeCard(f, tv, isNew = f.published > now - WEEK) { play(ctx, f.id, f.name) } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Films play right here in Albin Thirai through YouTube's official player, from the rights-holder's own upload, free with ads. " +
                "Albin Thirai follows only official channels, so new uploads appear here by themselves.",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

@Composable
private fun FreeCard(
    f: FreeFilm, tv: Boolean, isNew: Boolean, progress: Float = 0f, modifier: Modifier = Modifier, onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.05f else 1f, label = "focus")
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).scale(s)
                .border(if (focused) BorderStroke(3.dp, Marigold) else BorderStroke(0.dp, Color.Transparent), shape)
                .clip(shape).background(Crimson)
                .clickable(interactionSource = src, indication = null, onClick = onPlay),
        ) {
            // Shown only until the thumbnail loads.
            Text(f.name, color = Jasmine, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 36.dp))
            AsyncImage(model = f.thumb, contentDescription = f.name, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
            if (isNew) Badge("New", Marigold, Color(0xFF2A1700), Modifier.align(Alignment.TopStart))
            if (f.length.isNotEmpty()) Badge(f.length, Ground.copy(alpha = .85f), Jasmine, Modifier.align(Alignment.BottomEnd))
            if (progress > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Ground.copy(alpha = .7f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(Marigold))
            }
            if (focused) Text("▶", color = Jasmine, fontSize = 34.sp, modifier = Modifier.align(Alignment.Center)
                .background(Crimson.copy(alpha = .85f), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 4.dp))
        }
        Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = if (tv) 17.sp else 15.sp, modifier = Modifier.padding(top = 6.dp))
        if (f.tamil != null && f.tamil != f.name) Text(f.tamil, color = Marigold, fontSize = 13.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(f.year?.toString(), f.channel).joinToString(" · "), color = Muted, fontSize = 13.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        if (f.credits.isNotEmpty()) Text(f.credits, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Badge(text: String, bg: Color, fg: Color, modifier: Modifier) {
    Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.padding(6.dp).background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

private fun ago(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        m < 48 * 60 -> "${m / 60} h ago"
        else -> "${m / 1440} days ago"
    }
}
