package com.sangamind.heyassistant

import android.content.Context
import android.content.Intent
import android.os.SystemClock

/** An app the wake word can open, and the words on its voice button. */
enum class Assistant(val label: String, val pkg: String, private val voiceButton: List<String>) {
    CLAUDE("Claude", "com.anthropic.claude", listOf("voice mode")),
    GEMINI("Gemini", "com.google.android.apps.bard", listOf("gemini live", "start live", "live"));

    /** True when an element's description or text is this app's voice button. */
    fun isVoiceButton(desc: CharSequence?, text: CharSequence?): Boolean {
        val words = listOfNotNull(desc, text).map { it.toString().trim().lowercase() }
        return words.any { w -> voiceButton.any { b -> w == b || (b.contains(' ') && w.contains(b)) } }
    }
}

/** Shared state between the listener, the accessibility service and the screen. */
object Hub {
    private const val PRESS_WINDOW_MS = 15_000L

    @Volatile private var pressUntil = 0L
    @Volatile var waitingFor: Assistant? = null
    @Volatile var listener: ListenService? = null
    @Volatile var accessibilityOn = false

    fun armPress(a: Assistant) { waitingFor = a; pressUntil = SystemClock.elapsedRealtime() + PRESS_WINDOW_MS }
    fun disarm() { waitingFor = null; pressUntil = 0L }
    fun pressArmed() = waitingFor != null && SystemClock.elapsedRealtime() < pressUntil

    /** Opens the app like tapping its icon, then the accessibility service presses its voice button. */
    fun open(ctx: Context, a: Assistant): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(a.pkg) ?: return false
        armPress(a)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        ctx.startActivity(intent)
        return true
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("hey_assistant", Context.MODE_PRIVATE)

    fun enabled(ctx: Context) = prefs(ctx).getBoolean("enabled", false)
    fun setEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("enabled", on).apply()

    fun screenOff(ctx: Context) = prefs(ctx).getBoolean("screen_off", true)
    fun setScreenOff(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("screen_off", on).apply()

    /** The app "Hey Jarvis" opens. Claude unless changed on the main screen. */
    fun default(ctx: Context): Assistant =
        Assistant.entries.firstOrNull { it.name == prefs(ctx).getString("default", null) } ?: Assistant.CLAUDE
    fun setDefault(ctx: Context, a: Assistant) = prefs(ctx).edit().putString("default", a.name).apply()
}
