package com.sangamind.heyassistant

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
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
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * The app's one screen. The top panel is the state: its colour says whether Sangavox is
 * listening (orange), silenced by another app (amber) or off (graphite), your assistant's name
 * is set large, and the words it hears appear live under it. Below sit the few settings,
 * as plain rows rather than boxed cards.
 */
class MainActivity : Activity() {

    // ---- palette ----
    private val dark by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val bg get() = if (dark) 0xFF1B191F.toInt() else 0xFFF5F3F7.toInt()
    private val text get() = if (dark) 0xFFEEEBF3.toInt() else 0xFF1E1B22.toInt()
    private val muted get() = if (dark) 0xFF9C97A8.toInt() else 0xFF6B6675.toInt()
    private val hairline get() = if (dark) 0xFF2F2C36.toInt() else 0xFFDDD9E2.toInt()
    private val well get() = if (dark) 0xFF26232B.toInt() else 0xFFEAE6EE.toInt()

    private val signal = 0xFFEF7A3E.toInt()   // listening
    private val amber = 0xFFE9B545.toInt()    // silenced or paused
    private val graphite get() = if (dark) 0xFF3A3542.toInt() else 0xFF2B2830.toInt() // off
    private val alarm = 0xFFD9534F.toInt()    // failed to start
    private val ink = 0xFF1E1714.toInt()      // text on orange or amber
    private val paper = 0xFFF3EFF5.toInt()    // text on graphite or red

    private enum class Mood { LISTENING, HELD, OFF, FAILED }

    // ---- views ----
    private lateinit var hero: LinearLayout
    private lateinit var brand: TextView
    private lateinit var updatePill: TextView
    private lateinit var heyLabel: TextView
    private lateinit var nameView: TextView
    private lateinit var bars: WaveBars
    private lateinit var stateView: TextView
    private lateinit var heardView: TextView
    private lateinit var primary: TextView
    private lateinit var setupBlock: LinearLayout
    private lateinit var setupCount: TextView
    private lateinit var setupRows: LinearLayout
    private lateinit var opensTitle: TextView
    private lateinit var segClaude: TextView
    private lateinit var segGemini: TextView
    private lateinit var screenOffSwitch: Switch
    private lateinit var wakeRows: LinearLayout
    private lateinit var versionView: TextView
    private lateinit var totalsRow: LinearLayout
    private lateinit var logRows: LinearLayout

    private var heroColor = 0
    private var heroAnim: ValueAnimator? = null
    private var lastHeardShown = ""
    private var latest: Updater.Latest? = null
    private var checkedThisLaunch = false
    private var pendingStart = false

