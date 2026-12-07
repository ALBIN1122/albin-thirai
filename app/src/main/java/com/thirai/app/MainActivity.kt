package com.thirai.app

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private val Ground = Color(0xFF1A0A0D)
private val Panel = Color(0xFF2A1216)
private val Crimson = Color(0xFF8E1426)
private val Marigold = Color(0xFFF2A900)
private val Jasmine = Color(0xFFFFF6E6)
private val Muted = Color(0xFFD9C3B8)

private val Scheme = darkColorScheme(
    primary = Marigold, onPrimary = Color(0xFF2A1700),
    secondary = Crimson, onSecondary = Jasmine,
    background = Ground, onBackground = Jasmine,
    surface = Panel, onSurface = Jasmine, onSurfaceVariant = Muted,
    surfaceVariant = Panel, outline = Color(0xFF6E4A4F),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(applicationContext)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        FreeRepo.schedule(applicationContext)
        setContent { FitText { MaterialTheme(colorScheme = Scheme) { App(store, intent.getIntExtra("tab", 0), intent.getStringExtra("film"), intent.getStringExtra("folder"), intent.getIntExtra("year", -1).takeIf { it >= 0 }); if (!CrashReport()) UpdatePrompt() } } }
    }
}

private fun isTv(ctx: Context): Boolean =
    (ctx.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType ==
        Configuration.UI_MODE_TYPE_TELEVISION

/** Scale and ring on D-pad focus, so the TV remote always shows where it is. */
@Composable
private fun Modifier.focusCard(shape: RoundedCornerShape, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.06f else 1f, label = "focus")
    return this
        .scale(s)
        .border(if (focused) BorderStroke(3.dp, Marigold) else BorderStroke(0.dp, Color.Transparent), shape)
        .clip(shape)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}

@Composable
fun App(store: Store, startTab: Int = 0, startFilm: String? = null, startFolder: String? = null, startYear: Int? = null) {
    val tv = isTv(LocalContext.current)
    var open by rememberSaveable { mutableStateOf(startFilm) }
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var query by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var decade by rememberSaveable { mutableStateOf<Int?>(null) }
    val gutter = if (tv) 48.dp else 16.dp
    val ctx = LocalContext.current
    val repo = remember { FreeRepo.get(ctx) }
    // New films: checked when the app opens or comes back to the screen, at most once an hour,
    // on top of the background check every 6 hours.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            if (System.currentTimeMillis() - repo.lastSync.longValue > 3600_000L) runCatching { repo.refresh() }
        }
    }

    Surface(Modifier.fillMaxSize(), color = Ground) {
        val movie = MOVIES.firstOrNull { it.id == open }
        if (movie != null) {
            BackHandler { open = null }
            Detail(movie, store, repo, tv, gutter, onOpen = { open = it }, onBack = { open = null })
            return@Surface
        }

        if (tab == 0) {
            FreeScreen(repo, tv, gutter, startFolder, startYear) {
                Header(tab, tv, store, repo, onTab = { tab = it }, onSurprise = {
                    repo.films.value.randomOrNull()?.let { play(ctx, it.id, it.name) }
                })
            }
            return@Surface
        }

        val list = when (tab) {
            2 -> MOVIES.filter { it.id in store.watchlist.value }
            3 -> MOVIES.filter { it.id in store.watched.value }
            else -> MOVIES.filter { m ->
                (genre == null || genre in m.genres) &&
                    (decade == null || m.year / 10 * 10 == decade) &&
                    (query.isBlank() || listOf(m.title, m.tamil, m.director, m.music, m.cast.joinToString())
                        .any { it.contains(query.trim(), ignoreCase = true) })
            }.sortedByDescending { it.year }
        }
        val filtering = genre != null || decade != null || query.isNotBlank()
        val featured = remember { MOVIES[LocalDate.now().dayOfYear % MOVIES.size] }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (tv) 150.dp else 108.dp),
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(start = gutter, end = gutter, top = if (tv) 24.dp else 8.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(if (tv) 20.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (tv) 24.dp else 14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Header(tab, tv, store, repo, onTab = { tab = it }, onSurprise = { open = MOVIES.random().id })
            }
            if (tab == 1) {
                if (!filtering) item(span = { GridItemSpan(maxLineSpan) }) {
                    Featured(featured, tv, store) { open = featured.id }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Filters(query, genre, decade, tv,
                        onQuery = { query = it },
                        onGenre = { genre = if (genre == it) null else it },
                        onDecade = { decade = if (decade == it) null else it },
                        onClear = { query = ""; genre = null; decade = null })
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    when (tab) {
                        2 -> "To watch · ${list.size}"
                        3 -> "Seen · ${list.size}"
                        else -> if (filtering) "${list.size} of ${MOVIES.size} films" else "All films · newest first"
                    },
                    fontSize = if (tv) 22.sp else 18.sp, fontWeight = FontWeight.Bold,
                )
            }
            if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    when (tab) {
                        2 -> "Your watchlist is empty. Open any film and choose “Add to watchlist”."
                        3 -> "Nothing marked as seen yet. Rate a film or mark it watched to see it here."
                        else -> "No films match. Try another spelling, or clear the filters."
                    },
                    color = Muted, modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            items(list, key = { it.id }) { m -> Card(m, store, tv) { open = m.id } }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Posters are generated artwork. Films marked “Watch free” play free inside the app.",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(tab: Int, tv: Boolean, store: Store, repo: FreeRepo, onTab: (Int) -> Unit, onSurprise: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Logo(tv, Modifier.weight(1f))
            OutlinedButton(onClick = onSurprise, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text("Surprise", maxLines = 1, softWrap = false)
            }
        }
        val labels = listOf(if (repo.loading.value) "Watch free" else "Watch free (${repo.films.value.size})", "Classics", "Watchlist (${store.watchlist.value.size})",
            "Seen (${store.watched.value.size})")
        // Wraps onto a second line on narrow screens instead of running off the edge.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                FilterChip(selected = tab == i, onClick = { onTab(i) }, label = { Text(l, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Crimson, selectedLabelColor = Jasmine))
            }
        }
    }
}

