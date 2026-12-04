package com.thirai.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Official YouTube channels of Tamil studios, TV networks and licensed distributors that post
 * complete films for free. Only these are followed, so pirate re-uploads never get in.
 */
val CHANNELS = linkedMapOf(
    // Studios and distributors
    "UCA7gwgLgmCZ8DSmdf2bhb8g" to "Lyca Productions",
    "UChtEvBpe2GQkVzzxvMLLUHA" to "AP International",
    "UCGjn3ZbkkNcQaj00qwJ0DYQ" to "Ayngaran",
    "UCx90XU2NsIhcc-XR3mlzv8A" to "Rajshri Tamil",
    "UCtuUyCytM25kpL4iu5pv8fQ" to "Raj Video Vision",
    "UCWSO_FLordH7r8rGgMYtB2w" to "Pyramid Talkies",
    "UCfJBF0qXQbr7UfpbH0fAkzA" to "NH Studioz Tamil",
    "UC4cQ8NR0-bhR9XatCr_LN6w" to "Super Good Films",
    "UCm0f8ouEfjHWo7nIHpmub8A" to "NIC Arts",
    "UCmoT4hvsJVFe1xcaCJAP_2w" to "Eros Universe Tamil",
    "UCnS5MV3PRAgTGu2Y2DdGhfQ" to "Eros Universe South",
    "UCJMrLeR-WZmwmYX-WLBiFKg" to "United India Exporters",
    "UCI4NUaIMk14z09i7cOj21HQ" to "Shemaroo Tamil",
    "UCM5Mdndebnhub-s4zCpZJgw" to "Divo Movies",
    "UCnby3Y8HVJ6OQMGIJ-2xegw" to "Thirrupathi Brothers",
    "UCdbalkQDqCcOsYG5c4L8TAw" to "Sathya Jyothi Films",
    "UCIPFw_SySVaYuOdI9Ym0KvA" to "Saina Kollywood Movies",
    "UCSgsw5jWBILuflPSMv0AscQ" to "Sri Balaji Tamil Movies",
    // TV networks and streaming services
    "UCo6XUuu19Kh1WCorvh-3vQA" to "Raj Television",
    "UCkWOEJUCEDWJCA6YAluDCNg" to "Polimer TV",
    "UCK-VqZSMAUhgkMnZADVBGaA" to "Jaya TV",
    "UC8-dWVwoMQNOqIdW04mIHPQ" to "KalaignarTV Movies",
    "UCcHFqzVQRM06U6OX8JDdBDA" to "Sun NXT Free Movies",
    "UCQmxcMxjYcBM5Pel4qUW2hA" to "Sony LIV Tamil",
    "UCqyZfPcrNtfbpmygFSRj-_A" to "aha Tamil",
    "UCU-zzrSSBZOEbREnsG_wcjA" to "Tentkotta",
    // Classic-film libraries
    "UCFh0pybh9qQzw5iLKFFhqAw" to "Kavithalayaa",
    "UCeT7ikNru4wEoMJR6r6tCOg" to "AVM Productions",
    "UCfrnAqHP9ycGRMCpeoT88lQ" to "Video Park Tamil",
    "UCElkDDgJu6Jaa9TCdefVrJg" to "Bicstol",
    "UCO7oJs9vrfYIN_rDYjlN7Ig" to "Ultra Cinema",
    "UCz4QOFDtw6LefH6UbQjJpxg" to "Shree Raajalakshmi Films",
    "UCPV4fSRAUBQgpEAFemRrfcQ" to "NH Tamil Movies",
    "UCCPzQAtMs8JbfeCS9Iq2RHg" to "Pyramid Comedy Clips",
    "UCI4kPJWMQ0ZxwxBu9u9o7rQ" to "RJS Movies",
    "UCGojEpvkmAuzEE1qi2Z0qbA" to "RJS Screens",
    "UCaxpOAxtyzYrAtG9Vs3f2Yw" to "RJS Entertainment",
)

/** Channels that also post films in other languages: only titles that say Tamil are taken. */
private val MIXED = setOf("Eros Universe South")

private val FULL = Regex("(?i)\\b(full|complete)\\b.{0,16}\\b(movie|film)|\\btamil\\s+(superhit\\s+|classic\\s+|old\\s+)?(movie|film)\\b|திரைப்படம்")
private val NOT_A_FILM = Regex("(?i)\\b(trailer|teaser|promo|scenes?|clips?|songs?|jukebox|glimpse|review|interview|episode|serial|making|bgm|shorts)\\b")
private val OTHER_LANG = Regex("(?i)\\b(telugu|hindi|kannada|malayalam|bhojpuri|marathi|bengali)\\b|[\\u0900-\\u097F\\u0C00-\\u0D7F]")
private val SAYS_TAMIL = Regex("(?i)\\btamil\\b|[\\u0B80-\\u0BFF]")

