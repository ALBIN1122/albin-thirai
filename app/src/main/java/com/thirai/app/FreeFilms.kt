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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
 * Official YouTube channels of Tamil and Malayalam studios, TV networks and licensed distributors that post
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
    // Malayalam studios and distributors
    "UCrtwzlQDYRs4vReNd_Ro91w" to "Millennium Cinemas",
    "UCeM3IXubMXTH3LdsMQ3VAhw" to "Saina Movies",
    "UCN8O3J_z9fdoF1xrYK89uOQ" to "Matinee Now",
    "UCCylGvN1jEnQ3dB4iajSMCA" to "Speed Audio & Video",
    "UCvDuMJoxQQDjOGyNVinvO2w" to "Speed Mammootty Movies",
    "UC4QzHi13GWur9dX-nE7_ebQ" to "Online Movies",
    "UCan_VmVc_Bw6gGZzT-CgShg" to "Malayalam Movie House",
    "UCVgAX4cKkI3VhYtVmHUBASg" to "Music Zone Movies",
    "UCqlDKUG6BMI1RS5SILuue-g" to "Malayalam Latest Movies",
    "UC8By4wqKBbSZ8mAfc3UVuIw" to "Mollywood Movies",
    "UCPKJnVrqHvxbQJkzgO71C7A" to "Film Library",
    "UClUOQNymqPyWKgPM2xAJOpg" to "Chiriyo Chiri",
    "UCVLeKfBcxBGLC3ZO1bEn-VQ" to "Sree Movies",
    "UCee0BVDd1FOlEAVjpvfRgcw" to "SME Malayalam Movies",
    "UC7wr_pLs8KVXkkXWZxHLR0A" to "East Coast",
    "UC3tiCRbv_yT7IgxVc7J2djw" to "Cinema Villa",
    // More producers and distributors (added in 2.4)
    "UC_gXhnzeF5_XIFn4gx_bocg" to "Raaj Kamal Films International",
    "UClqoU3DHuKFsYCCLXUNUE1g" to "Kalaippuli S Thanu",
    "UCf4CNcRPIJM6L7B9mnpqeFQ" to "PA Art Productions",
    "UCU0PnZqMDQ0uvwacGzCX3NA" to "Suresh Productions",
    "UCT3gi1UY3O-dHW8sd_AOuYQ" to "Sun Life",
    "UCESK-e5qHVy1upS1NKu3WjQ" to "Zee Movies Tamil",
    "UC49fGmz1Dj5Pk_avnat8KnA" to "AE On Demand",
    "UCBrwDaAUGlzzqYd8BYofvWQ" to "APN Films",
    "UCOpUWgNJq1kUlB3Z5KM7X-A" to "Vision Time Tamil",
    "UCnOfl8ZOfBPkYTdXXt4Jj9Q" to "RJS Cinemas",
    "UCyLLK748o-lAysoC1rt-17w" to "Tamil Movieplex",
    "UCMeSaGjnpM_l8l7M7A8w0BQ" to "SpeedTamil Online Movies",
    "UCy5hbdEBeIYC9Tya56Idxog" to "Movie World Tamil Movies",
    "UC-y6ddbfjQiKV43LVfOKiMw" to "Central Talkies",
    "UCMOBkgigt10KO7dwaUgxX4g" to "Movie World Malayalam Movies",
    "UCt_NL5E_8-ma9qCrZT1-p7Q" to "Movie World Cinemas",
    "UCM8Qzy5gUqqr8witScJwQRg" to "Wilson Videos",
    "UC8hEfp6MPMfgfGJLhhNePtw" to "SM Sree Movies",
    "UCd2MhKpqYpovImh6LbwI80w" to "Scube Films",
    "UCPUMz-HWX7zrj-KI5x2bx1Q" to "Millennium Entertainment",
)

/** The languages the app offers, each shown as its own folder. */
enum class Lang(val label: String, val native: String) {
    TA("Tamil", "தமிழ்"), ML("Malayalam", "മലയാളം")
}

/** Channels whose films are in Malayalam. Every other channel is Tamil, except the mixed ones. */
private val MALAYALAM = setOf("Millennium Cinemas", "Saina Movies", "Matinee Now", "Speed Audio & Video",
    "Speed Mammootty Movies", "Online Movies", "Malayalam Movie House", "Music Zone Movies", "Malayalam Latest Movies",
    "Mollywood Movies", "Film Library", "Chiriyo Chiri", "Sree Movies", "SME Malayalam Movies", "East Coast", "Cinema Villa",
    "Central Talkies", "Movie World Malayalam Movies", "Movie World Cinemas", "Wilson Videos",
    "SM Sree Movies", "Scube Films")

