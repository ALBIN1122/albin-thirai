package com.thirai.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/** Palettes after hand-painted Kollywood banners: sky top, sky bottom, sun, land, title ink. */
private val PALETTES = listOf(
    listOf(0xFF8E1426, 0xFFE0532F, 0xFFF2A900, 0xFF3A0610, 0xFFFFF6E6),
    listOf(0xFF0E3B5C, 0xFF2E86AB, 0xFFF6D365, 0xFF071E30, 0xFFFFFFFF),
    listOf(0xFF1F1147, 0xFFB33F62, 0xFFF9C80E, 0xFF0C0623, 0xFFFFF1D6),
    listOf(0xFF0B5D3B, 0xFF7FB069, 0xFFFFE066, 0xFF05301E, 0xFFFFFBEA),
    listOf(0xFF3D1308, 0xFFC0662B, 0xFFFFD166, 0xFF1C0904, 0xFFFFF3DC),
    listOf(0xFF241E4E, 0xFF5B4E9C, 0xFFFF8C42, 0xFF110D29, 0xFFFFEFE0),
    listOf(0xFF5A0F2E, 0xFFD7263D, 0xFFFBD87F, 0xFF2B0616, 0xFFFFFFFF),
    listOf(0xFF113537, 0xFF37505C, 0xFFE8C547, 0xFF061A1B, 0xFFF4F1DE),
).map { p -> p.map { Color(it) } }

fun paletteOf(m: Movie): List<Color> = PALETTES[(m.id.hashCode() and 0x7fffffff) % PALETTES.size]

@Composable
fun Poster(m: Movie, modifier: Modifier = Modifier, titleSize: TextUnit = 18.sp, showEnglish: Boolean = true) {
    val pal = remember(m.id) { paletteOf(m) }
    // Long Tamil words get a smaller size so they are never broken in the middle of a word.
    val longest = m.tamil.split(' ').maxOf { it.length }
    val size = titleSize * (7f / longest).coerceIn(0.62f, 1f)
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) { drawPoster(m, pal) }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, pal[3].copy(alpha = .92f))))
                .padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 10.dp)
        ) {
            Text(m.tamil, color = pal[4], fontSize = size, fontWeight = FontWeight.Black,
                lineHeight = size * 1.2f, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (showEnglish && m.tamil != m.title) {
                Text(m.title, color = pal[2], fontSize = titleSize * .62f, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(m.year.toString(), color = pal[4].copy(alpha = .85f), fontSize = titleSize * .6f,
            fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
    }
}

private fun DrawScope.drawPoster(m: Movie, pal: List<Color>) {
    val w = size.width
    val h = size.height
    var seed = (m.id.hashCode().toLong() and 0x7fffffff) + 7
    fun rnd(): Float { seed = seed * 16807 % 2147483647; return (seed % 10000) / 10000f }

    drawRect(Brush.verticalGradient(listOf(pal[0], pal[1])))

    // Sun / moon with a halo
    val sun = Offset(w * (.25f + rnd() * .5f), h * (.2f + rnd() * .15f))
    val r = w * (.2f + rnd() * .12f)
    drawCircle(pal[2].copy(alpha = .18f), r * 1.7f, sun)
    drawCircle(pal[2], r, sun)

    val horizon = h * .62f
    when (m.genres.first()) {
        "Action", "Sports" -> { // rays burst from the sun
            for (i in 0 until 14) {
                val a = (i / 14f) * 6.283f + rnd() * .1f
                val p = Path().apply {
                    moveTo(sun.x, sun.y)
                    lineTo(sun.x + cos(a) * w * 1.5f, sun.y + sin(a) * w * 1.5f)
                    lineTo(sun.x + cos(a + .12f) * w * 1.5f, sun.y + sin(a + .12f) * w * 1.5f)
                    close()
                }
                drawPath(p, pal[2].copy(alpha = .14f))
            }
            hills(pal[3], horizon, ::rnd)
        }
        "Romance" -> waves(pal, horizon, ::rnd)
        "Crime", "Thriller" -> city(pal[3], horizon, ::rnd)
        "Sci-fi" -> {
            for (i in 0 until 9) drawCircle(pal[4].copy(alpha = .25f), r * (1.3f + i * .35f), sun,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
            city(pal[3], horizon, ::rnd)
        }
        "Period" -> { temple(pal[3], horizon); hills(pal[3], horizon + h * .05f, ::rnd) }
        else -> hills(pal[3], horizon, ::rnd)
    }

    // Halftone print texture
    val step = w / 26f
    var y = 0f
    var row = 0
    while (y < h) {
        var x = if (row % 2 == 0) 0f else step / 2
        while (x < w) { drawCircle(Color.Black.copy(alpha = .07f), step * .18f, Offset(x, y)); x += step }
        y += step; row++
    }
}

private fun DrawScope.hills(c: Color, base: Float, rnd: () -> Float) {
    val w = size.width; val h = size.height
    for (layer in 0..1) {
        val p = Path().apply {
            moveTo(0f, base + layer * h * .06f)
            var x = 0f
            while (x < w) {
                val nx = x + w * (.25f + rnd() * .2f)
                quadraticTo((x + nx) / 2, base - h * (.06f + rnd() * .1f) + layer * h * .08f, nx, base + layer * h * .06f)
                x = nx
            }
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(p, if (layer == 0) c.copy(alpha = .6f) else c)
    }
}

private fun DrawScope.waves(pal: List<Color>, base: Float, rnd: () -> Float) {
    val w = size.width; val h = size.height
    drawRect(pal[3], Offset(0f, base), Size(w, h - base))
    for (i in 0 until 6) {
        val y = base + i * h * .05f
        val p = Path().apply {
            moveTo(0f, y)
            var x = 0f
            val seg = w / 4
            while (x < w) { quadraticTo(x + seg / 2, y - h * .02f, x + seg, y); x += seg }
        }
        drawPath(p, pal[2].copy(alpha = .5f - i * .07f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))
    }
    rnd()
}

private fun DrawScope.city(c: Color, base: Float, rnd: () -> Float) {
    val w = size.width; val h = size.height
    var x = -w * .05f
    while (x < w) {
        val bw = w * (.08f + rnd() * .1f)
        val bh = h * (.08f + rnd() * .22f)
        drawRect(c.copy(alpha = .85f), Offset(x, base - bh), Size(bw, bh + 2f))
        x += bw * (.85f + rnd() * .2f)
    }
    drawRect(c, Offset(0f, base), Size(w, h - base))
}

private fun DrawScope.temple(c: Color, base: Float) {
    val w = size.width; val h = size.height
    val cx = w * .72f
    var tw = w * .34f
    var y = base
    for (i in 0 until 6) { // stepped gopuram tiers
        val th = h * .045f
        drawRect(c, Offset(cx - tw / 2, y - th), Size(tw, th + 1f))
        y -= th; tw *= .82f
    }
    drawCircle(c, tw * .35f, Offset(cx, y - tw * .2f))
}