/** A full-length film in Tamil (original or dubbed), judged from its YouTube title. */
fun isTamilFullFilm(title: String, channel: String, vetted: Boolean = false): Boolean {
    if (!vetted && (!FULL.containsMatchIn(title) || NOT_A_FILM.containsMatchIn(title))) return false
    val tamil = SAYS_TAMIL.containsMatchIn(title)
    if (channel in MIXED && !tamil) return false
    return tamil || !OTHER_LANG.containsMatchIn(title)
}
private val TAMIL_CHARS = Regex("[\\u0B80-\\u0BFF]")
private val PROMO = Regex("(?i)\\b(movie|film|watch free|tamil|hd|4k|lyca|divo|kalaignar|sun nxt|uie|tentkotta|eros|saina|subtitles?|blockbuster|super ?hit)\\b|^\\(?\\d{4}\\)?$")

/** Strips "Full Movie", "4K", "(2013)", "Super Hit Action Movie" and the like from a title part. */
private fun clean(s: String): String = s
    .replace(Regex("(?i)^.*?\\b(super\\s*hit|blockbuster)\\b.*?\\bmovie\\b"), "")
    .replace(Regex("(?i)(\\btamil\\s+)?\\b(full|complete)\\b.*$"), "")
    .replace(Regex("[\\p{So}\\uFE0F\\u200D]|\\p{Cs}"), "")
    .replace(Regex("(?i)\\[.*?\\]|\\(.*?\\)|\\{.*?\\}|\\b4k\\b|\\bhd\\b"), "")
    .trim(' ', '-', ':', '|', '–', ',')

private val YEAR = Regex("\\b(19[4-9]\\d|20[0-3]\\d)\\b")

data class FreeFilm(
    val id: String,
    val raw: String,
    val channel: String,
    val length: String,
    val published: Long, // 0 when unknown (films from the built-in starter list)
    val added: Long,
) {
    private val parts = raw.split(Regex("\\s+[|–-]\\s+|\\s*\\|\\s*")).map { it.trim() }.filter { it.isNotEmpty() }

    val name: String = parts.firstOrNull()?.let(::clean)?.takeIf { it.length > 1 } ?: raw.take(40)

    val tamil: String? = (parts.drop(1).firstOrNull { TAMIL_CHARS.containsMatchIn(it) }
        ?: name.takeIf { TAMIL_CHARS.containsMatchIn(it) })?.let(::clean)?.takeIf { it.isNotEmpty() && it.length < 40 }

    val year: Int? = YEAR.find(raw)?.value?.toInt()

    /** The rest of the title: usually cast, director and genre, minus promo words. */
    val credits: String = parts.drop(1)
        .filterNot { TAMIL_CHARS.containsMatchIn(it) || PROMO.containsMatchIn(it) || it.equals(channel, true) || it.length < 3 }
        .joinToString(" · ")

    val thumb get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"

    fun toJson() = JSONObject().put("v", id).put("t", raw).put("c", channel).put("len", length)
        .put("p", published).put("a", added)
}

class FreeRepo private constructor(private val ctx: Context) {
    private val cache = File(ctx.filesDir, "free_films.json")
    private val prefs = ctx.getSharedPreferences("thirai", Context.MODE_PRIVATE)
    private val lock = Mutex()