    private val display: Typeface by lazy {
        runCatching {
            Typeface.Builder(assets, "fonts/display.ttf").setFontVariationSettings("'wght' 720, 'wdth' 88, 'opsz' 72").build()
        }.getOrNull() ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heroColor = graphite
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = bg
        // Draw the panel behind the status bar on every Android version, not only 15+.
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(buildHero(), full())
        page.addView(buildBody(), full())

        val scroll = ScrollView(this).apply { setBackgroundColor(bg); addView(page); isFillViewport = true }
        // Once the panel scrolls away, a strip in the page colour sits under the status bar
        // so the clock never lands on top of settings text.
        val scrim = View(this).apply { setBackgroundColor(bg); alpha = 0f }
        var topInset = 0
        // The strip takes the panel's colour while the panel is under the status bar, then the
        // page colour; the clock and icons flip dark or light to stay readable on it.
        scroll.setOnScrollChangeListener { _, _, y, _, _ ->
            val overPage = y > hero.height - topInset
            scrim.setBackgroundColor(if (overPage) bg else heroColor)
            scrim.alpha = if (y > 0) 1f else 0f
            statusIcons(if (overPage) !dark else heroColor == signal || heroColor == amber)
        }
        val root = FrameLayout(this)
        root.addView(scroll, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))
        // The panel runs under the status bar; its content and the page end stay clear of the bars.
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val (top, bottom) = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.systemBars()).let { it.top to it.bottom }
            } else {
                @Suppress("DEPRECATION") (insets.systemWindowInsetTop to insets.systemWindowInsetBottom)
            }
            hero.setPadding(dp(24), top + dp(14), dp(24), dp(24))
            page.setPadding(0, 0, 0, bottom)
            topInset = top
            scrim.layoutParams = scrim.layoutParams.apply { height = top }
            insets
        }
        setContentView(root)
        scroll.requestApplyInsets()
        if (intent.getBooleanExtra(EXTRA_START, false)) start()
        if (intent.getBooleanExtra("open_skills", false)) startActivity(Intent(this, SkillsActivity::class.java))
        if (intent.getBooleanExtra(EXTRA_LOG, false)) hero.post { startLog() }
        intent.getStringExtra("log_text")?.let { logLine(it) }   // used by the emulator check
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("open_skills", false)) startActivity(Intent(this, SkillsActivity::class.java))
        if (intent.getBooleanExtra(EXTRA_LOG, false)) hero.post { startLog() }
        intent.getStringExtra("log_text")?.let { logLine(it) }
    }

    // ---- the daily log ----

    private var resumeAfterLog = false

    /** Asks Android's speech recogniser for one line (Indian English), then logs it. */
    private fun startLog() {
        val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say a meal or a set")
        if (i.resolveActivity(packageManager) == null) { typeLog(); return }
        // Free the mic for the recogniser; listening picks up again after.
        resumeAfterLog = Hub.listener != null
        Hub.listener?.pause()
        @Suppress("DEPRECATION") startActivityForResult(i, REQ_LOG)
    }

    @Deprecated("Activity result for the speech recogniser")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_LOG) return
        if (resumeAfterLog) { resumeAfterLog = false; Hub.listener?.resume() }
        val said = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
        logLine(said)
    }

    private fun typeLog() {
        val box = EditText(this).apply { hint = "two eggs and toast, or bench 80 for 8"; isSingleLine = true }
        val wrap = FrameLayout(this).apply { setPadding(dp(22), dp(8), dp(22), 0); addView(box) }
        val theme = if (dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
        AlertDialog.Builder(this, theme).setTitle("Log a meal or a set").setView(wrap)
            .setPositiveButton("Log") { _, _ -> logLine(box.text.toString()) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun logLine(said: String) {
        val e = Parser.parse(said)
        android.util.Log.i(ListenService.TAG, "log \"$said\" -> $e")
        if (e == null) {
            Toast.makeText(this, "Couldn't match \u201C$said\u201D to a food or an exercise. Long-press Log to type it.", Toast.LENGTH_LONG).show()
            return
        }
        DailyLog.add(this, e)
        hero.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        refreshLog()
    }

    private fun refreshLog() {
        val today = DailyLog.today(this)
        android.util.Log.i(ListenService.TAG, "today has ${today.size} entries of ${DailyLog.all(this).size}")
        val sum = today.mapNotNull { (it.entry as? Entry.Food)?.macros }.fold(Macros.ZERO) { a, b -> a + b }
        totalsRow.removeAllViews()
        listOf("${sum.p.toInt()} g" to "protein", "${sum.c.toInt()} g" to "carbs", "${sum.f.toInt()} g" to "fat", "${sum.kcal.toInt()}" to "kcal")
            .forEach { (v, k) ->
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(label(v, 22f, text, face = display))
                col.addView(label(k, 13f, muted))
                totalsRow.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
        logRows.removeAllViews()
        if (today.isEmpty()) {
            logRows.addView(label("Nothing logged yet. Tap Log and say a meal or a set, like \u201Ctwo eggs and toast\u201D or \u201Cbench 80 for 8\u201D. Or say \u201CHey ${cap(Hub.name(this))} log\u201D.", 14f, muted),
                full().apply { topMargin = dp(10) })
            return
        }
        today.reversed().forEach { saved -> logRows.addView(logRow(saved)) }
        logRows.addView(label("Food values are typical-portion estimates.", 12f, muted), full().apply { topMargin = dp(8) })
    }

    private fun logRow(saved: DailyLog.Saved): View {
        val e = saved.entry
        val (title, detail) = when (e) {
            is Entry.Food -> cap(e.text) to "${e.macros.p.toInt()} g protein, ${e.macros.kcal.toInt()} kcal"
            is Entry.Lift -> {
                val now = describe(e)
                val last = DailyLog.lastBefore(this, e.exercise, saved.at)
                e.exercise to (if (last != null) "$now. Last time ${describe(last)}" else now)
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, 0); isLongClickable = true
            addView(label(title, 16f, text, face = medium))
            addView(label(detail, 14f, muted))
            contentDescription = "$title. $detail. Long-press to remove."
            setOnLongClickListener {
                val theme = if (dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
                AlertDialog.Builder(this@MainActivity, theme).setMessage("Remove \u201C$title\u201D from today?")
                    .setPositiveButton("Remove") { _, _ -> DailyLog.remove(this@MainActivity, saved.at); refreshLog() }
                    .setNegativeButton("Keep", null).show()
                true
            }
        }
    }

    private fun describe(l: Entry.Lift): String {
        val parts = mutableListOf<String>()
        if (l.seconds > 0) parts += "${l.seconds} s hold"
        if (l.weightKg > 0) parts += "${trim(l.weightKg)} kg"
        if (l.reps > 0) parts += "${l.reps} reps"
        if (l.sets > 1) parts += "${l.sets} sets"
        return parts.joinToString(", ").ifEmpty { "logged" }
    }

    private fun trim(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    // ---- building ----

    private fun buildHero(): View {
        hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(38), dp(24), dp(24))
        }

        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        brand = label("Sangavox", 17f, paper, face = display)
        top.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        updatePill = label("Update ready", 14f, ink, face = medium).apply {
            setPadding(dp(14), dp(7), dp(14), dp(7)); visibility = View.GONE
            isClickable = true; setOnClickListener { update() }
        }
        top.addView(updatePill)
        hero.addView(top, full())

        heyLabel = label("Hey", 24f, paper, face = display)
        hero.addView(heyLabel, full().apply { topMargin = dp(44) })
        nameView = label("", 60f, paper, face = display).apply {
            setLineSpacing(0f, 0.9f); includeFontPadding = false
            isClickable = true; contentDescription = "Rename your assistant"
            setOnClickListener { renameDialog() }
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        hero.addView(nameView, full())

        val stateRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bars = WaveBars(this)
        stateRow.addView(bars, LinearLayout.LayoutParams(dp(34), dp(24)).apply { rightMargin = dp(12) })
        stateView = label("", 17f, paper, face = medium)
        stateRow.addView(stateView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        hero.addView(stateRow, full().apply { topMargin = dp(28) })

        heardView = label("", 18f, paper).apply { minLines = 2; maxLines = 2; setLineSpacing(dp(2).toFloat(), 1f) }
        hero.addView(heardView, full().apply { topMargin = dp(10) })

        primary = label("", 17f, ink, face = medium).apply {
            gravity = Gravity.CENTER; isClickable = true
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                if (Hub.listener != null) stopListening() else start()
            }
        }
        hero.addView(primary, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(22) })
        return hero
    }

    private fun buildBody(): View {
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(8), dp(24), dp(28)) }

        // Today: what you ate and lifted, said out loud. Daily use, so it sits first.
        val todayHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        todayHead.addView(label("Today", 20f, text, face = display), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        todayHead.addView(fillButton("Log") { startLog() }.apply {
            contentDescription = "Log a meal or a set by voice. Long-press to type it."
            setOnLongClickListener { typeLog(); true }
        })
        body.addView(todayHead, full().apply { topMargin = dp(22) })
        totalsRow = LinearLayout(this)
        body.addView(totalsRow, full().apply { topMargin = dp(14) })
        logRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(logRows, full().apply { topMargin = dp(6) })
        body.addView(rule(), full().apply { topMargin = dp(18) })

        // Setup: only while something is still missing.
        setupBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val setupHead = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
        setupHead.addView(label("Finish setup", 20f, text, face = display), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        setupCount = label("", 14f, muted)
        setupHead.addView(setupCount)
        setupBlock.addView(setupHead, full().apply { topMargin = dp(20) })
        setupRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupBlock.addView(setupRows, full())
        setupBlock.addView(rule(), full().apply { topMargin = dp(22) })
        body.addView(setupBlock, full())

        // Which app your name opens.
        opensTitle = label("", 17f, text, face = medium)
        body.addView(opensTitle, full().apply { topMargin = dp(22) })
        val seg = LinearLayout(this).apply { background = rounded(well, dp(16)); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        segClaude = segment(Assistant.CLAUDE); segGemini = segment(Assistant.GEMINI)
        seg.addView(segClaude, LinearLayout.LayoutParams(0, dp(48), 1f))
        seg.addView(segGemini, LinearLayout.LayoutParams(0, dp(48), 1f))
        body.addView(seg, full().apply { topMargin = dp(12) })

        screenOffSwitch = Switch(this).apply {
            text = "Keep listening with the screen off"; textSize = 16f; setTextColor(this@MainActivity.text)
            isChecked = Hub.screenOff(this@MainActivity)
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(signal, muted))
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(0x66EF7A3E, hairline))
            setOnCheckedChangeListener { _, on -> Hub.setScreenOff(this@MainActivity, on) }
            minHeight = dp(56)
        }
        body.addView(screenOffSwitch, full().apply { topMargin = dp(14) })
        body.addView(rule(), full().apply { topMargin = dp(10) })

        // What to say.
        body.addView(label("What to say", 17f, text, face = medium), full().apply { topMargin = dp(22) })
        wakeRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(wakeRows, full().apply { topMargin = dp(4) })
        body.addView(label("\u201COkay\u201D works in place of \u201CHey\u201D.", 14f, muted), full().apply { topMargin = dp(10) })
        body.addView(rule(), full().apply { topMargin = dp(22) })

        // Try it without the wake word.
        body.addView(label("Open voice now", 17f, text, face = medium), full().apply { topMargin = dp(22) })
        val tries = LinearLayout(this)
        tries.addView(outlineButton("Claude voice") { test(Assistant.CLAUDE) }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { rightMargin = dp(10) })
        tries.addView(outlineButton("Gemini Live") { test(Assistant.GEMINI) }, LinearLayout.LayoutParams(0, dp(50), 1f))
        body.addView(tries, full().apply { topMargin = dp(12) })

        // Sangamind skills review.
        body.addView(rule(), full().apply { topMargin = dp(24) })
        val skillsScore = runCatching {
            org.json.JSONObject(assets.open("skills-review.json").bufferedReader().use { it.readText() })
                .getJSONObject("overall").getInt("score")
        }.getOrNull()
        val skillsRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(60); isClickable = true
            contentDescription = "Open the Sangamind skills review"
            setOnClickListener { startActivity(Intent(this@MainActivity, SkillsActivity::class.java)) }
        }
        skillsRow.addView(label("Sangamind skills review", 17f, text, face = medium), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (skillsScore != null) skillsRow.addView(label("$skillsScore / 100", 15f, muted))
        skillsRow.addView(label("\u203A", 24f, muted).apply { setPadding(dp(12), 0, 0, dp(3)) })
        body.addView(skillsRow, full().apply { topMargin = dp(6) })

        // Footer.
        val foot = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        versionView = label("Version ${Updater.installedName(this)}", 14f, muted)
        foot.addView(versionView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        foot.addView(label("Check for updates", 14f, text, face = medium).apply {
            setPadding(dp(12), dp(12), 0, dp(12)); isClickable = true
            setOnClickListener { checkForUpdate(manual = true) }
        })
        body.addView(foot, full().apply { topMargin = dp(30) })
        body.addView(label("Listening happens on your phone. Nothing you say is recorded or sent anywhere.", 13f, muted), full().apply { topMargin = dp(2) })
        return body
    }

    // ---- lifecycle ----

    override fun onResume() {
        super.onResume()
        Hub.onChange = { refresh() }
        refresh()
        refreshLog()
        if (!checkedThisLaunch) { checkedThisLaunch = true; checkForUpdate(manual = false) }
    }

    override fun onPause() { Hub.onChange = null; super.onPause() }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        refresh()
        if (micAllowed() && pendingStart) { pendingStart = false; start() }
        else if (!micAllowed()) Toast.makeText(this, "Sangavox needs the microphone to hear its name", Toast.LENGTH_LONG).show()
    }

    // ---- actions ----

    private fun start() {
        if (!micAllowed()) { pendingStart = true; askMic(); return }
        Hub.setEnabled(this, true)
        Hub.report(state = "Starting…")
        startForegroundService(Intent(this, ListenService::class.java))
    }

    private fun stopListening() {
        Hub.setEnabled(this, false)
        stopService(Intent(this, ListenService::class.java))
        hero.postDelayed({ refresh() }, 250)
    }

    private fun test(a: Assistant) {
        if (Hub.listener == null && micAllowed()) startForegroundService(Intent(this, ListenService::class.java))
        hero.postDelayed({ Hub.listener?.let { it.pause(); it.open(a) } ?: Hub.open(this, a) }, 500)
    }

    private fun checkForUpdate(manual: Boolean) {
        if (manual) versionView.text = "Checking…"
        Updater.check { l ->
            latest = l
            val newer = l != null && l.code > Updater.installedCode(this)
            versionView.text = "Version ${Updater.installedName(this)}"
            updatePill.visibility = if (newer) View.VISIBLE else View.GONE
            if (manual) Toast.makeText(this, when {
                l == null -> "Couldn't reach GitHub. Check your connection."
                newer -> "Version ${l.name} is ready. Tap Update ready at the top."
                else -> "You have the latest version"
            }, Toast.LENGTH_SHORT).show()
        }
    }

    private fun update() {
        updatePill.text = "Downloading…"
        Updater.downloadAndInstall(this) { msg -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
    }

    private fun renameDialog() {
        val box = EditText(this).apply {
            setText(cap(Hub.name(this@MainActivity))); setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            isSingleLine = true; hint = "Jarvis, Friday, Max…"
        }
        val wrap = FrameLayout(this).apply { setPadding(dp(22), dp(8), dp(22), 0); addView(box) }
        val theme = if (dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
        val d = AlertDialog.Builder(this, theme)
            .setTitle("Name your assistant")
            .setMessage("One word. You'll wake it with \u201CHey\u201D and this name.")
            .setView(wrap)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).apply {
                setTextColor(signal)
                setOnClickListener { if (saveName(box.text.toString())) d.dismiss() }
            }
            d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(muted)
        }
        d.show()
    }

    /** Saves a typed name; false, with a message saying why, if it can't be used. */
    private fun saveName(typed: String): Boolean {
        val n = Phrases.cleanName(typed)
        val problem = when {
            n == null -> "Use one word of letters, and not Claude, Gemini, Hey or Okay"
            !Hub.knowsWord(this, n) -> "\u201C${typed.trim()}\u201D isn't in the offline dictionary, so Sangavox can't hear it. Try another name."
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

    private fun mood(): Mood {
        val s = Hub.state
        return when {
            Hub.listener == null -> if (s.startsWith("Couldn't") || s.startsWith("Speech model failed")) Mood.FAILED else Mood.OFF
            s == "Listening" -> Mood.LISTENING
            s.startsWith("Speech model failed") || s.startsWith("Couldn't") -> Mood.FAILED
            else -> Mood.HELD
        }
    }

    private fun refresh() {
        val n = cap(Hub.name(this))
        val def = Hub.default(this)
        val mood = mood()

        // Panel colour and the text on it.
        val (fill, on) = when (mood) {
            Mood.LISTENING -> signal to ink
            Mood.HELD -> amber to ink
            Mood.OFF -> graphite to paper
            Mood.FAILED -> alarm to paper
        }
        paintHero(fill)
        listOf(brand, heyLabel, nameView, stateView, heardView).forEach { it.setTextColor(on) }
        heyLabel.alpha = 0.7f; heardView.alpha = 0.85f
        bars.color = on
        bars.live = mood == Mood.LISTENING
        statusIcons(on == ink)
        updatePill.background = rounded(if (on == ink) 0x33000000 else signal, dp(20))
        updatePill.setTextColor(ink)

        nameView.text = n
        stateView.text = when (mood) {
            Mood.LISTENING -> "Listening"
            Mood.OFF -> "Off"
            else -> Hub.state
        }

        val heard = Hub.lastHeard
        heardView.text = when {
            mood == Mood.LISTENING && heard.isNotEmpty() -> "\u201C$heard\u201D"
            mood == Mood.LISTENING -> "Say \u201CHey $n\u201D to open ${def.label} voice."
            mood == Mood.HELD && Hub.state.startsWith("Silenced") -> "It picks up again by itself when the other app lets go of the mic."
            mood == Mood.HELD -> "Listening starts again when you leave ${def.label}."
            mood == Mood.FAILED -> "Tap Start to try again. If it keeps failing, reinstall the latest version."
            else -> "Start it once and it keeps listening in the background."
        }
        if (heard.isNotEmpty() && heard != lastHeardShown) { lastHeardShown = heard; bars.pulse() }

        val running = Hub.listener != null
        primary.text = if (running) "Stop listening" else "Start listening"
        primary.setTextColor(when { !running -> ink; on == ink -> fill; else -> paper })
        primary.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),
            rounded(if (running) (if (on == ink) ink else 0x33FFFFFF) else signal, dp(28)), null)
        primary.contentDescription = primary.text

        // Setup.
        val steps = buildList {
            add(Step("Microphone", "So it can hear \u201CHey $n\u201D", micAllowed()) { askMic() })
            add(Step("Accessibility", "Taps the voice button in ${def.label} for you", Hub.accessibilityOn) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            add(Step("Battery", "Stops your phone from putting it to sleep", batteryFree()) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            })
            if (needsAutostart()) add(Step("Autostart", "Lets it come back after a restart", null) { openAutostart() })
        }
        val done = steps.count { it.done == true }
        val required = steps.count { it.done != null }
        setupBlock.visibility = if (done == required) View.GONE else View.VISIBLE
        setupCount.text = "$done of $required done"
        setupRows.removeAllViews()
        steps.forEach { setupRows.addView(stepRow(it)) }

        opensTitle.text = "\u201CHey $n\u201D opens"
        styleSegment(segClaude, def == Assistant.CLAUDE)
        styleSegment(segGemini, def == Assistant.GEMINI)
        screenOffSwitch.isChecked = Hub.screenOff(this)

        wakeRows.removeAllViews()
        listOf("Hey $n" to def.label, "Hey $n log" to "Today's log", "Hey Claude" to "Claude", "Hey Gemini" to "Gemini Live").forEach { (say, opens) ->
            wakeRows.addView(wakeRow(say, opens))
        }
    }

    /** Dark clock and icons on a light background, light ones on a dark background. */
    private fun statusIcons(darkIcons: Boolean) {
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.setSystemBarsAppearance(
            if (darkIcons) WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS else 0,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
    }

    private fun paintHero(target: Int) {
        val shape = GradientDrawable().apply {
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(32).toFloat(), dp(32).toFloat(), dp(32).toFloat(), dp(32).toFloat())
            setColor(heroColor)
        }
        hero.background = shape
        if (target == heroColor) return
        heroAnim?.cancel()
        val motion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        if (!motion) { heroColor = target; shape.setColor(target); return }
        heroAnim = ValueAnimator.ofArgb(heroColor, target).apply {
            duration = 320
            addUpdateListener { heroColor = it.animatedValue as Int; shape.setColor(heroColor) }
            start()
        }
    }

    private class Step(val name: String, val why: String, val done: Boolean?, val fix: () -> Unit)

    // ---- small views ----

    private fun stepRow(s: Step): View {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(16), 0, 0) }
        val mark = label(if (s.done == true) "\u2713" else "", 13f, bg, face = medium).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (s.done == true) setColor(muted) else { setColor(Color.TRANSPARENT); setStroke(dp(2), signal) }
            }
            contentDescription = if (s.done == true) "Done" else "Not done"
        }
        r.addView(mark, LinearLayout.LayoutParams(dp(22), dp(22)).apply { rightMargin = dp(14) })
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        words.addView(label(s.name, 16f, if (s.done == true) muted else text, face = medium))
        words.addView(label(s.why, 13f, muted))
        r.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (s.done != true) r.addView(fillButton(if (s.done == null) "Open" else "Allow") { s.fix() })
        return r
    }

    private fun wakeRow(say: String, opens: String) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(48)
        addView(label("\u201C$say\u201D", 17f, text), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(label(opens, 15f, muted))
    }

    private fun segment(a: Assistant) = label(a.label, 16f, text, face = medium).apply {
        gravity = Gravity.CENTER; isClickable = true
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            Hub.setDefault(this@MainActivity, a)
            Hub.listener?.let { l -> l.pause(); l.resume() }
            refresh()
        }
    }

    private fun styleSegment(v: TextView, on: Boolean) {
        v.background = if (on) rounded(if (dark) text else 0xFF1E1B22.toInt(), dp(12)) else null
        v.setTextColor(if (on) bg else muted)
        v.isSelected = on
    }

    private fun fillButton(t: String, onClick: () -> Unit) = label(t, 14f, ink, face = medium).apply {
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(10), dp(18), dp(10))
        background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(signal, dp(20)), null)
        isClickable = true; setOnClickListener { onClick() }
    }

    private fun outlineButton(t: String, onClick: () -> Unit) = label(t, 15f, text, face = medium).apply {
        gravity = Gravity.CENTER
        background = RippleDrawable(ColorStateList.valueOf(0x22888888),
            GradientDrawable().apply { cornerRadius = dp(25).toFloat(); setStroke(dp(1), hairline); setColor(Color.TRANSPARENT) }, null)
        isClickable = true; setOnClickListener { onClick() }
    }

    private fun rule() = View(this).apply {
        setBackgroundColor(hairline)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
    }

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = r.toFloat() }

    private fun label(t: String, size: Float, color: Int, face: Typeface? = null) = TextView(this).apply {
        text = t; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(color)
        if (face != null) typeface = face
    }

    private fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    companion object {
        const val EXTRA_START = "start"
        const val EXTRA_LOG = "log"
        private const val REQ_LOG = 41
    }
}
