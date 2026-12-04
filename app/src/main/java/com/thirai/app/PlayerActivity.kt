package com.thirai.app

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Full-screen player inside Thirai. It uses YouTube's official embedded player, so films play
 * from the rights-holder's own upload, with their ads, exactly as YouTube allows for apps.
 */
class PlayerActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var info: TextView
    private lateinit var spinner: ProgressBar
    private var errorBox: View? = null
    private lateinit var bar: LinearLayout
    private lateinit var fillBtn: Button
    private var mode = "fit"   // fit, fill or stretch
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var videoId: String
    private lateinit var title: String
    private lateinit var repo: FreeRepo

    private val hideInfo = Runnable {
        info.animate().alpha(0f).setDuration(400).start()
        bar.animate().alpha(0f).setDuration(400).withEndAction { bar.visibility = View.GONE }.start()
    }
    private val saver = object : Runnable {
        override fun run() { savePosition(); ui.postDelayed(this, 5000) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        videoId = intent.getStringExtra("id") ?: return finish()
        title = intent.getStringExtra("title") ?: ""
        repo = FreeRepo.get(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (android.os.Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        immersive()
        val prefs = getSharedPreferences("thirai", MODE_PRIVATE)
        mode = prefs.getString("screenMode", null) ?: if (prefs.getBoolean("fillScreen", false)) "fill" else "fit"

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(Bridge(), "Android")
        }
        root.addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        spinner = ProgressBar(this).apply { isIndeterminate = true }
        root.addView(spinner, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))

        info = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 18f
            setPadding(dp(28), dp(20), dp(28), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(200, 0, 0, 0), Color.TRANSPARENT))
        }
        root.addView(info, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        // Touch controls, shown for a few seconds whenever the screen is touched.
        bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply { setColor(Color.argb(170, 0, 0, 0)); cornerRadius = dp(28).toFloat() }
            visibility = View.GONE
        }
        fun btn(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label; isAllCaps = false; textSize = 15f; setTextColor(Color.WHITE)
            background = null; minWidth = dp(64)
            setOnClickListener { onClick(); showInfo(info.text.toString()) }
        }.also { bar.addView(it) }
        btn("« 10 s") { js("seek(-10)") }
        btn("Play / Pause") { js("toggle()") }
        btn("10 s »") { js("seek(10)") }
        fillBtn = btn("") { nextMode() }
        fillLabel()
        root.addView(bar, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .apply { bottomMargin = dp(56) })
        setContentView(root)

        val start = repo.resumeAt(videoId)
        val html = assets.open("player.html").bufferedReader().readText()
            .replace("{{ID}}", videoId.filter { it.isLetterOrDigit() || it == '-' || it == '_' })
            .replace("{{START}}", start.toString())
            .replace("{{MODE}}", mode)
        web.loadDataWithBaseURL("https://thirai.app/", html, "text/html", "utf-8", null)
        showInfo(if (start > 0) "$title\nResuming from ${clock(start)}" else title)
    }

    private inner class Bridge {
        @JavascriptInterface fun ready(duration: Double) = ui.post {
            spinner.visibility = View.GONE
            repo.markOpened(videoId)
            ui.removeCallbacks(saver); ui.postDelayed(saver, 5000)
        }.let { }

        @JavascriptInterface fun state(s: Int) = ui.post {
            if (s == 1) spinner.visibility = View.GONE   // playing
            if (s == 0) { repo.savePosition(videoId, 0.0, 1.0); finish() } // ended
        }.let { }

        // 2 bad id · 5 player error · 100 removed · 101/150 owner blocked playback in other apps
        @JavascriptInterface fun error(code: Int) = ui.post { showError(code) }.let { }
    }

    private fun showError(code: Int) {
        spinner.visibility = View.GONE
        if (errorBox != null) return
        val msg = when (code) {
            100 -> "This film has been removed from YouTube by its owner."
            101, 150, 152 -> "The owner of this film only allows it to play on YouTube itself."
            -1 -> "Couldn't connect. Check the internet connection and try again."
            else -> "This film couldn't be played here."
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(235, 26, 10, 13))
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        box.addView(TextView(this).apply {
            text = "$title\n\n$msg"; setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
        })
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0) }
        val yt = Button(this).apply {
            text = "Open in YouTube"
            setOnClickListener { openInYouTube(this@PlayerActivity, videoId); finish() }
        }
        val back = Button(this).apply { text = "Back"; setOnClickListener { finish() } }
        if (code != 100) row.addView(yt)
        row.addView(back)
        box.addView(row)
        (web.parent as FrameLayout).addView(box, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        errorBox = box
        bar.visibility = View.GONE
        (if (code != 100) yt else back).requestFocus()
    }

    /** Remote and keyboard controls: OK plays/pauses, left/right skip, up/down show the title. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (errorBox != null || e.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(e)
        val jump = if (e.repeatCount > 3) 60 else 10
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                js("toggle()"); showInfo(title)
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { js("seek($jump)"); showInfo("» $jump s") }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> { js("seek(-$jump)"); showInfo("« $jump s") }
            KeyEvent.KEYCODE_MENU -> { nextMode(); showInfo(fillBtn.text.toString()) }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_INFO -> showInfo(title)
            else -> return super.dispatchKeyEvent(e)
        }
        return true
    }

    /** Fit → Fill → Stretch → Fit. The choice is remembered for the next film. */
    private fun nextMode() {
        mode = when (mode) { "fit" -> "fill"; "fill" -> "stretch"; else -> "fit" }
        getSharedPreferences("thirai", MODE_PRIVATE).edit().putString("screenMode", mode).apply()
        js("setMode('$mode')"); fillLabel()
    }

    private fun fillLabel() {
        fillBtn.text = when (mode) { "fill" -> "Screen: Fill"; "stretch" -> "Screen: Stretch"; else -> "Screen: Fit" }
    }

    private fun immersive() = WindowInsetsControllerCompat(window, window.decorView).apply {
        hide(WindowInsetsCompat.Type.systemBars())
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()   // some phones bring the bars back after a popup or notification
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN && errorBox == null && !tv) showInfo(info.text.toString())
        return super.dispatchTouchEvent(e)
    }

    private val tv by lazy { (getSystemService(UI_MODE_SERVICE) as android.app.UiModeManager).currentModeType ==
        android.content.res.Configuration.UI_MODE_TYPE_TELEVISION }

    private fun js(code: String) = web.evaluateJavascript(code, null)

    private fun savePosition() {
        web.evaluateJavascript("pos()") { r ->
            val p = r.trim('"').split(",").mapNotNull { it.toDoubleOrNull() }
            if (p.size == 2 && p[1] > 0) repo.savePosition(videoId, p[0], p[1])
        }
    }

    private fun showInfo(text: String) {
        info.text = text
        info.animate().cancel(); info.alpha = 1f
        if (!tv && errorBox == null) { bar.animate().cancel(); bar.alpha = 1f; bar.visibility = View.VISIBLE }
        ui.removeCallbacks(hideInfo); ui.postDelayed(hideInfo, 3500)
    }

    override fun onPause() {
        savePosition(); js("pause()")
        ui.removeCallbacks(saver)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (spinner.visibility == View.GONE && errorBox == null) ui.postDelayed(saver, 5000)
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        web.destroy()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun clock(s: Int) = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
