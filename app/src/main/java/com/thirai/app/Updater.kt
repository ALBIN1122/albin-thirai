package com.thirai.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * New versions are published in the albin-thirai repository: updates/update.json names the latest
 * version and its APK. A GitHub release (tag "v1.6" with the APK attached) also works, as a fallback.
 */
private const val MANIFEST = "https://raw.githubusercontent.com/ALBIN1122/albin-thirai/main/updates/update.json"
private const val RELEASES = "https://api.github.com/repos/ALBIN1122/albin-thirai/releases/latest"

data class Update(val version: String, val notes: String, val apkUrl: String)

object Updater {
    /** Returns the newest release if it is newer than this app, or null. Never throws. */
    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        fromManifest() ?: fromReleases()
    }

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.useCaches = false
        c.setRequestProperty("Cache-Control", "no-cache")
        c.setRequestProperty("User-Agent", "AlbinThirai/${BuildConfig.VERSION_NAME}")
        return try { if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() }
    }

    private fun fromManifest(): Update? = runCatching {
        val o = JSONObject(get(MANIFEST) ?: return null)
        val version = o.getString("version")
        if (!isNewer(version, BuildConfig.VERSION_NAME)) return null
        Update(version, o.optString("notes").trim(), o.getString("apk"))
    }.getOrNull()

    private fun fromReleases(): Update? =
        runCatching {
            val c = URL(RELEASES).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "AlbinThirai/${BuildConfig.VERSION_NAME}")
            if (c.responseCode != 200) return@runCatching null
            val o = JSONObject(c.inputStream.bufferedReader().readText())
            val version = o.getString("tag_name").trimStart('v', 'V')
            if (!isNewer(version, BuildConfig.VERSION_NAME)) return@runCatching null
            val assets = o.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") } ?: return@runCatching null
            Update(version, o.optString("body").trim(), apk.getString("browser_download_url"))
        }.getOrNull()

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }; val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Hands the APK link to the browser; Android's own installer takes it from there. */
    fun openDownload(ctx: Context, u: Update): Boolean = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

/** Checks once each time the app opens and shows the "Update available" popup when there is one. */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    var update by remember { mutableStateOf<Update?>(null) }
    var noBrowser by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { update = Updater.check() }

    val u = update ?: return
    AlertDialog(
        onDismissRequest = { update = null },
        title = { Text("Update available", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                Text("Albin Thirai ${u.version} is ready. You have ${BuildConfig.VERSION_NAME}.")
                if (u.notes.isNotEmpty()) {
                    Text("What's new", fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp))
                    Text(u.notes, fontSize = 14.sp)
                }
                Text(
                    if (noBrowser) "This device has no web browser. Install the free Downloader app, enter this address, then install:"
                    else "Update now downloads the new version. Open it when the download finishes and press Update.",
                    fontSize = 13.sp, modifier = Modifier.heightIn(min = 32.dp).fillMaxWidth(),
                )
                if (noBrowser) Text(u.apkUrl, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(onClick = { if (Updater.openDownload(ctx, u)) update = null else noBrowser = true }) {
                Text("Update now")
            }
        },
        dismissButton = { TextButton(onClick = { update = null }) { Text("Later") } },
    )
}
