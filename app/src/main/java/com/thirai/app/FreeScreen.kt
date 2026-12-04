package com.thirai.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Brush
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
fun FreeScreen(
    repo: FreeRepo, tv: Boolean, gutter: androidx.compose.ui.unit.Dp,
    startFolder: String? = null, startChannel: String? = null, header: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    // The open folder: nothing (top level), a language, or a channel inside a language.
    var langName by rememberSaveable { mutableStateOf(startFolder?.takeIf { f -> Lang.entries.any { it.name == f } }) }
    var channel by rememberSaveable { mutableStateOf(startChannel?.takeIf { langName != null }) }
    val lang = langName?.let { Lang.valueOf(it) }
    BackHandler(enabled = lang != null) { if (channel != null) channel = null else langName = null }

    val now = System.currentTimeMillis()
    val all = repo.films.value
    // Release-year filter: a decade, then optionally one year in it.
    var decade by rememberSaveable { mutableStateOf<Int?>(null) }
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    val inFolder = all.filter { f -> (lang == null || f.lang == lang) && (channel == null || f.channel == channel) }
    val dated = inFolder.filter { decade == null || (it.year != null && it.year / 10 * 10 == decade) }
        .filter { year == null || it.year == year }
    val filtering = query.isNotBlank() || decade != null
    val searching = filtering
    val list = (if (query.isNotBlank()) dated.filter { it.raw.contains(query.trim(), ignoreCase = true) } else dated)
        .let { l -> if (decade != null) l.sortedWith(compareBy<FreeFilm> { it.year }.thenBy { it.name }) else l }
    val fresh = all.count { it.published > now - WEEK }
    val big = if (tv) 22.sp else 18.sp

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
                Text("${all.size} Tamil and Malayalam films from ${CHANNELS.size} official channels" +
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
                    placeholder = { Text(if (channel != null) "Search $channel" else if (lang != null) "Search ${lang.label} films"
                        else "Search film, actor, director") },
                    modifier = if (tv) Modifier.widthIn(max = 560.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
                )
                YearFilter(inFolder, decade, year, tv,
                    onDecade = { d -> decade = if (decade == d) null else d; year = null },
                    onYear = { y -> year = if (year == y) null else y })
                if (lang != null) Crumbs(lang, channel, tv, onTop = { channel = null; langName = null }, onLang = { channel = null })
            }
        }

        // Top level: one folder per language.
        if (lang == null && !searching) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Folders", fontSize = big, fontWeight = FontWeight.Bold)
            }
            items(Lang.entries.toList(), key = { "lang" + it.name }) { l ->
                val films = all.filter { it.lang == l }
                FolderCard(l.native, l.label, "${films.size} films", films.take(4).map { it.thumb }, tv, script = true) {
                    langName = l.name; channel = null
                }
            }
        }

        // Inside a language: one folder per channel, biggest first.
        if (lang != null && channel == null && !searching) {
            val byChannel = inFolder.groupBy { it.channel }.toList().sortedByDescending { it.second.size }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("${lang.label} channels", fontSize = big, fontWeight = FontWeight.Bold)
            }
            items(byChannel, key = { "ch" + it.first }) { (c, films) ->
                FolderCard(c.take(1), c, "${films.size} films", films.take(4).map { it.thumb }, tv, script = false) { channel = c }
            }
        }

        val byId = all.associateBy { it.id }
        val resume = repo.recent.value.mapNotNull { byId[it] }.filter { lang == null || it.lang == lang }
        if (resume.isNotEmpty() && !searching && channel == null) item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text("Continue watching", fontSize = big, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(if (tv) 20.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(resume, key = { "r" + it.id }) { f ->
                        FreeCard(f, tv, isNew = false, progress = repo.progress.value[f.id] ?: 0f,
                            modifier = Modifier.width(if (tv) 260.dp else 200.dp)) { play(ctx, f.id, f.name) }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(when {
                decade != null -> (if (year != null) "$year" else "${decade}s") + " · ${list.size} films" +
                    (if (query.isNotBlank()) " found" else "")
                searching -> "${list.size} found"
                channel != null -> "$channel · ${list.size} films"
                lang != null -> "All ${lang.label} films"
                else -> "Latest films"
            }, fontSize = big, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        }
        if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Text("No free films match. Try another spelling or folder.", color = Muted,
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

/** Decade chips (only decades that have films), then the years of the chosen decade. */
@Composable
private fun YearFilter(
    films: List<FreeFilm>, decade: Int?, year: Int?, tv: Boolean, onDecade: (Int) -> Unit, onYear: (Int) -> Unit,
) {
    val years = films.mapNotNull { it.year }.groupingBy { it }.eachCount()
    val decades = years.keys.map { it / 10 * 10 }.distinct().sortedDescending()
    if (decades.isEmpty()) return
    val chip = FilterChipDefaults.filterChipColors(selectedContainerColor = Marigold, selectedLabelColor = Color(0xFF2A1700))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Release year", color = Muted, fontSize = 13.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(decades) { d ->
                FilterChip(decade == d, { onDecade(d) }, { Text("${d}s", maxLines = 1) }, colors = chip)
            }
        }
        if (decade != null) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(years.keys.filter { it / 10 * 10 == decade }.sortedDescending()) { y ->
                FilterChip(year == y, { onYear(y) }, { Text("$y (${years[y]})", maxLines = 1) }, colors = chip)
            }
        }
    }
}

