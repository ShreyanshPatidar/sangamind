package com.sangamind.heyassistant

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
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
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * The app's one screen: a header with status, the big animated listen button and what to say,
 * a setup checklist while anything is missing, then your assistant, wake words and tests.
 */
class MainActivity : Activity() {
    private val bg = Color.parseColor("#0B0E1F")
    private val card = Color.parseColor("#161A35")
    private val divider = Color.parseColor("#232848")
    private val text = Color.parseColor("#F2F3F8")
    private val muted = Color.parseColor("#8E94BA")
    private val accent = Color.parseColor("#FF7A2F")
    private val ok = Color.parseColor("#3DD68C")
    private val claudeColor = Color.parseColor("#D97757")
    private val geminiColor = Color.parseColor("#5B8DEF")

    private lateinit var statusChip: TextView
    private lateinit var wave: WaveButton
    private lateinit var sayLine: TextView
    private lateinit var subLine: TextView
    private lateinit var setupCard: LinearLayout
    private lateinit var setupTitle: TextView
    private lateinit var setupProgress: ProgressBar
    private lateinit var setupRows: LinearLayout
    private lateinit var nameValue: TextView
    private lateinit var segClaude: TextView
    private lateinit var segGemini: TextView
    private lateinit var screenOffSwitch: Switch
    private lateinit var wakeRows: LinearLayout
    private lateinit var updateCard: LinearLayout
    private lateinit var updateTitle: TextView
    private lateinit var updateSub: TextView
    private lateinit var versionValue: TextView
    private var latest: Updater.Latest? = null
    private var checkedThisLaunch = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(28))
        }

        // Header: logo, app name, status.
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
        }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(10) })
        header.addView(label("Sangavox", 18f, text, medium = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        statusChip = label("", 13f, text, medium = true).apply { setPadding(dp(12), dp(6), dp(12), dp(6)) }
        header.addView(statusChip)
        col.addView(header, full().apply { topMargin = dp(8) })

        // Update banner, only when a newer version is out.
        updateCard = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.parseColor("#2A1A10"), dp(16))
            setPadding(dp(16), dp(12), dp(12), dp(12))
            visibility = View.GONE
        }
        val updWords = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        updateTitle = label("", 15f, text, medium = true)
        updateSub = label("", 13f, muted)
        updWords.addView(updateTitle); updWords.addView(updateSub)
        updateCard.addView(updWords, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        updateCard.addView(pillButton("Update") { update() })
        col.addView(updateCard, full().apply { topMargin = dp(14) })

        // Hero.
        wave = WaveButton(this).apply { setOnClickListener { if (Hub.listener != null) stopListening() else start() } }
        col.addView(wave, LinearLayout.LayoutParams(dp(250), dp(250)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(20)
        })
        sayLine = label("", 30f, text, medium = true).apply { gravity = Gravity.CENTER }
        col.addView(sayLine, full().apply { topMargin = dp(4) })
        subLine = label("", 15f, muted).apply { gravity = Gravity.CENTER }
        col.addView(subLine, full().apply { topMargin = dp(6); bottomMargin = dp(14) })

        // Setup checklist, only while something is missing.
        setupCard = cardView(padded = true)
        setupTitle = label("", 16f, text, medium = true)
        setupCard.addView(setupTitle)
        setupProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(divider)
        }
        setupCard.addView(setupProgress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(10) })
        setupRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupCard.addView(setupRows)
        col.addView(setupCard, full().apply { topMargin = dp(10) })

        // Your assistant.
        col.addView(section("YOUR ASSISTANT"))
        val assistantCard = cardView()
        nameValue = label("", 16f, text, medium = true)
        assistantCard.addView(row("Name", null, nameValue, chevron = true) { renameDialog() })
        assistantCard.addView(line())
        val opens = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        opens.addView(label("Your name opens", 16f, text))
        val seg = LinearLayout(this).apply { background = rounded(bg, dp(14)); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        segClaude = segment(Assistant.CLAUDE); segGemini = segment(Assistant.GEMINI)
        seg.addView(segClaude, LinearLayout.LayoutParams(0, dp(44), 1f))
        seg.addView(segGemini, LinearLayout.LayoutParams(0, dp(44), 1f))
        opens.addView(seg, full().apply { topMargin = dp(10) })
        assistantCard.addView(opens)
        assistantCard.addView(line())
        screenOffSwitch = Switch(this).apply {
            isChecked = Hub.screenOff(this@MainActivity)
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(accent, muted))
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(Color.parseColor("#66FF7A2F"), divider))
            setOnCheckedChangeListener { _, on -> Hub.setScreenOff(this@MainActivity, on) }
        }
        assistantCard.addView(row("Listen with screen off", "Uses a little more battery", screenOffSwitch) { screenOffSwitch.toggle() })
        col.addView(assistantCard, full())

        // Wake words.
        col.addView(section("WAKE WORDS"))
        wakeRows = cardView()
        col.addView(wakeRows, full())

        // Try it.
        col.addView(section("TRY IT"))
        val tryCard = cardView()
        tryCard.addView(row("Open Claude voice", "Without saying anything", appBadge(Assistant.CLAUDE, small = true), chevron = true) { test(Assistant.CLAUDE) })
        tryCard.addView(line())
        tryCard.addView(row("Open Gemini Live", "Without saying anything", appBadge(Assistant.GEMINI, small = true), chevron = true) { test(Assistant.GEMINI) })
        col.addView(tryCard, full())

        col.addView(section("ABOUT"))
        val aboutCard = cardView()
        versionValue = label("", 14f, muted)
        aboutCard.addView(row("Version ${Updater.installedName(this)}", null, versionValue, chevron = true) { checkForUpdate(manual = true) })
        col.addView(aboutCard, full())

        col.addView(label("Works offline. Nothing you say is recorded or sent anywhere.", 13f, muted).apply {
            gravity = Gravity.CENTER
        }, full().apply { topMargin = dp(20) })

        val scroll = ScrollView(this).apply { setBackgroundColor(bg); addView(col); isFillViewport = true }
        // Keep content clear of the status bar and gesture bar on edge-to-edge phones.
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom); insets
        }
        setContentView(scroll)
        if (intent.getBooleanExtra(EXTRA_START, false)) start()
    }

    override fun onPause() { Hub.onChange = null; super.onPause() }

    override fun onResume() {
        super.onResume(); Hub.onChange = { refresh() }; refresh()
        if (!checkedThisLaunch) { checkedThisLaunch = true; checkForUpdate(manual = false) }
    }
    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        refresh()
        if (micAllowed() && pendingStart) { pendingStart = false; start() }
    }

    // ---- actions ----

    private var pendingStart = false

    private fun start() {
        if (!micAllowed()) { pendingStart = true; askMic(); return }
        Hub.setEnabled(this, true)
        startForegroundService(Intent(this, ListenService::class.java))
        wave.postDelayed({ refresh() }, 400)
    }

    private fun stopListening() {
        Hub.setEnabled(this, false)
        stopService(Intent(this, ListenService::class.java))
        wave.postDelayed({ refresh() }, 300)
    }

    private fun test(a: Assistant) {
        if (Hub.listener == null && micAllowed()) startForegroundService(Intent(this, ListenService::class.java))
        wave.postDelayed({ Hub.listener?.let { it.pause(); it.open(a) } ?: Hub.open(this, a) }, 500)
    }

    private fun checkForUpdate(manual: Boolean) {
        versionValue.text = "Checking…"
        Updater.check { l ->
            latest = l
            val newer = l != null && l.code > Updater.installedCode(this)
            versionValue.text = when { l == null -> "Can't check now"; newer -> "Update ready"; else -> "Up to date" }
            if (newer) {
                updateTitle.text = "Update available"
                updateSub.text = "Version ${l!!.name} · you have ${Updater.installedName(this)}"
                updateCard.visibility = View.VISIBLE
            } else {
                updateCard.visibility = View.GONE
                if (manual && l != null) Toast.makeText(this, "You have the latest version", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun update() {
        Updater.downloadAndInstall(this) { msg -> updateSub.text = msg }
    }

    private fun renameDialog() {
        val box = EditText(this).apply {
            setText(cap(Hub.name(this@MainActivity))); setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            isSingleLine = true; hint = "Jarvis, Friday, Max…"
        }
        val wrap = FrameLayout(this).apply { setPadding(dp(22), dp(8), dp(22), 0); addView(box) }
        val d = AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Name your assistant")
            .setMessage("One word. You'll wake it with \"Hey\" and this name.")
            .setView(wrap)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).apply {
                setTextColor(accent)
                setOnClickListener { if (saveName(box.text.toString())) d.dismiss() }
            }
            d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(muted)
        }
        d.show()
    }

    /** Saves a typed name; false (with a message) if it can't be used. */
    private fun saveName(typed: String): Boolean {
        val n = Phrases.cleanName(typed)
        val problem = when {
            n == null -> "Use one word of letters, and not Claude, Gemini, Hey or OK"
            !Hub.knowsWord(this, n) -> "\"${typed.trim()}\" isn't in the offline dictionary, so it can't be heard. Try another name."
            else -> null
        }
        if (problem != null) { Toast.makeText(this, problem, Toast.LENGTH_LONG).show(); return false }
        Hub.setName(this, n!!)
        Hub.listener?.let { it.pause(); it.resume() }
        refresh()
        return true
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
        val def = Hub.default(this)
        val running = Hub.listener != null
        val listening = running && Hub.state == "Listening"

        statusChip.text = when { listening -> "●  Listening"; running -> "Paused"; else -> "Off" }
        statusChip.setTextColor(if (listening) ok else muted)
        statusChip.background = rounded(if (listening) Color.parseColor("#163A2E") else card, dp(20))

        wave.listening = running
        sayLine.text = SpannableStringBuilder("Hey ").apply {
            val s = length; append(n)
            setSpan(ForegroundColorSpan(accent), s, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        subLine.text = buildString {
            append(when {
                listening -> "Say it any time to open ${def.label} voice"
                running -> Hub.state
                else -> "Tap the button to start listening"
            })
            if (running && Hub.lastHeard.isNotEmpty()) append("\nLast heard: \u201C${Hub.lastHeard}\u201D")
        }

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
        setupTitle.text = "Finish setup  ·  $done of $required"
        setupProgress.max = required; setupProgress.progress = done
        setupRows.removeAllViews()
        steps.forEach { setupRows.addView(stepRow(it)) }

        nameValue.text = n
        styleSegment(segClaude, def == Assistant.CLAUDE, claudeColor)
        styleSegment(segGemini, def == Assistant.GEMINI, geminiColor)
        screenOffSwitch.isChecked = Hub.screenOff(this)

        wakeRows.removeAllViews()
        val words = listOf("Hey $n" to def, "Hey Claude" to Assistant.CLAUDE, "Hey Gemini" to Assistant.GEMINI)
        // "Okay" works in place of "Hey" for all of them.
        words.forEachIndexed { i, (phrase, app) ->
            if (i > 0) wakeRows.addView(line())
            wakeRows.addView(row("\u201C$phrase\u201D", "or \u201C${phrase.replace("Hey", "Okay")}\u201D", appBadge(app)) {})
        }
    }

    private class Step(val name: String, val why: String, val done: Boolean?, val fix: () -> Unit)

    // ---- views ----

    private fun stepRow(s: Step): View {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(16), 0, 0) }
        val dot = label(if (s.done == true) "✓" else "", 13f, bg, medium = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (s.done == true) setColor(ok) else { setColor(Color.TRANSPARENT); setStroke(dp(2), muted) }
            }
        }
        r.addView(dot, LinearLayout.LayoutParams(dp(24), dp(24)).apply { rightMargin = dp(14) })
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        words.addView(label(s.name, 16f, if (s.done == true) muted else text, medium = true))
        words.addView(label(s.why, 13f, muted))
        r.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (s.done != true) r.addView(pillButton(if (s.done == null) "Open" else "Allow") { s.fix() })
        return r
    }

    /** A settings row: title, optional subtitle, something on the right, optional chevron. */
    private fun row(title: String, sub: String?, end: View?, chevron: Boolean = false, onClick: () -> Unit): View {
        val r = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(12), dp(14))
            minimumHeight = dp(56)
            background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#22FFFFFF")), null, null)
            isClickable = true; setOnClickListener { onClick() }
        }
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        words.addView(label(title, 16f, text))
        if (sub != null) words.addView(label(sub, 13f, muted).apply { setPadding(0, dp(2), 0, 0) })
        r.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (end != null) r.addView(end)
        if (chevron) r.addView(label("›", 24f, muted).apply { setPadding(dp(10), 0, dp(4), dp(3)) })
        return r
    }

    /** Small coloured tag naming an app. */
    private fun appBadge(a: Assistant, small: Boolean = false): TextView {
        val c = if (a == Assistant.CLAUDE) claudeColor else geminiColor
        return label(a.label, if (small) 12f else 13f, c, medium = true).apply {
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = rounded(Color.argb(40, Color.red(c), Color.green(c), Color.blue(c)), dp(10))
        }
    }

    private fun segment(a: Assistant) = label(a.label, 15f, text, medium = true).apply {
        gravity = Gravity.CENTER; isClickable = true
        setOnClickListener {
            Hub.setDefault(this@MainActivity, a)
            Hub.listener?.let { it.pause(); it.resume() }
            refresh()
        }
    }

    private fun styleSegment(v: TextView, on: Boolean, color: Int) {
        v.background = if (on) rounded(color, dp(11)) else null
        v.setTextColor(if (on) Color.WHITE else muted)
    }

    private fun pillButton(t: String, onClick: () -> Unit) = label(t, 14f, Color.WHITE, medium = true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(9), dp(18), dp(9))
        background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")), rounded(accent, dp(20)), null)
        isClickable = true; setOnClickListener { onClick() }
    }

    private fun section(t: String) = label(t, 12f, muted, medium = true).apply {
        letterSpacing = 0.14f
        setPadding(dp(6), dp(24), 0, dp(8))
    }

    private fun line() = View(this).apply {
        setBackgroundColor(divider)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { marginStart = dp(16) }
    }

    private fun cardView(padded: Boolean = false) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(card, dp(20))
        clipToOutline = true
        if (padded) setPadding(dp(18), dp(16), dp(18), dp(18))
    }

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = r.toFloat() }

    private fun label(t: String, size: Float, color: Int, medium: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    companion object { const val EXTRA_START = "start" }
}