/** Channels that post films in several languages: the title has to name the language. */
private val MIXED = setOf("Eros Universe South", "Suresh Productions", "Millennium Entertainment")

private val FULL = Regex("(?i)\\b(full|complete)\\b.{0,16}\\b(movie|film)|\\btamil\\s+(superhit\\s+|classic\\s+|old\\s+)?(movie|film)\\b|திரைப்படம்" +
    "|\\bmalayalam\\s+((super\\s*hit|classic|old|comedy|action|family|romantic|thriller)\\s+)*(movie|film)\\b")
private val NOT_A_FILM = Regex("(?i)\\b(trailer|teaser|promo|scenes?|clips?|songs?|jukebox|glimpse|review|interview|episode|serial|making|bgm|shorts)\\b")
private val OTHER_LANG = Regex("(?i)\\b(telugu|hindi|kannada|malayalam|bhojpuri|marathi|bengali)\\b|[\\u0900-\\u097F\\u0C00-\\u0D7F]")
private val SAYS_TAMIL = Regex("(?i)\\btamil\\b|[\\u0B80-\\u0BFF]")
private val SAYS_MALAYALAM = Regex("(?i)\\bmalayalam\\b|[\\u0D00-\\u0D7F]")
private val NOT_MALAYALAM = Regex("(?i)\\b(tamil|telugu|hindi|kannada|bhojpuri|marathi|bengali)\\b")

/** The language of a full-length film (original or dubbed), judged from its YouTube title; null if it is not one. */
fun filmLanguage(title: String, channel: String, vetted: Boolean = false): Lang? {
    if (!vetted && (!FULL.containsMatchIn(title) || NOT_A_FILM.containsMatchIn(title))) return null
    val tamil = SAYS_TAMIL.containsMatchIn(title)
    val malayalam = SAYS_MALAYALAM.containsMatchIn(title)
    return when {
        channel in MALAYALAM -> if (malayalam || !NOT_MALAYALAM.containsMatchIn(title)) Lang.ML else null
        channel in MIXED -> if (tamil) Lang.TA else if (malayalam) Lang.ML else null
        tamil || !OTHER_LANG.containsMatchIn(title) -> Lang.TA
        else -> null
    }
}

fun isTamilFullFilm(title: String, channel: String, vetted: Boolean = false) = filmLanguage(title, channel, vetted) == Lang.TA

private val TAMIL_CHARS = Regex("[\\u0B80-\\u0BFF\\u0D00-\\u0D7F]")
private val GENERIC = Regex("(?i)^((super\\s*hit|new|latest|old|classic|malayalam|tamil|comedy|action|family|romantic|thriller|political|mass|movies?|films?|full|hd|4k|uhd|enhanced|remastered|entertainer|drama|crime|suspense|horror|evergreen|dubbed|blockbuster|mohanlal|mammootty|war|devotional|mystery|adventure|fantasy|historical|musical|ultra|&|and)\\s*)+$")
/** Tamil promo phrases such as "சூப்பர்ஹிட் திரைப்படம்" ("superhit film") that are never the film's name. */
private val SCRIPT_PROMO = Regex("திரைப்படம்|சூப்பர்\\s*ஹிட்|சூப்பர்ஹிட்|ചിത്രം|സൂപ്പർ\\s*ഹിറ്റ്")
private val PROMO = Regex("(?i)\\b(movie|film|watch free|tamil|malayalam|hd|4k|lyca|divo|kalaignar|sun nxt|uie|tentkotta|eros|saina|subtitles?|blockbuster|super ?hit)\\b|^\\(?\\d{4}\\)?$")

// Built once: compiling a pattern is slow, and these run on every title (thousands at start-up).
private val LANG_TAIL = Regex("(?i)(?<=\\S)\\s+((evergreen|classic|super\\s*hit|old|new|latest)\\s+)*(malayalam|tamil)" +
    "((\\s+(dubbed|blockbuster|super\\s*hit|comedy|action|family|romantic|thriller|crime|suspense|horror|drama|classic|evergreen|movie|film|full|hd))+\\b.*|\\s*)$")
