package com.sangamind.heyassistant

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

/**
 * The Sangamind skills review: every skill with its score out of 100, a blunt verdict, and
 * what it takes to reach 90. Read from assets/skills-review.json, which ships with each build.
 * Tap a skill to open its problems and its path to 90.
 */
class SkillsActivity : Activity() {
    private val dark by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val bg get() = if (dark) 0xFF1B191F.toInt() else 0xFFF5F3F7.toInt()
    private val text get() = if (dark) 0xFFEEEBF3.toInt() else 0xFF1E1B22.toInt()
    private val muted get() = if (dark) 0xFF9C97A8.toInt() else 0xFF6B6675.toInt()
    private val hairline get() = if (dark) 0xFF2F2C36.toInt() else 0xFFDDD9E2.toInt()
    private val good = 0xFF3FA66B.toInt()
    private val okay = 0xFFE9B545.toInt()
    private val poor = 0xFFE0614A.toInt()

    private val display: Typeface by lazy {
        runCatching {
            Typeface.Builder(assets, "fonts/display.ttf").setFontVariationSettings("'wght' 700, 'wdth' 90, 'opsz' 48").build()
        }.getOrNull() ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(16), dp(24), dp(32)) }
        col.addView(label("\u2190  Back", 15f, muted, medium).apply {
            setPadding(0, dp(12), dp(12), dp(12)); isClickable = true; setOnClickListener { finish() }
        })

        val review = runCatching {
            JSONObject(assets.open("skills-review.json").bufferedReader().use { it.readText() })
        }.getOrNull()

        if (review == null) {
            col.addView(label("The skills review isn't in this version. Update Sangavox to get it.", 17f, text), full().apply { topMargin = dp(24) })
        } else {
            val overall = review.getJSONObject("overall")
            col.addView(label("Sangamind skills", 30f, text, display), full().apply { topMargin = dp(8) })
            col.addView(label("Reviewed ${review.optString("generated")}. Target: 90 for every skill.", 14f, muted), full().apply { topMargin = dp(4) })

            val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            head.addView(scoreBadge(overall.getInt("score"), big = true))
            head.addView(label(overall.getString("verdict"), 15f, text).apply { setPadding(dp(16), 0, 0, 0) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            col.addView(head, full().apply { topMargin = dp(22) })

            col.addView(label("Fix these first", 18f, text, medium), full().apply { topMargin = dp(26) })
            numbered(overall.getJSONArray("top_fixes")).forEach { col.addView(it) }
            col.addView(rule(), full().apply { topMargin = dp(22) })

            val skills = review.getJSONArray("skills")
            val list = (0 until skills.length()).map { skills.getJSONObject(it) }.sortedBy { it.getInt("score") }
            col.addView(label("All ${list.size} skills, weakest first", 18f, text, medium), full().apply { topMargin = dp(22) })
            list.forEach { col.addView(skillRow(it)) }
            col.addView(label("How they were scored: ${review.optString("rubric")}", 13f, muted), full().apply { topMargin = dp(24) })
        }

        val scroll = ScrollView(this).apply { setBackgroundColor(bg); addView(col) }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val (t, b) = if (Build.VERSION.SDK_INT >= 30) insets.getInsets(WindowInsets.Type.systemBars()).let { it.top to it.bottom }
                else @Suppress("DEPRECATION") (insets.systemWindowInsetTop to insets.systemWindowInsetBottom)
            v.setPadding(0, t, 0, b); insets
        }
        setContentView(scroll)
    }

    private fun skillRow(s: JSONObject): View {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(16), 0, dp(16)) }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(scoreBadge(s.getInt("score")))
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        words.addView(label(s.getString("name"), 17f, text, medium))
        words.addView(label(s.getString("verdict"), 14f, muted).apply { setPadding(0, dp(2), 0, 0) })
        top.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val chevron = label("+", 22f, muted).apply { setPadding(dp(12), 0, 0, 0) }
        top.addView(chevron)
        wrap.addView(top, full())

        val detail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(58), dp(8), 0, 0) }
        detail.addView(section("What it does", s.optString("does")))
        detail.addView(section("What's inside", s.optString("contains")))
        list(detail, "Problems", s.optJSONArray("problems"), numbered = false)
        list(detail, "To reach 90", s.optJSONArray("to_90"), numbered = true)
        list(detail, "Overlaps", s.optJSONArray("overlaps"), numbered = false)
        wrap.addView(detail, full())

        top.isClickable = true
        top.contentDescription = "${s.getString("name")}, ${s.getInt("score")} out of 100. Tap for details."
        top.setOnClickListener {
            val open = detail.visibility != View.VISIBLE
            detail.visibility = if (open) View.VISIBLE else View.GONE
            chevron.text = if (open) "\u2212" else "+"
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(wrap, full()); box.addView(rule(), full())
        return box
    }

    private fun section(title: String, body: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0)
        addView(label(title, 14f, text, medium))
        addView(label(body, 14f, muted).apply { setPadding(0, dp(2), 0, 0) })
    }

    private fun list(into: LinearLayout, title: String, items: JSONArray?, numbered: Boolean) {
        if (items == null || items.length() == 0) return
        into.addView(label(title, 14f, text, medium).apply { setPadding(0, dp(12), 0, dp(2)) })
        for (i in 0 until items.length()) {
            val mark = if (numbered) "${i + 1}." else "\u2022"
            into.addView(label("$mark  ${items.getString(i)}", 14f, muted).apply { setPadding(0, dp(3), 0, 0) })
        }
    }

    private fun numbered(items: JSONArray) = (0 until items.length()).map { i ->
        label("${i + 1}.  ${items.getString(i)}", 15f, text).apply { setPadding(0, dp(10), 0, 0) }
    }

    private fun scoreBadge(score: Int, big: Boolean = false): TextView {
        val c = when { score >= 90 -> good; score >= 70 -> okay; else -> poor }
        val size = if (big) 68 else 44
        return label("$score", if (big) 28f else 17f, Color.WHITE, display).apply {
            gravity = Gravity.CENTER
            setTextColor(if (score >= 70 && score < 90) 0xFF221B0C.toInt() else Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
            contentDescription = "$score out of 100"
        }
    }

    private fun rule() = View(this).apply { setBackgroundColor(hairline); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1) }

    private fun label(t: String, size: Float, color: Int, face: Typeface? = null) = TextView(this).apply {
        text = t; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(color)
        if (face != null) typeface = face
        setLineSpacing(dp(2).toFloat(), 1f)
    }

    private fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}
