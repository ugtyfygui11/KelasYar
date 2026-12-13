package com.kelasyar.app

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val notifLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.btnAdd).setOnClickListener { startActivity(Intent(this, EditActivity::class.java)) }
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "1.0" }
        findViewById<TextView>(R.id.tvVersion).text = getString(R.string.version_fmt, ver)
        findViewById<View>(R.id.linkTelegram).setOnClickListener { openUrl("https://t.me/KelasYar123") }
        findViewById<View>(R.id.linkYoutube).setOnClickListener { openUrl("https://www.youtube.com/@KelasYar") }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun openUrl(u: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (e: Exception) { /* no browser */ }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun render() {
        Scheduler.scheduleAll(this)
        renderSetup()
        renderList()
    }

    // ---- setup checklist: only what still needs fixing ----
    private fun renderSetup() {
        val box = findViewById<LinearLayout>(R.id.setupCard)
        box.removeAllViews()
        val rows = mutableListOf<Pair<Int, () -> Unit>>()
        fun addRow(label: Int, action: () -> Unit) { rows.add(Pair(label, action)) }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) addRow(R.string.setup_notif) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) addRow(R.string.setup_battery) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            } catch (e: Exception) { appSettings() }
        }

        if (Build.VERSION.SDK_INT >= 34) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.canUseFullScreenIntent()) addRow(R.string.setup_fsi) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                } catch (e: Exception) { appSettings() }
            }
        }

        val card = MaterialCardView(this).apply {
            radius = dp(16).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            useCompatPadding = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
        }
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(10)) }
        inner.addView(TextView(this).apply { setText(R.string.setup_title); textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD) })
        for ((label, action) in rows) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply { setText(label); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            row.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                setText(R.string.setup_fix)
                setOnClickListener { action() }
            })
            inner.addView(row)
        }
        inner.addView(TextView(this).apply { setText(R.string.setup_note); textSize = 12f; alpha = 0.75f; setPadding(0, dp(8), 0, 0) })
        inner.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(R.string.setup_open_settings)
            setOnClickListener { appSettings() }
        })
        card.addView(inner)
        box.addView(card)
        box.visibility = View.VISIBLE
    }

    private fun appSettings() {
        try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (e: Exception) { /* ignore */ }
    }

    // ---- classes ----
    private fun dayLabel(d: Int): String = getString(when (d) {
        Calendar.SATURDAY -> R.string.day_sat
        Calendar.SUNDAY -> R.string.day_sun
        Calendar.MONDAY -> R.string.day_mon
        Calendar.TUESDAY -> R.string.day_tue
        Calendar.WEDNESDAY -> R.string.day_wed
        Calendar.THURSDAY -> R.string.day_thu
        else -> R.string.day_fri
    })

    private fun renderList() {
        val list = findViewById<LinearLayout>(R.id.list)
        list.removeAllViews()
        val classes = Store.classes(this)
        findViewById<View>(R.id.empty).visibility = if (classes.isEmpty()) View.VISIBLE else View.GONE
        val order = listOf(Calendar.SATURDAY, Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        val fmt = SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault())
        for (c in classes) {
            val v = LayoutInflater.from(this).inflate(R.layout.item_class, list, false)
            v.findViewById<TextView>(R.id.tvName).text = c.name
            val days = order.filter { c.days.contains(it) }.joinToString(" ") { dayLabel(it) }
            val end = if (c.end.isBlank()) "" else " ${getString(R.string.to)} ${c.end}"
            v.findViewById<TextView>(R.id.tvMeta).text = "$days · ${c.start}$end"
            val next = Scheduler.nextOpen(c)
            v.findViewById<TextView>(R.id.tvNext).text = if (next == null) "" else getString(R.string.next_at, fmt.format(Date(next)))
            v.findViewById<View>(R.id.btnOpen).setOnClickListener {
                startActivity(Intent(this, ClassActivity::class.java).putExtra("id", c.id))
            }
            v.findViewById<View>(R.id.btnEdit).setOnClickListener {
                startActivity(Intent(this, EditActivity::class.java).putExtra("id", c.id))
            }
            v.findViewById<View>(R.id.btnDelete).setOnClickListener {
                MaterialAlertDialogBuilder(this)
                    .setMessage(getString(R.string.delete_confirm, c.name))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.yes) { _, _ ->
                        val all = Store.classes(this)
                        all.removeAll { it.id == c.id }
                        Store.save(this, all)
                        Store.removeNid(this, c.id)
                        Scheduler.cancel(this, c.id)
                        render()
                    }
                    .show()
            }
            list.addView(v)
        }
    }
}