private val HIT_PREFIX = Regex("(?i)^.*?\\b(super\\s*hit|blockbuster)\\b.*?\\bmovie\\b")
private val FULL_TAIL = Regex("(?i)(\\b(tamil|malayalam)\\s+)?\\b(full|complete)\\b.*$")
private val QUALITY = Regex("(?i)\\b(4k|uhd|enhanced|remastered)\\b")
private val SYMBOLS = Regex("[\\p{So}\\uFE0F\\u200D]|\\p{Cs}")
private val BRACKETS = Regex("(?i)\\[.*?\\]|\\(.*?\\)|\\{.*?\\}|\\b4k\\b|\\bhd\\b")
private val MOVIE_TAIL = Regex("(?i)(?<=\\S)\\s+(movie|film)$")
private val PART_SPLIT = Regex("\\s+[|–-]\\s+|\\s*\\|\\s*")
private val LATIN = Regex("[A-Za-z]")
private val SCRIPT_RUN = Regex("[\\u0B80-\\u0BFF\\u0D00-\\u0D7F]+")
private val CAST_LIST = Regex("[,&·]")

/** Strips "Full Movie", "4K", "(2013)", "Super Hit Action Movie" and the like from a title part. */
private fun clean(s: String): String = s
    // "Commissioner Malayalam Movie", "Adanga Maru Malayalam Dubbed Blockbuster": the name comes before the language.
    .replace(LANG_TAIL, "")
    .replace(HIT_PREFIX, "")
    .replace(FULL_TAIL, "")
    .replace(QUALITY, "")
    .replace(SYMBOLS, "")
    .replace(BRACKETS, "")
    .trim(' ', '-', ':', '|', '–', ',')
    .replace(MOVIE_TAIL, "")  // "Pithamagan Movie"

/** Latin letters a Tamil or Malayalam initial is usually spelt with, so "காவலன்" matches "Kaavalan" but not "Vijay". */
private val INITIALS = mapOf(
    "அஆஐ" to "a", "இஈ" to "ie", "உஊ" to "uo", "எஏ" to "ey", "ஒஓ" to "o", "க" to "kgc", "ங" to "n", "ச" to "scj",
    "ஞ" to "ng", "டத" to "td", "ணநன" to "n", "ப" to "pb", "ம" to "m", "ய" to "y", "ரற" to "r", "லளழ" to "lz",
    "வ" to "vw", "ஜ" to "j", "ஷஸ" to "s", "ஹ" to "h",
    "അആഐ" to "a", "ഇഈ" to "ie", "ഉഊ" to "uo", "എഏ" to "ey", "ഒഓ" to "o", "കഖഗഘ" to "kgc", "ചഛ" to "cs",
    "ജ" to "j", "ഞണന" to "n", "ടഠഡഢതഥദധ" to "td", "പഫബഭ" to "pbf", "മ" to "m", "യ" to "y", "രറ" to "r",
    "ലളഴ" to "lz", "വ" to "vw", "ശഷസ" to "sc", "ഹ" to "h",
)

private fun soundsAlike(script: String, latin: String): Boolean {
    val c = script.firstOrNull { it.isLetter() } ?: return false
    val l = latin.firstOrNull { it.isLetter() }?.lowercaseChar() ?: return false
    return INITIALS.entries.firstOrNull { c in it.key }?.value?.contains(l) ?: false
}

private val YEAR = Regex("\\b(19[4-9]\\d|20[0-3]\\d)\\b")

/**
 * A free film. Its name, language and script name are worked out from the YouTube title, which is slow
 * for thousands of films, so the starter list and the saved list carry them ready-made ("n", "l", "nt")
 * and a title is only worked out when they are missing (new uploads, or a list saved by an older version).
 */
