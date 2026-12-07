package com.thirai.app

import org.json.JSONArray
import org.junit.Test
import java.io.File

/** How long turning the starter list into films takes (the work done when the app opens). */
class LoadTimeTest {
    /**
     * The starter list must carry each film's name, language and script name ready-made, matching what the
     * app would work out from the title. With PREPARE_SEED=1 it writes them in; otherwise it checks them.
     */
    @Test fun seedIsPrepared() {
        val file = File("src/main/assets/free_seed.json")
        val a = JSONArray(file.readText())
        val write = System.getenv("PREPARE_SEED") == "1"
        var stale = 0
        val out = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val f = FreeFilm(o.getString("v"), o.getString("t"), o.getString("c"), o.optString("len"), 0, 0, o.optInt("y"))
            if (filmLanguage(f.raw, f.channel, vetted = f.length.isNotEmpty()) == null) { stale += if (write) 0 else 0; continue }
            if (o.optString("n") != f.name || o.optString("l") != f.lang.name || o.optString("nt", "\u0000") != (f.tamil ?: "")) stale++
            o.put("n", f.name).put("l", f.lang.name).put("nt", f.tamil ?: "")
            out.put(o)
        }
        if (write) file.writeText(out.toString())
        else org.junit.Assert.assertEquals("films in the starter list without up-to-date details (run with PREPARE_SEED=1)", 0, stale)
    }

    @Test fun parseSeed() {
        val text = File("src/main/assets/free_seed.json").readText()
        repeat(3) { round ->
            val t0 = System.nanoTime()
            val a = JSONArray(text)
            val films = (0 until a.length()).map { val o = a.getJSONObject(it)
                FreeFilm(o.getString("v"), o.getString("t"), o.getString("c"), o.optString("len"), 0, 0, o.optInt("y"),
                    o.optString("n").ifEmpty { null }, o.optString("l").ifEmpty { null }, if (o.has("nt")) o.getString("nt") else null) }
                .filter { it.prepared || filmLanguage(it.raw, it.channel, vetted = it.length.isNotEmpty()) != null }
                .distinctBy { "${it.lang}/${it.name.lowercase().filter(Char::isLetterOrDigit)}/${it.year ?: ""}" }
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("round $round: ${films.size} films in $ms ms")
            File("build/load-time.txt").appendText("round $round: ${films.size} films in $ms ms\n")
        }
    }
}