/** Wordmark: the gold "A" disc from the app icon, then ALBIN THIRAI with a gold gradient, Tamil name beneath. */
@Composable
private fun Logo(tv: Boolean, modifier: Modifier = Modifier) {
    val narrow = LocalConfiguration.current.screenWidthDp < 380
    val disc = if (tv) 64.dp else if (narrow) 40.dp else 46.dp
    val big = if (tv) 34.sp else if (narrow) 16.sp else 22.sp
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (tv) 16.dp else 10.dp)) {
        Box(
            Modifier.size(disc).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFFC93C), Marigold, Color(0xFFC98600))))
                .border(2.dp, Jasmine.copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("A", color = Color(0xFF3A0A12), fontWeight = FontWeight.Black, fontSize = big * 1.15f, lineHeight = big * 1.15f)
        }
        Column {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Jasmine)) { append("ALBIN ") }
                    withStyle(SpanStyle(brush = Brush.horizontalGradient(listOf(Color(0xFFFFD45C), Marigold, Color(0xFFE07A1F))))) {
                        append("THIRAI")
                    }
                },
                fontSize = big, lineHeight = big * 1.15f, fontWeight = FontWeight.Black, letterSpacing = if (narrow) 1.sp else 2.sp,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
            Text(if (narrow) "ஆல்பின் திரை" else "ஆல்பின் திரை  ·  Tamil & Malayalam", color = Muted, fontSize = if (tv) 17.sp else 12.sp,
                letterSpacing = .5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Featured(m: Movie, tv: Boolean, store: Store, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    // Height follows the text, so nothing is cut off at large text sizes or on narrow phones.
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Crimson).focusCard(shape, onOpen),
    ) {
        Poster(m, Modifier.width(if (tv) 200.dp else 112.dp).aspectRatio(2f / 3f), titleSize = if (tv) 22.sp else 14.sp,
            showEnglish = false)
        Column(Modifier.weight(1f).padding(if (tv) 28.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Today's pick", color = Marigold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(m.title, fontSize = if (tv) 40.sp else 24.sp, fontWeight = FontWeight.Black, lineHeight = if (tv) 42.sp else 26.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${m.year} · ${m.director}", color = Jasmine.copy(alpha = .85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.synopsis, color = Jasmine, fontSize = if (tv) 18.sp else 14.sp, maxLines = 4,
                overflow = TextOverflow.Ellipsis)
            if (m.id in store.watchlist.value) Text("On your watchlist", color = Marigold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Filters(
    query: String, genre: String?, decade: Int?, tv: Boolean,
    onQuery: (String) -> Unit, onGenre: (String) -> Unit, onDecade: (Int) -> Unit, onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query, onValueChange = onQuery, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search title, தமிழ், director, actor, composer") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = if (tv) Modifier.widthIn(max = 560.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
        )
        val chip = FilterChipDefaults.filterChipColors(selectedContainerColor = Marigold, selectedLabelColor = Color(0xFF2A1700))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GENRES) { g -> FilterChip(genre == g, { onGenre(g) }, { Text(g) }, colors = chip) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DECADES) { d -> FilterChip(decade == d, { onDecade(d) }, { Text("${d}s") }, colors = chip) }
            if (genre != null || decade != null || query.isNotBlank()) item {
                TextButton(onClick = onClear) { Text("Clear filters") }
            }
        }
    }
}

