package com.kelasyar.app

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/** Shows the class in an in-app browser, fills the national ID and retries login once per second. */
class ClassActivity : AppCompatActivity() {
    private enum class S { OFF, RUNNING, STOPPED, DONE }

    private lateinit var web: WebView
    private lateinit var item: ClassItem
    private lateinit var banner: View
    private lateinit var tvBanner: TextView
    private lateinit var tvSub: TextView
    private lateinit var btnBanner: MaterialButton
    private lateinit var tvTimer: TextView

    private val h = Handler(Looper.getMainLooper())
    private var nid = ""
    private var state = S.OFF
    private var attempts = 0
    private var noneCount = 0
    private var startedAt = 0L
    private var pageError = false

    private val maxMs = 30 * 60_000L

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        setContentView(R.layout.activity_class)

        val id = intent.getStringExtra("id")
        val found = Store.classes(this).firstOrNull { it.id == id }
        if (found == null || id == null) { finish(); return }
        item = found
        nid = Store.nid(this, id)

        web = findViewById(R.id.web)
        banner = findViewById(R.id.banner)
        tvBanner = findViewById(R.id.tvBanner)
        tvSub = findViewById(R.id.tvSub)
        btnBanner = findViewById(R.id.btnBanner)
        tvTimer = findViewById(R.id.tvTimer)
        findViewById<TextView>(R.id.tvTitle).text = item.name
        findViewById<View>(R.id.btnClose).setOnClickListener { finish() }

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) { pageError = false }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    pageError = true
                    // Site not up yet: keep reloading while we are trying to get in.
                    if (state == S.RUNNING) h.postDelayed({ if (state == S.RUNNING) web.reload() }, 2000)
                }
            }
        }
        web.loadUrl(item.url)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
        })

        if (nid.isNotEmpty()) restart()
        timerRun.run()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    // ---- login loop: exactly one attempt per second ----
    private val tick = object : Runnable {
        override fun run() {
            if (state != S.RUNNING) return
            if (System.currentTimeMillis() - startedAt > maxMs) {
                state = S.STOPPED
                showBanner(getString(R.string.login_timeout, attempts), "", R.string.login_again) { restart() }
                return
            }
            web.evaluateJavascript(LoginJs.script(nid, item.idSel, item.btnSel)) { onProbe(it) }
            h.postDelayed(this, 1000)
        }
    }

    private fun restart() {
        attempts = 0
        noneCount = 0
        startedAt = System.currentTimeMillis()
        state = S.RUNNING
        hideBanner()
        h.removeCallbacks(tick)
        h.post(tick)
    }

    private fun stop() {
        state = S.STOPPED
        h.removeCallbacks(tick)
        showBanner(getString(R.string.login_stopped), "", R.string.login_again) { restart() }
    }

    private fun onProbe(raw: String?) {
        if (state != S.RUNNING || pageError) return
        when (raw?.trim('"')) {
            "login" -> {
                noneCount = 0
                attempts++
                if (!item.retry) { // single attempt only
                    state = S.DONE
                    hideBanner()
                    return
                }
                showBanner(getString(R.string.login_trying, attempts), getString(R.string.login_every), R.string.login_cancel) { stop() }
            }
            "none" -> {
                // the form can appear a moment after load; wait for 3 quiet checks
                noneCount++
                if (noneCount >= 3) {
                    state = S.DONE
                    h.removeCallbacks(tick)
                    if (attempts > 0) {
                        showBanner(getString(R.string.login_ok), "", null, null)
                        h.postDelayed({ hideBanner() }, 3000)
                    } else hideBanner()
                }
            }
            else -> Unit // loading / error: try again next second
        }
    }

    private fun showBanner(title: String, sub: String, btnText: Int?, onClick: (() -> Unit)?) {
        banner.visibility = View.VISIBLE
        tvBanner.text = title
        tvSub.text = sub
        tvSub.visibility = if (sub.isEmpty()) View.GONE else View.VISIBLE
        if (btnText == null || onClick == null) {
            btnBanner.visibility = View.GONE
        } else {
            btnBanner.visibility = View.VISIBLE
            btnBanner.setText(btnText)
            btnBanner.setOnClickListener { onClick() }
        }
    }

    private fun hideBanner() { banner.visibility = View.GONE }

    // ---- end-of-class timer (only when the class has an end time) ----
    private val timerRun = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val end = Times.currentEnd(item, now)
            if (end == null) {
                tvTimer.visibility = View.GONE
            } else {
                val mins = max(0, ceil((end - now) / 60000.0).toInt())
                tvTimer.text = getString(R.string.timer_left, String.format(Locale.getDefault(), "%02d:%02d", mins / 60, mins % 60))
                tvTimer.visibility = View.VISIBLE
            }
            h.postDelayed(this, 20_000)
        }
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