/** "‹ Back   Folders › Malayalam › Saina Movies" */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Crumbs(lang: Lang, channel: String?, tv: Boolean, onTop: () -> Unit, onLang: () -> Unit) {
    FlowRow(verticalArrangement = Arrangement.Center) {
        OutlinedButton(onClick = { if (channel != null) onLang() else onTop() }, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Text("‹  Back", maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onTop) { Text("Folders", color = Muted, maxLines = 1) }
        Text("›", color = Muted, modifier = Modifier.align(Alignment.CenterVertically))
        TextButton(onClick = onLang, enabled = channel != null) {
            Text(lang.label, color = if (channel != null) Muted else Marigold, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (channel != null) {
            Text("›", color = Muted, modifier = Modifier.align(Alignment.CenterVertically))
            Text(channel, color = Marigold, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.align(Alignment.CenterVertically).padding(horizontal = 12.dp))
        }
    }
}

/** A folder: gold tab and back, with a 2x2 peek of the films inside and a big label on the front. */
@Composable
private fun FolderCard(
    mark: String, title: String, count: String, thumbs: List<String>, tv: Boolean, script: Boolean, onOpen: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.05f else 1f, label = "focus")
    val back = Color(0xFFC98600)
    Column(Modifier.clickable(interactionSource = src, indication = null, onClick = onOpen)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).scale(s)) {
            // Back of the folder with its tab.
            Canvas(Modifier.matchParentSize()) {
                val tabW = size.width * .42f; val tabH = size.height * .12f; val r = size.height * .06f
                drawRoundRect(back, size = androidx.compose.ui.geometry.Size(tabW, tabH * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                drawRoundRect(back, topLeft = androidx.compose.ui.geometry.Offset(0f, tabH),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height - tabH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
            }
            // Front panel: films peeking through, label on top.
            val front = RoundedCornerShape(if (tv) 12.dp else 10.dp)
            Box(
                Modifier.fillMaxSize().padding(top = if (tv) 30.dp else 20.dp).clip(front).background(Crimson)
                    .border(if (focused) BorderStroke(3.dp, Jasmine) else BorderStroke(1.5.dp, Marigold), front),
            ) {
                Column(Modifier.matchParentSize()) {
                    for (row in 0..1) Row(Modifier.weight(1f)) {
                        for (col in 0..1) Box(Modifier.weight(1f).fillMaxHeight()) {
                            thumbs.getOrNull(row * 2 + col)?.let {
                                AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    listOf(Crimson.copy(alpha = .35f), Ground.copy(alpha = .85f)))))
                Text(mark, color = Marigold, fontWeight = FontWeight.Black, maxLines = 1,
                    fontSize = if (script) (if (tv) 34.sp else 24.sp) else (if (tv) 46.sp else 34.sp),
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp))
            }
        }
        Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = if (tv) 18.sp else 15.sp, modifier = Modifier.padding(top = 6.dp))
        Text(count, color = Muted, fontSize = 13.sp, maxLines = 1)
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
        // Just the film's name: no channel, cast or year.
        Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            fontSize = if (tv) 17.sp else 15.sp, lineHeight = if (tv) 21.sp else 19.sp, modifier = Modifier.padding(top = 6.dp))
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
