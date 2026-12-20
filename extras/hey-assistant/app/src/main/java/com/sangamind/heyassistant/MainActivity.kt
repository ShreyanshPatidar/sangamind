package com.sangamind.heyassistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/** One plain screen: setup steps, which app "Hey Jarvis" opens, start/stop and test buttons. */
class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad)
        }
        status = TextView(this).apply { textSize = 16f; setPadding(0, 0, 0, pad) }
        col.addView(status)

        col.addView(header("Setup (once)", pad))
        col.addView(button("1. Allow microphone") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        col.addView(button("2. Turn on Hey Assistant in Accessibility") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        col.addView(button("3. Battery: no restrictions") {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        })
        col.addView(button("4. Autostart (Xiaomi, Oppo, Vivo, Realme)") { openAutostart() })

        col.addView(header("\"Hey Jarvis\" opens", pad))
        val group = RadioGroup(this)
        for (a in Assistant.entries) {
            group.addView(RadioButton(this).apply {
                id = View.generateViewId(); text = a.label; isChecked = Hub.default(this@MainActivity) == a
                setOnClickListener { Hub.setDefault(this@MainActivity, a); Hub.listener?.let { it.pause(); it.resume() }; refresh() }
            })
        }
        col.addView(group)

        col.addView(header("Listening", pad))
        col.addView(button("Start listening") { start() })
        col.addView(button("Stop listening") {
            Hub.setEnabled(this, false)
            stopService(Intent(this, ListenService::class.java)); refresh()
        })
        col.addView(CheckBox(this).apply {
            text = "Keep listening while the screen is off"
            isChecked = Hub.screenOff(this@MainActivity)
            setOnCheckedChangeListener { _, on -> Hub.setScreenOff(this@MainActivity, on) }
        })
        for (a in Assistant.entries) col.addView(button("Test: open ${a.label} voice now") { test(a) })

        col.addView(TextView(this).apply {
            text = "Say:\n• Hey Claude / OK Claude → Claude\n• Hey Gemini / OK Gemini → Gemini\n• Hey Jarvis / OK Jarvis → the app picked above"
            setPadding(0, pad, 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(col) })
        if (intent.getBooleanExtra(EXTRA_START, false)) start()
    }

    private fun start() {
        Hub.setEnabled(this, true)
        startForegroundService(Intent(this, ListenService::class.java)); refresh()
    }

    private fun test(a: Assistant) {
        if (Hub.listener == null) startForegroundService(Intent(this, ListenService::class.java))
        window.decorView.postDelayed({ Hub.listener?.let { it.pause(); it.open(a) } ?: Hub.open(this, a) }, 500)
    }

    /** The phone maker's Autostart screen if there is one, else this app's settings page. */
    private fun openAutostart() {
        val screens = listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        )
        for ((p, c) in screens) {
            if (runCatching { startActivity(Intent().setClassName(p, c)) }.isSuccess) return
        }
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    companion object { const val EXTRA_START = "start" }

    override fun onResume() { super.onResume(); refresh() }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) = refresh()

    private fun refresh() {
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        status.text = buildString {
            appendLine("Microphone: ${if (mic) "allowed" else "NOT allowed"}")
            appendLine("Accessibility: ${if (Hub.accessibilityOn) "on" else "OFF"}")
            appendLine("Battery: ${if (battery) "no restrictions" else "restricted"}")
            append("Listening: ${if (Hub.listener != null) "running" else "stopped"}")
        }
    }

    private fun header(t: String, pad: Int) =
        TextView(this).apply { text = t; textSize = 18f; setPadding(0, pad, 0, pad / 2) }

    private fun button(label: String, onClick: (View) -> Unit) =
        Button(this).apply { text = label; isAllCaps = false; setOnClickListener(onClick) }
}
