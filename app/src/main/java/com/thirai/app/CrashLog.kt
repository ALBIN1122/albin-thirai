package com.thirai.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Keeps the details of a crash so the next launch can show them, ready to send to the developer. */
object CrashLog {
    private const val KEY = "lastCrash"
    @Volatile private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val prefs = ctx.getSharedPreferences("thirai", Context.MODE_PRIVATE)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val report = "Albin Thirai ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · " +
                    "${Build.MANUFACTURER} ${Build.MODEL}\n\n" + e.stackTraceToString().take(6000)
                prefs.edit().putString(KEY, report).commit()
            }
            previous?.uncaughtException(thread, e)
        }
    }

    fun take(ctx: Context): String? = ctx.getSharedPreferences("thirai", Context.MODE_PRIVATE).getString(KEY, null)
    fun clear(ctx: Context) = ctx.getSharedPreferences("thirai", Context.MODE_PRIVATE).edit().remove(KEY).apply()
}

/** Shows the last crash, if any. Returns true while it is on screen. */
@Composable
fun CrashReport(): Boolean {
    val ctx = LocalContext.current
    var report by remember { mutableStateOf(CrashLog.take(ctx)) }
    var copied by remember { mutableStateOf(false) }
    val r = report ?: return false
    fun close() { CrashLog.clear(ctx); report = null }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text("Albin Thirai closed unexpectedly", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text("Copy these details and send them to the developer so it can be fixed.")
                Text(r, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.heightIn(min = 40.dp))
            }
        },
        confirmButton = {
            Button(onClick = {
                runCatching {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Albin Thirai crash", r))
                    copied = true
                }
            }) { Text(if (copied) "Copied" else "Copy details") }
        },
        dismissButton = { TextButton(onClick = { close() }) { Text("Close") } },
    )
    return true
}