    val films = mutableStateOf(load())
    val lastSync = mutableLongStateOf(prefs.getLong("lastSync", 0))
    val syncing = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)

    /** Films started in the player, most recent first, with how far through each one is (0..1). */
    val recent = mutableStateOf(prefs.getString("recent", "")!!.split(",").filter { it.isNotEmpty() })
    val progress = mutableStateOf(recent.value.associateWith { prefs.getFloat("prog_$it", 0f) })

    /** Where to start: the saved position, unless the film was nearly finished. */
    fun resumeAt(id: String): Int = prefs.getInt("pos_$id", 0)

    fun markOpened(id: String) {
        recent.value = (listOf(id) + recent.value.filter { it != id }).take(30)
        prefs.edit().putString("recent", recent.value.joinToString(",")).apply()
    }

    fun savePosition(id: String, sec: Double, duration: Double) {
        val done = duration > 0 && sec > duration - 180
        val frac = if (done) 1f else (sec / duration).toFloat().coerceIn(0f, 1f)
        prefs.edit().putInt("pos_$id", if (done || sec < 30) 0 else sec.toInt()).putFloat("prog_$id", frac).apply()
        progress.value = progress.value + (id to frac)
        if (done) {
            recent.value = recent.value.filter { it != id }
            prefs.edit().putString("recent", recent.value.joinToString(",")).apply()
        }
    }

    // One odd entry is skipped rather than losing the whole list.
    private fun parse(a: JSONArray, now: Long) = (0 until a.length()).mapNotNull { i ->
        runCatching {
            val o = a.getJSONObject(i)
            FreeFilm(o.getString("v"), o.getString("t"), o.getString("c"), o.optString("len"),
                o.optLong("p"), o.optLong("a", now))
        }.getOrNull()
    }

    private fun load(): List<FreeFilm> {
        val seed = runCatching {
            parse(JSONArray(ctx.assets.open("free_seed.json").bufferedReader().readText()), 0)
        }.map { l -> l.filter { isTamilFullFilm(it.raw, it.channel, vetted = it.length.isNotEmpty()) } }.getOrDefault(emptyList())
        val saved = runCatching { parse(JSONArray(cache.readText()), 0) }.getOrDefault(emptyList())
        val ids = saved.map { it.id }.toSet()
        return sort(saved + seed.filter { it.id !in ids })
    }

    /** Newest first, and one card per film per channel (studios often upload the same film twice). */
    private fun sort(l: List<FreeFilm>) = l.sortedWith(compareByDescending<FreeFilm> { it.published }.thenByDescending { it.added })
        .distinctBy { it.channel + "/" + it.name.lowercase().filter(Char::isLetterOrDigit) }

    /** Reads every channel's public feed and keeps any new full-length Tamil film. */
    suspend fun refresh(): Int = lock.withLock {
        syncing.value = true
        error.value = null
        val now = System.currentTimeMillis()
        val known = films.value.associateBy { it.id }.toMutableMap()
        var added = 0
        var failures = 0
        withContext(Dispatchers.IO) {
            for ((cid, name) in CHANNELS) {
                val xml = runCatching { fetch("https://www.youtube.com/feeds/videos.xml?channel_id=$cid") }.getOrNull()
                if (xml == null) { failures++; continue }
                for (e in parseFeed(xml)) {
                    if (!isTamilFullFilm(e.second, name)) continue
                    val old = known[e.first]
                    if (old == null) added++
                    known[e.first] = runCatching {
                        FreeFilm(e.first, e.second, name, old?.length ?: "", e.third, old?.added ?: now)
                    }.getOrNull() ?: continue
                }
            }
        }
        if (failures == CHANNELS.size) {
            error.value = "Couldn't reach YouTube. New films will be checked again later."
        } else {
            val list = sort(known.values.toList())
            films.value = list
            runCatching { cache.writeText(JSONArray(list.map { it.toJson() }).toString()) }
            lastSync.longValue = now
            prefs.edit().putLong("lastSync", now).apply()
        }
        syncing.value = false
        added
    }

    private fun fetch(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "Thirai/1.0 (Android)")
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    private fun parseFeed(xml: String): List<Triple<String, String, Long>> {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
            val e = m.groupValues[1]
            val id = Regex("<yt:videoId>(.*?)</yt:videoId>").find(e)?.groupValues?.get(1) ?: return@mapNotNull null
            val title = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(e)?.groupValues?.get(1)?.unescape()
                ?: return@mapNotNull null
            val pub = Regex("<published>(.*?)</published>").find(e)?.groupValues?.get(1)
                ?.let { runCatching { fmt.parse(it.take(19))?.time }.getOrNull() } ?: 0L
            Triple(id, title, pub)
        }.toList()
    }

    private fun String.unescape() = replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">")

    companion object {
        @Volatile private var inst: FreeRepo? = null
        fun get(ctx: Context) = inst ?: synchronized(this) { inst ?: FreeRepo(ctx.applicationContext).also { inst = it } }

        /** Checks for new films twice a day in the background, with no action from the viewer. */
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            runCatching { WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("free-films", ExistingPeriodicWorkPolicy.KEEP, req) }
        }
    }
}

class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = runCatching { FreeRepo.get(applicationContext).refresh() }
        .fold({ Result.success() }, { Result.retry() })
}

/** Plays the film inside Thirai, in its own full-screen player. */
fun play(ctx: Context, id: String, title: String) {
    ctx.startActivity(Intent(ctx, PlayerActivity::class.java)
        .putExtra("id", id).putExtra("title", title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Fallback for the few films whose owners turned off playback outside YouTube. */
fun openInYouTube(ctx: Context, id: String) {
    val app = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$id")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { ctx.startActivity(app) } catch (_: ActivityNotFoundException) {
        try { ctx.startActivity(web) } catch (_: ActivityNotFoundException) { }
    }
}
