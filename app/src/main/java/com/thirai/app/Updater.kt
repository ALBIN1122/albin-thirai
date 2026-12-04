package com.thirai.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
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

    suspend fun download(ctx: Context, u: Update, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "AlbinThirai-${u.version}.apk")
        val c = URL(u.apkUrl).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = true
        c.connectTimeout = 15_000; c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "AlbinThirai/${BuildConfig.VERSION_NAME}")
        val total = c.contentLengthLong
        c.inputStream.use { input ->
            out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    o.write(buf, 0, n); done += n
                    if (total > 0) onProgress(done.toFloat() / total)
                }
            }
        }
        out
    }

    /** True if Android lets this app install updates; otherwise opens the setting that allows it. */
    fun canInstall(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()) return true
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        return false
    }

    fun install(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", apk)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Checks once each time the app opens and shows the "Update available" popup when there is one. */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<Update?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { update = Updater.check() }

    val u = update ?: return
    fun installNow(f: File) { if (Updater.canInstall(ctx)) Updater.install(ctx, f) }

    AlertDialog(
        onDismissRequest = { if (progress == null) update = null },
        title = { Text("Update available", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text("Albin Thirai ${u.version} is ready. You have ${BuildConfig.VERSION_NAME}.")
                if (u.notes.isNotEmpty()) {
                    Text("What's new", fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp))
                    Text(u.notes, fontSize = 14.sp)
                }
                progress?.let {
                    Text(if (file != null) "Downloaded." else "Downloading… ${(it * 100).toInt()}%",
                        modifier = Modifier.heightIn(min = 32.dp))
                    LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth())
                }
                error?.let { Text(it, modifier = Modifier.heightIn(min = 32.dp)) }
                if (file != null) Text("If Android asks, allow Albin Thirai to install apps, then press Install.",
                    fontSize = 13.sp, modifier = Modifier.heightIn(min = 32.dp))
            }
        },
        confirmButton = {
            Button(enabled = progress == null || file != null, onClick = {
                file?.let { installNow(it); return@Button }
                error = null; progress = 0f
                scope.launch {
                    runCatching { Updater.download(ctx, u) { p -> progress = p } }
                        .onSuccess { file = it; progress = 1f; installNow(it) }
                        .onFailure { progress = null; error = "Download failed. Check the connection and try again." }
                }
            }) { Text(if (file != null) "Install" else "Update now") }
        },
        dismissButton = {
            if (progress == null || file != null) TextButton(onClick = { update = null }) { Text("Later") }
        },
    )
}