data class FreeFilm(
    val id: String,
    val raw: String,
    val channel: String,
    val length: String,
    val published: Long, // 0 when unknown (films from the built-in starter list)
    val added: Long,
    val knownYear: Int = 0, // release year from the film database when the title has none
    private val preName: String? = null,
    private val preLang: String? = null,
    private val preNative: String? = null, // "" when the film has none
) {
    private val parts by lazy { raw.split(PART_SPLIT).map { it.trim() }.filter { it.isNotEmpty() } }

    /** Ready-made details were given, so the title needs no work. */
    val prepared get() = preName != null && preLang != null && preNative != null

    /** The language this film is in; the seed and the feeds only ever hold films that have one. */
    val lang: Lang by lazy {
        preLang?.let { l -> Lang.entries.firstOrNull { it.name == l } } ?: filmLanguage(raw, channel, vetted = true) ?: Lang.TA
    }

    // Usually the first part; Malayalam uploads often lead with "Super Hit Comedy Full Movie | Name".
    // A name written only in Tamil or Malayalam script gives way to the English spelling right after it
    // (but not to a cast list); in "சிவகாசி Sivakasi" the script word is dropped. The script name is shown underneath.
    val name: String by lazy { preName ?: parseName() }

    private fun parseName(): String {
        val l = parts.take(3).map(::clean).filter { it.length > 1 && !GENERIC.matches(it) && !SCRIPT_PROMO.containsMatchIn(it) }
        val first = l.firstOrNull() ?: return raw.take(40)
        return when {
            !TAMIL_CHARS.containsMatchIn(first) -> first
            LATIN.containsMatchIn(first) -> first.replace(SCRIPT_RUN, "").trim(' ', '-', ':', '|', '–', ',').ifEmpty { first }
            else -> l.getOrNull(1)?.takeIf { LATIN.containsMatchIn(it) && !TAMIL_CHARS.containsMatchIn(it) &&
                !CAST_LIST.containsMatchIn(it) && soundsAlike(first, it) } ?: first
        }
    }

    val tamil: String? by lazy {
        if (preNative != null) preNative.ifEmpty { null }
        else (parts.drop(1).firstOrNull { TAMIL_CHARS.containsMatchIn(it) }
            ?: name.takeIf { TAMIL_CHARS.containsMatchIn(it) })?.let(::clean)?.takeIf { it.isNotEmpty() && it.length < 40 }
    }

    /** Release year: from the title, else from the film database. */
    val year: Int? by lazy { YEAR.find(raw)?.value?.toInt() ?: knownYear.takeIf { it > 0 } }

    /** The rest of the title: usually cast, director and genre, minus promo words. */
    val credits: String by lazy {
        parts.drop(1)
            .filterNot { TAMIL_CHARS.containsMatchIn(it) || PROMO.containsMatchIn(it) || it.equals(channel, true) || it.length < 3 }
            .joinToString(" · ")
    }

    val thumb get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"

    fun toJson() = JSONObject().put("v", id).put("t", raw).put("c", channel).put("len", length)
        .put("p", published).put("a", added).apply { if (knownYear > 0) put("y", knownYear) }
        .put("n", name).put("l", lang.name).put("nt", tamil ?: "")
}

class FreeRepo private constructor(private val ctx: Context) {
    private val cache = File(ctx.filesDir, "free_films.json")
    private val prefs = ctx.getSharedPreferences("thirai", Context.MODE_PRIVATE)
    private val lock = Mutex()

    /** Empty until the list has loaded, which happens off the main thread so the first screen shows at once. */
    val films = mutableStateOf<List<FreeFilm>>(emptyList())
    val loading = mutableStateOf(true)
    private val ready = kotlinx.coroutines.CompletableDeferred<Unit>()

