package com.thirai.app

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf

/** Watchlist, watched list and personal ratings, kept on the device. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("thirai", Context.MODE_PRIVATE)

    val watchlist = mutableStateOf(prefs.getStringSet("watchlist", emptySet())!!.toSet())
    val watched = mutableStateOf(prefs.getStringSet("watched", emptySet())!!.toSet())
    val ratings = mutableStateMapOf<String, Int>().apply {
        prefs.getStringSet("ratings", emptySet())!!.forEach { e ->
            val (id, v) = e.split("=").let { it[0] to (it.getOrNull(1)?.toIntOrNull() ?: 0) }
            if (v > 0) put(id, v)
        }
    }

    fun toggleWatchlist(id: String) {
        watchlist.value = watchlist.value.toggle(id)
        prefs.edit().putStringSet("watchlist", watchlist.value).apply()
    }

    fun toggleWatched(id: String) {
        watched.value = watched.value.toggle(id)
        // Seeing a film takes it off the watchlist
        if (id in watched.value && id in watchlist.value) toggleWatchlist(id)
        prefs.edit().putStringSet("watched", watched.value).apply()
    }

    fun rate(id: String, stars: Int) {
        if (ratings[id] == stars) ratings.remove(id) else ratings[id] = stars
        if (id in ratings && id !in watched.value) toggleWatched(id)
        prefs.edit().putStringSet("ratings", ratings.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
}
