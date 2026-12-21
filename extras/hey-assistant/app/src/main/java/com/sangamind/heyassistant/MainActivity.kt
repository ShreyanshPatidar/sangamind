package com.sangamind.heyassistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * The app's one screen: your assistant's name and a big listen button up top, a setup checklist
 * that disappears once everything is allowed, then which app your name opens, options and tests.
 */
class MainActivity : Activity() {
    private val bg = Color.parseColor("#0F1226")
    private val card = Color.parseColor("#1A1F3D")
    private val line = Color.parseColor("#2A3058")
    private val text = Color.parseColor("#F2F3F8")
    private val muted = Color.parseColor("#9AA0C3")
    private val accent = Color.parseColor("#FF7A2F")
    private val ok = Color.parseColor("#3DD68C")

    private lateinit var title: TextView
    private lateinit var pill: TextView
    private lateinit var micButton: FrameLayout
    private lateinit var micIcon: ImageView
    private lateinit var micHint: TextView
    private lateinit var setupCard: LinearLayout
    private lateinit var setupTitle: TextView
    private lateinit var setupRows: LinearLayout
    private lateinit var nameBox: EditText
    private lateinit var opensTitle: TextView
    private lateinit var segClaude: TextView
    private lateinit var segGemini: TextView
    private lateinit var phrases: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(32))
        }

        // Hero: name, status, big listen button.
        col.addView(label("HEY ASSISTANT", 12f, muted).apply { letterSpacing = 0.18f; setPadding(0, dp(8), 0, 0) })
        title = label("", 40f, text, bold = true)
        col.addView(title)
        pill = label("", 13f, text, bold = true).apply { setPadding(dp(12), dp(5), dp(12), dp(5)) }
        col.addView(pill, wrap().apply { topMargin = dp(6) })

        micIcon = ImageView(this).apply { setImageResource(android.R.drawable.ic_btn_speak_now) }
        micButton = FrameLayout(this).apply {
            addView(micIcon, FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER))
            isClickable = true
            setOnClickListener { if (Hub.listener != null) stopListening() else start() }
        }
        col.addView(micButton, LinearLayout.LayoutParams(dp(148), dp(148)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(28)
        })
        micHint = label("", 15f, muted).apply { gravity = Gravity.CENTER }
        col.addView(micHint, full().apply { topMargin = dp(14); bottomMargin = dp(12) })

        // Setup checklist, shown only while something is missing.
        setupCard = cardView()
        setupTitle = label("", 17f, text, bold = true)
        setupCard.addView(setupTitle)
        setupRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupCard.addView(setupRows)
        col.addView(setupCard, cardParams())

        // Name.
        val nameCard = cardView()
        nameCard.addView(label("Your assistant's name", 15f, muted))
        val nameRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nameBox = EditText(this).apply {
            textSize = 22f; setTextColor(this@MainActivity.text); setHintTextColor(muted); hint = "Jarvis, Friday, Max…"
            typeface = Typeface.DEFAULT_BOLD
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_DONE
            background = null; setPadding(0, dp(6), 0, dp(6))
            setOnEditorActionListener { _, _, _ -> saveName(); true }
        }
        nameRow.addView(nameBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        nameRow.addView(chip("Save", filled = true) { saveName() })
        nameCard.addView(nameRow)
        col.addView(nameCard, cardParams())

        // Which app your name opens.
        val opensCard = cardView()
        opensTitle = label("", 15f, muted)
        opensCard.addView(opensTitle)
        val seg = LinearLayout(this).apply {
            background = rounded(bg, dp(14)); setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        segClaude = segment(Assistant.CLAUDE); segGemini = segment(Assistant.GEMINI)
        seg.addView(segClaude, LinearLayout.LayoutParams(0, dp(46), 1f))
        seg.addView(segGemini, LinearLayout.LayoutParams(0, dp(46), 1f))
        opensCard.addView(seg, full().apply { topMargin = dp(10) })
        col.addView(opensCard, cardParams())

        // Options.
        val optCard = cardView()
        val sw = Switch(this).apply {
            text = "Listen with the screen off"; textSize = 16f; setTextColor(this@MainActivity.text)
            isChecked = Hub.screenOff(this@MainActivity)
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(accent, muted))
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(Color.parseColor("#80FF7A2F"), line))
            setOnCheckedChangeListener { _, on -> Hub.setScreenOff(this@MainActivity, on) }
        }
        optCard.addView(sw, full())
        col.addView(optCard, cardParams())

        // Try it.
        val testCard = cardView()
        testCard.addView(label("Try it without speaking", 15f, muted))
        val tests = LinearLayout(this)
        tests.addView(chip("Open Claude voice") { test(Assistant.CLAUDE) }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(8) })
        tests.addView(chip("Open Gemini Live") { test(Assistant.GEMINI) }, LinearLayout.LayoutParams(0, dp(46), 1f))
        testCard.addView(tests, full().apply { topMargin = dp(10) })
        col.addView(testCard, cardParams())

        phrases = label("", 14f, muted).apply { setLineSpacing(dp(4).toFloat(), 1f) }
        col.addView(phrases, full().apply { topMargin = dp(8) })

        val scroll = ScrollView(this).apply { setBackgroundColor(bg); addView(col); isFillViewport = true }
        // Keep content clear of the status bar and gesture bar on edge-to-edge phones.
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom); insets
        }
        setContentView(scroll)
        if (intent.getBooleanExtra(EXTRA_START, false)) start()
    }

    override fun onResume() { super.onResume(); refresh() }
    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) = refresh()

    // ---- actions ----

    private fun start() {
        if (!micAllowed()) { askMic(); return }
        Hub.setEnabled(this, true)
        startForegroundService(Intent(this, ListenService::class.java))
        micButton.postDelayed({ refresh() }, 400)
    }

    private fun stopListening() {
        Hub.setEnabled(this, false)
        stopService(Intent(this, ListenService::class.java))
        micButton.postDelayed({ refresh() }, 300)
    }

    private fun test(a: Assistant) {
        if (Hub.listener == null && micAllowed()) startForegroundService(Intent(this, ListenService::class.java))
        micButton.postDelayed({ Hub.listener?.let { it.pause(); it.open(a) } ?: Hub.open(this, a) }, 500)
    }

    private fun saveName() {
        val typed = nameBox.text.toString()
        val n = Phrases.cleanName(typed)
        val msg = when {
            n == null -> "Use one word of letters, and not Claude, Gemini, Hey or OK"
            !Hub.knowsWord(this, n) -> "\"${typed.trim()}\" isn't in the offline dictionary, so it can't be heard. Try another name."
            else -> {
                Hub.setName(this, n)
                Hub.listener?.let { it.pause(); it.resume() }
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(nameBox.windowToken, 0)
                nameBox.clearFocus()
                refresh()
                "Saved. Say \"Hey ${cap(n)}\""
            }
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    private fun askMic() =
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS), 1)

    /** The phone maker's Autostart screen if there is one, else this app's settings page. */
    private fun openAutostart() {
        val screens = listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        )
        for ((p, c) in screens) if (runCatching { startActivity(Intent().setClassName(p, c)) }.isSuccess) return
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    // ---- state ----

    private fun micAllowed() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun batteryFree() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    private fun needsAutostart() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco", "oppo", "realme", "vivo", "iqoo", "oneplus")

    private fun refresh() {
        val n = cap(Hub.name(this))
        val listening = Hub.listener != null
        title.text = n
        if (!nameBox.hasFocus()) nameBox.setText(n)

        pill.text = if (listening) "●  Listening" else "○  Off"
        pill.setTextColor(if (listening) ok else muted)
        pill.background = rounded(if (listening) Color.parseColor("#1F3D33") else card, dp(20))

        micButton.background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")),
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (listening) setColor(accent) else { setColor(card); setStroke(dp(3), accent) }
            }, null)
        micIcon.imageTintList = ColorStateList.valueOf(if (listening) Color.WHITE else accent)
        micHint.text = if (listening) "Say \"Hey $n\"" else "Tap to start listening"

        // Setup checklist.
        val steps = buildList {
            add(Step("Microphone", "So it can hear \"Hey $n\"", micAllowed()) { askMic() })
            add(Step("Accessibility", "Presses the voice button for you", Hub.accessibilityOn) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            add(Step("Battery", "Keeps it listening in the background", batteryFree()) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            })
            if (needsAutostart()) add(Step("Autostart", "Your phone stops apps without it", null) { openAutostart() })
        }
        val done = steps.count { it.done == true }
        val required = steps.count { it.done != null }
        setupCard.visibility = if (done == required) View.GONE else View.VISIBLE
        setupTitle.text = "Finish setup  ·  $done of $required done"
        setupRows.removeAllViews()
        steps.forEach { setupRows.addView(stepRow(it)) }

        opensTitle.text = "\"Hey $n\" opens"
        val def = Hub.default(this)
        styleSegment(segClaude, def == Assistant.CLAUDE)
        styleSegment(segGemini, def == Assistant.GEMINI)

        phrases.text = "Hey $n  →  ${def.label}\nHey Claude  →  Claude\nHey Gemini  →  Gemini\n\"OK\" works in place of \"Hey\"."
    }

    private class Step(val name: String, val why: String, val done: Boolean?, val fix: () -> Unit)

    // ---- views ----

    private fun stepRow(s: Step): View {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(14), 0, 0) }
        val dot = label(if (s.done == true) "✓" else "", 14f, bg, bold = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (s.done == true) setColor(ok) else { setColor(Color.TRANSPARENT); setStroke(dp(2), muted) }
            }
        }
        row.addView(dot, LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(14) })
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        words.addView(label(s.name, 16f, text, bold = true))
        words.addView(label(s.why, 13f, muted))
        row.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (s.done != true) row.addView(chip(if (s.done == null) "Open" else "Allow", filled = true) { s.fix() })
        return row
    }

    private fun segment(a: Assistant) = label(a.label, 16f, text, bold = true).apply {
        gravity = Gravity.CENTER; isClickable = true
        setOnClickListener {
            Hub.setDefault(this@MainActivity, a)
            Hub.listener?.let { it.pause(); it.resume() }
            refresh()
        }
    }

    private fun styleSegment(v: TextView, on: Boolean) {
        v.background = if (on) rounded(accent, dp(11)) else null
        v.setTextColor(if (on) Color.WHITE else muted)
    }

    private fun chip(t: String, filled: Boolean = false, onClick: () -> Unit) = label(t, 14f, if (filled) Color.WHITE else text, bold = true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(10), dp(16), dp(10))
        background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")),
            GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                if (filled) setColor(accent) else { setColor(Color.TRANSPARENT); setStroke(dp(1), line) }
            }, null)
        isClickable = true
        setOnClickListener { onClick() }
    }

    private fun cardView() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(card, dp(20))
        setPadding(dp(18), dp(16), dp(18), dp(18))
    }

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = r.toFloat() }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun wrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun cardParams() = full().apply { topMargin = dp(12) }
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    companion object { const val EXTRA_START = "start" }
}
