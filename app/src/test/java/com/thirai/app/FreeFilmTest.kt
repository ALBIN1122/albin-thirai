package com.thirai.app

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class FreeFilmTest {
    private fun f(t: String, c: String = "X") = FreeFilm("id", t, c, "", 0, 0)

    @Test fun cleansTitles() {
        assertEquals("Ponniyin Selvan 2", f("Ponniyin Selvan 2 Full Movie (Tamil) | Vikram | Jayam Ravi").name)
        assertEquals("Agni Nakshathirangal", f("Agni Nakshathirangal - அக்னி நட்சத்திரங்கள் | Mohanlal, Suresh Gopi | Action | Tamil Full Movie (HD)").name)
        assertEquals("அக்னி நட்சத்திரங்கள்", f("Agni Nakshathirangal - அக்னி நட்சத்திரங்கள் | Mohanlal | Tamil Full Movie").tamil)
        assertEquals("Naiyaandi", f("Naiyaandi 4K Full Movie - Tamil (2013) | Dhanush | Nazriya Nazim").name)
        assertEquals(2013, f("Naiyaandi 4K Full Movie - Tamil (2013) | Dhanush").year)
        assertEquals("Pithamagan", f("Pithamagan (2003) - Tamil Full Movie | Vikram | Surya").name)
    }

    @Test fun language() {
        org.junit.Assert.assertFalse(isTamilFullFilm("Ganagandharvan - ഗാനഗന്ധർവൻ | Mammootty | Malayalam Full Movie", "Eros Universe South"))
        org.junit.Assert.assertFalse(isTamilFullFilm("Captain Miller Full Movie (Telugu) | Dhanush", "Lyca Productions"))
        org.junit.Assert.assertTrue(isTamilFullFilm("Minnale - மின்னலே | R. Madhavan | Tamil Full Movie (HD)", "Eros Universe South"))
        org.junit.Assert.assertTrue(isTamilFullFilm("Thai Maaman Full Movie HD | Sathyaraj | Meena", "Raj Television"))
    }

    @Test fun malayalam() {
        assertEquals(Lang.ML, filmLanguage("Ganagandharvan - ഗാനഗന്ധർവൻ | Mammootty | Malayalam Full Movie", "Eros Universe South"))
        assertEquals(Lang.ML, filmLanguage("Padheyam Malayalam Full Movie | Mammootty | Lohithadas", "Speed Mammootty Movies"))
        assertEquals(Lang.ML, filmLanguage("Super Hit Malayalam Comedy Full Movie | Vanarasena | Jagathy", "Chiriyo Chiri"))
        assertEquals(null, filmLanguage("Bhikshakkaran Tamil Full Movie | Vijay Antony", "Music Zone Movies"))
        assertEquals(null, filmLanguage("Pattanapravesham Malayalam Movie Trailer", "Millennium Cinemas"))
        assertEquals("Vanarasena", f("Super Hit Malayalam Comedy Full Movie | Vanarasena | Jagathy", "Chiriyo Chiri").name)
        assertEquals("Sooryagayathri", f("Malayalam full movie | Sooryagayathri | Mohanlal | Urvashi", "Film Library").name)
        assertEquals("Anpodu Kanmani", f("Anpodu Kanmani Malayalam Full Movie Arjun Ashokan | Anagha", "Cinema Villa").name)
        assertEquals("STALIN SIVADAS", f("4K UHD Enhanced STALIN SIVADAS | Mammootty Political Action Thriller", "Speed Mammootty Movies").name)
    }

    @Test fun scriptNames() {
        assertEquals("Sandakozhi", f("சண்டக்கோழி | Sandakozhi | Vishal | Meera Jasmine | Tamil Full Movie").name)
        assertEquals("காவலன்", f("காவலன் | Vijay | Asin | Tamil Full Movie").name)
        assertEquals("Azhagiya Tamil Magan", f("Azhagiya Tamil Magan | Vijay | Shriya | Tamil Full Movie").name)
        assertEquals("Commissioner", f("Commissioner Malayalam movie | Suresh Gopi", "Speed Audio & Video").name)
        assertEquals("Bhadradeepam", f("ഭദ്രദീപം | Bhadradeepam | Prem Nazir", "Millennium Cinemas").name)
    }

    @Test fun feedTitles() {
        org.junit.Assert.assertTrue(isTamilFullFilm("Dharisanam | A. V. M. Rajan | Pushpalatha | Tamil Superhit Movie", "Bicstol"))
        org.junit.Assert.assertFalse(isTamilFullFilm("Kanguva Tamil Movie Trailer | Suriya", "Bicstol"))
        org.junit.Assert.assertFalse(isTamilFullFilm("Goundamani Comedy Scenes from Tamil Full Movie", "Bicstol"))
    }

    @Test fun printSeed() {
        val a = JSONArray(File("src/main/assets/free_seed.json").readText())
        val out = (0 until a.length()).map { val o = a.getJSONObject(it); f(o.getString("t"), o.getString("c")) }
            .filter { filmLanguage(it.raw, it.channel, vetted = true) != null }
            .distinctBy { it.channel + "/" + it.name.lowercase().filter(Char::isLetterOrDigit) }
            .joinToString("\n") { "${it.lang} | ${it.channel} | ${it.name} | ${it.tamil} | ${it.year} | ${it.credits.take(50)}" }
        File("build/seed-names.txt").writeText(out)
    }
}
