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
    startFolder: String? = null, startYear: Int? = null, header: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    // The open folder: nothing (top level), a language, or a release year inside a language (0 = year not known).
    var langName by rememberSaveable { mutableStateOf(startFolder?.takeIf { f -> Lang.entries.any { it.name == f } }) }
    var yearOpen by rememberSaveable { mutableStateOf(startYear?.takeIf { langName != null }) }
    val lang = langName?.let { Lang.valueOf(it) }
    BackHandler(enabled = lang != null) { if (yearOpen != null) yearOpen = null else langName = null }

    val now = System.currentTimeMillis()
    val all = repo.films.value
    val inFolder = all.filter { f -> (lang == null || f.lang == lang) && (yearOpen == null || (f.year ?: 0) == yearOpen) }
    val searching = query.isNotBlank()
    val list = (if (searching) inFolder.filter { it.raw.contains(query.trim(), ignoreCase = true) } else inFolder)
        .let { l -> if (yearOpen != null) l.sortedBy { it.name.lowercase() } else l }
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
                Text((if (repo.loading.value) "Tamil and Malayalam films" else "${all.size} Tamil and Malayalam films") +
                    if (fresh > 0) " · $fresh new this week" else "", color = Muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val status = when {
                        repo.syncing.value -> "Checking for new films…"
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
                    placeholder = { Text(when {
                        yearOpen != null && yearOpen != 0 -> "Search $yearOpen ${lang?.label ?: ""} films"
                        lang != null -> "Search ${lang.label} films"
                        else -> "Search film, actor, director"
                    }) },
                    modifier = if (tv) Modifier.widthIn(max = 560.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
                )
                if (lang != null) Crumbs(lang, yearOpen, tv, onTop = { yearOpen = null; langName = null }, onLang = { yearOpen = null })
            }
        }

        if (repo.loading.value) item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 32.dp)) {
                CircularProgressIndicator(Modifier.size(if (tv) 32.dp else 24.dp), strokeWidth = 3.dp, color = Marigold)
                Spacer(Modifier.width(16.dp))
                Text("Loading films…", fontSize = if (tv) 22.sp else 16.sp, color = Muted)
            }
        }

        // Top level: one folder per language.
        if (lang == null && !searching && !repo.loading.value) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Folders", fontSize = big, fontWeight = FontWeight.Bold)
            }
            items(Lang.entries.toList(), key = { "lang" + it.name }) { l ->
                val films = all.filter { it.lang == l }
                FolderCard(l.native, l.label, "${films.size} films", films.take(4).map { it.thumb }, tv, script = true) {
                    langName = l.name; yearOpen = null
                }
            }
        }

        // Inside a language: one folder per release year, newest first, under decade headings.
        if (lang != null && yearOpen == null && !searching) {
            val byYear = inFolder.groupBy { it.year ?: 0 }
            val decades = byYear.keys.filter { it > 0 }.groupBy { it / 10 * 10 }.toSortedMap(compareByDescending { it })
            for ((decade, years) in decades) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "dec$decade") {
                    Text("${decade}s", fontSize = big, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
                items(years.sortedDescending(), key = { "y$it" }) { y ->
                    val films = byYear.getValue(y)
                    FolderCard("$y", "", "${films.size} films", films.take(4).map { it.thumb }, tv, script = false) { yearOpen = y }
                }
            }
            byYear[0]?.let { films ->
                item(span = { GridItemSpan(maxLineSpan) }, key = "decUnknown") {
                    Text("Other films", fontSize = big, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
                item(key = "y0") {
                    FolderCard("?", "Year not known", "${films.size} films", films.take(4).map { it.thumb }, tv, script = false) { yearOpen = 0 }
                }
            }
        }

        val byId = all.associateBy { it.id }
        val resume = repo.recent.value.mapNotNull { byId[it] }.filter { lang == null || it.lang == lang }
        if (resume.isNotEmpty() && !searching && yearOpen == null) item(span = { GridItemSpan(maxLineSpan) }) {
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
        // Inside a language the year folders are the list; films show once a year is open, or when searching.
        val showFilms = (lang == null || yearOpen != null || searching) && !repo.loading.value
        if (showFilms) item(span = { GridItemSpan(maxLineSpan) }) {
            Text(when {
                searching -> "${list.size} found"
                yearOpen == 0 -> "Year not known · ${list.size} films"
                yearOpen != null -> "$yearOpen · ${list.size} films"
                else -> "Latest films"
            }, fontSize = big, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        }
        if (showFilms && list.isEmpty() && !repo.loading.value) item(span = { GridItemSpan(maxLineSpan) }) {
            Text("No free films match. Try another spelling or folder.", color = Muted,
                modifier = Modifier.padding(vertical = 24.dp))
        }
        if (showFilms) items(list, key = { it.id }) { f -> FreeCard(f, tv, isNew = f.published > now - WEEK) { play(ctx, f.id, f.name) } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Films play right here in Albin Thirai through YouTube's official player, from the rights-holder's own upload, free with ads. " +
                "Albin Thirai follows only official studio channels, so new films appear here by themselves.",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

/** "‹ Back   Folders › Malayalam › 1985" */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Crumbs(lang: Lang, year: Int?, tv: Boolean, onTop: () -> Unit, onLang: () -> Unit) {
    FlowRow(verticalArrangement = Arrangement.Center) {
        OutlinedButton(onClick = { if (year != null) onLang() else onTop() }, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Text("‹  Back", maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onTop) { Text("Folders", color = Muted, maxLines = 1) }
        Text("›", color = Muted, modifier = Modifier.align(Alignment.CenterVertically))
        TextButton(onClick = onLang, enabled = year != null) {
            Text(lang.label, color = if (year != null) Muted else Marigold, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (year != null) {
            Text("›", color = Muted, modifier = Modifier.align(Alignment.CenterVertically))
            Text(if (year == 0) "Year not known" else "$year", color = Marigold, fontWeight = FontWeight.Bold, maxLines = 1,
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
        if (title.isNotEmpty()) Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = if (tv) 18.sp else 15.sp, modifier = Modifier.padding(top = 6.dp))
        Text(count, color = Muted, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = if (title.isEmpty()) 6.dp else 0.dp))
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