    init {
        Thread({
            val list = runCatching { load() }.getOrDefault(emptyList())
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                films.value = list; loading.value = false; ready.complete(Unit)
            }
        }, "load-films").start()
    }

    /** Waits until the list has loaded. */
    suspend fun awaitLoaded() = ready.await()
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
                o.optLong("p"), o.optLong("a", now), o.optInt("y"),
                o.optString("n").ifEmpty { null }, o.optString("l").ifEmpty { null }, if (o.has("nt")) o.getString("nt") else null)
        }.getOrNull()
    }

    private fun load(): List<FreeFilm> {
        val seed = runCatching {
            parse(JSONArray(ctx.assets.open("free_seed.json").bufferedReader().readText()), 0)
        }.map { l -> l.filter { it.prepared || filmLanguage(it.raw, it.channel, vetted = it.length.isNotEmpty()) != null } }.getOrDefault(emptyList())
        val saved = runCatching { parse(JSONArray(cache.readText()), 0) }.getOrDefault(emptyList())
        val ids = saved.map { it.id }.toSet()
        // Films saved by an older version have no database year: take it from the starter list.
        val seedYears = seed.filter { it.knownYear > 0 }.associate { it.id to it.knownYear }
        val upgraded = saved.map { f -> if (f.knownYear == 0 && f.id in seedYears) f.copy(knownYear = seedYears.getValue(f.id)) else f }
        return sort(upgraded + seed.filter { it.id !in ids })
    }

    /** Newest first, and one card per film: the same film is often on several channels, or uploaded twice. */
    private fun sort(l: List<FreeFilm>) = l.sortedWith(compareByDescending<FreeFilm> { it.published }.thenByDescending { it.added })
        .distinctBy { "${it.lang}/${it.name.lowercase().filter(Char::isLetterOrDigit)}/${it.year ?: ""}" }

    /** Reads every channel's public feed and keeps any new full-length Tamil or Malayalam film. */
    suspend fun refresh(): Int {
        awaitLoaded()
        return refreshLoaded()
    }

    private suspend fun refreshLoaded(): Int = lock.withLock {
        syncing.value = true
        error.value = null
        val now = System.currentTimeMillis()
        val known = films.value.associateBy { it.id }.toMutableMap()
        var added = 0
        var failures = 0
        withContext(Dispatchers.IO) {
            // Every channel's feed, eight at a time, so a check takes seconds rather than a minute.
            val gate = Semaphore(8)
            val feeds = coroutineScope {
                CHANNELS.map { (cid, name) ->
                    async { gate.withPermit { name to runCatching { fetch("https://www.youtube.com/feeds/videos.xml?channel_id=$cid") }.getOrNull() } }
                }.awaitAll()
            }
            for ((name, xml) in feeds) {
                if (xml == null) { failures++; continue }
                for (e in parseFeed(xml)) {
                    if (filmLanguage(e.second, name) == null) continue
                    val old = known[e.first]
                    if (old == null) added++
                    known[e.first] = runCatching {
                        val f = FreeFilm(e.first, e.second, name, old?.length ?: "", e.third, old?.added ?: now, old?.knownYear ?: 0)
                        if (f.year != null) f else FilmYears.find(ctx, f)?.let { f.copy(knownYear = it) } ?: f
                    }.getOrNull() ?: continue
                }
            }
        }
        if (failures == CHANNELS.size) {
            error.value = "Couldn't reach YouTube. New films will be checked again later."
        } else {
            // Sorting and saving touch every film: done off the main thread so the screen never stalls.
            val list = withContext(Dispatchers.Default) {
                sort(known.values.toList()).also { l ->
                    runCatching { cache.writeText(JSONArray(l.map { it.toJson() }).toString()) }
                }
            }
            films.value = list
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

        /** Checks for new films every 6 hours in the background, with no action from the viewer. */
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            runCatching { WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("free-films", ExistingPeriodicWorkPolicy.UPDATE, req) }
        }
    }
}

/**
 * Release years of Tamil and Malayalam films (from Wikidata), keyed by name, for films whose YouTube
 * title has no year. Only names that belong to a single film are listed, so a match is never a guess
 * between remakes. Loaded only when new films arrive.
 */
object FilmYears {
    @Volatile private var index: JSONObject? = null

    private fun index(ctx: Context): JSONObject = index ?: synchronized(this) {
        index ?: runCatching { JSONObject(ctx.assets.open("film_years.json").bufferedReader().readText()) }
            .getOrDefault(JSONObject()).also { index = it }
    }

    fun find(ctx: Context, f: FreeFilm): Int? = find(index(ctx), f)

    fun find(index: JSONObject, f: FreeFilm): Int? {
        if (Regex("(?i)\\bdubbed\\b").containsMatchIn(f.raw)) return null  // the year would be the original film's
        val names = index.optJSONObject(f.lang.name) ?: return null
        for (n in listOfNotNull(f.name, f.tamil)) {
            for (k in listOf("n" + norm(n), "p" + sound(n))) {
                if (k.length >= 4 && names.has(k)) return names.getInt(k)
            }
        }
        return null
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Spelling-tolerant key: "Kaadhal" and "Kadhal", "Thiruda" and "Tiruda" meet. */
    fun sound(s: String): String {
        var k = s.lowercase().replace(Regex("\\(.*?\\)"), "").filter { it.isLetterOrDigit() }  // digits kept: "Billa 2" is not "Billa"
        for ((a, b) in listOf("ee" to "i", "oo" to "u", "th" to "t", "dh" to "d", "zh" to "l", "sh" to "s", "ch" to "c",
            "kh" to "k", "ph" to "p", "bh" to "b", "gh" to "g", "w" to "v", "z" to "l", "y" to "i", "j" to "g")) k = k.replace(a, b)
        return k.replace(Regex("(.)\\1+"), "$1")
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