@Composable
private fun Card(m: Movie, store: Store, tv: Boolean, width: Dp? = null, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(if (width != null) Modifier.width(width) else Modifier) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).focusCard(shape, onOpen)) {
            Poster(m, Modifier.fillMaxSize(), titleSize = if (tv) 18.sp else 15.sp, showEnglish = false)
            val badge = when {
                store.ratings[m.id] != null -> "★".repeat(store.ratings[m.id]!!)
                m.id in store.watched.value -> "Seen"
                m.id in store.watchlist.value -> "To watch"
                else -> null
            }
            if (badge != null) Text(badge, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A1700),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    .background(Marigold, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Text(m.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = if (tv) 16.sp else 14.sp, modifier = Modifier.padding(top = 6.dp))
        Text("${m.year} · ${m.genres.first()}", color = Muted, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun Detail(m: Movie, store: Store, repo: FreeRepo, tv: Boolean, gutter: Dp, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(m.id) { if (tv) runCatching { first.requestFocus() } }
    val related = (MOVIES.filter { it.id != m.id && it.director == m.director } +
        MOVIES.filter { it.id != m.id && it.genres.intersect(m.genres.toSet()).isNotEmpty() })
        .distinct().take(10)

    val ctx = LocalContext.current
    val free = repo.films.value.firstOrNull { it.lang == Lang.TA && norm(it.name) == norm(m.title) }
    val info: @Composable ColumnScope.() -> Unit = {
        Text(m.tamil, color = Marigold, fontSize = if (tv) 26.sp else 22.sp, fontWeight = FontWeight.Bold)
        Text(m.title, fontSize = if (tv) 48.sp else 32.sp, fontWeight = FontWeight.Black, lineHeight = if (tv) 50.sp else 34.sp)
        Text("${m.year} · ${m.genres.joinToString(" · ")}", color = Muted)
        Text(m.synopsis, fontSize = if (tv) 20.sp else 17.sp, lineHeight = if (tv) 30.sp else 26.sp,
            modifier = Modifier.padding(vertical = 8.dp).widthIn(max = 680.dp))
        Fact("Director", m.director); Fact("Music", m.music); Fact("Starring", m.cast.joinToString(", "))
        Spacer(Modifier.height(12.dp))
        if (free != null) {
            Button(onClick = { play(ctx, free.id, m.title) }, modifier = Modifier.padding(bottom = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Crimson, contentColor = Jasmine)) {
                Text("▶  Watch free")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val onList = m.id in store.watchlist.value
            Button(onClick = { store.toggleWatchlist(m.id) }, modifier = Modifier.focusRequester(first)) {
                Text(if (onList) "On watchlist ✓" else "Add to watchlist")
            }
            OutlinedButton(onClick = { store.toggleWatched(m.id) }) {
                Text(if (m.id in store.watched.value) "Seen ✓" else "Mark as seen")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text("Your rating", color = Muted, modifier = Modifier.padding(end = 4.dp))
            val r = store.ratings[m.id] ?: 0
            for (i in 1..5) TextButton(onClick = { store.rate(m.id, i) }, contentPadding = PaddingValues(4.dp),
                modifier = Modifier.size(48.dp)) {
                Text("★", fontSize = 26.sp, color = if (i <= r) Marigold else Color(0xFF6E4A4F))
            }
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = gutter, vertical = if (tv) 28.dp else 8.dp)) {
        TextButton(onClick = onBack) { Text("← Back") }
        // TV, tablets and phones on their side: poster beside the details. Upright phones: poster on top.
        val wide = tv || LocalConfiguration.current.screenWidthDp >= 600
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(if (tv) 40.dp else 24.dp)) {
                Poster(m, Modifier.width(if (tv) 280.dp else 200.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)),
                    titleSize = if (tv) 26.sp else 20.sp)
                Column(Modifier.weight(1f), content = info)
            }
        } else {
            Poster(m, Modifier.fillMaxWidth(.62f).widthIn(max = 280.dp).aspectRatio(2f / 3f).align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(14.dp)), titleSize = 24.sp)
            Spacer(Modifier.height(16.dp))
            Column(content = info)
        }
        if (related.isNotEmpty()) {
            Text("More like this", fontWeight = FontWeight.Bold, fontSize = if (tv) 22.sp else 18.sp,
                modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(if (tv) 20.dp else 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                items(related, key = { it.id }) { r -> Card(r, store, tv, width = if (tv) 150.dp else 112.dp) { onOpen(r.id) } }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(label, color = Muted, modifier = Modifier.width(88.dp))
        Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

/**
 * Follows the phone's text size, but only up to 1.15x: beyond that, titles and buttons stop fitting
 * on narrow screens. Everything still scales with the phone's display size.
 */
@Composable
private fun FitText(content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(d.density, minOf(d.fontScale, 1.15f)),
        content = content,
    )
}
