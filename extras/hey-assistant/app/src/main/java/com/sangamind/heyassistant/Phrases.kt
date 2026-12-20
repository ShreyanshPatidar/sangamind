package com.sangamind.heyassistant

/** The wake phrases, and the pure logic that decides whether one was really said. */
object Phrases {
    /** The assistant's name until you set your own. */
    const val DEFAULT_NAME = "jarvis"

    /** Phrases that always open one app, whatever your assistant is called. */
    private val FIXED: Map<String, Assistant> = linkedMapOf(
        "hey claude" to Assistant.CLAUDE,
        "ok claude" to Assistant.CLAUDE,
        "hey gemini" to Assistant.GEMINI,
        "ok gemini" to Assistant.GEMINI,
    )

    /** Every phrase listened for: the fixed ones plus "hey <name>" and "ok <name>". */
    fun all(name: String): List<String> = FIXED.keys.toList() + ownPhrases(name)

    private fun ownPhrases(name: String): List<String> =
        if (name in RESERVED) emptyList() else listOf("hey $name", "ok $name")

    private val RESERVED = setOf("claude", "gemini", "hey", "ok", "okay")

    /**
     * Sound-alikes. Limited to the phrases alone, the recogniser forces any speech onto the
     * nearest one; these give near-misses somewhere else to land, so TV and chatter don't fire it.
     */
    val DECOYS = listOf(
        "okay", "hey", "hi", "oh", "cloud", "clouds", "close", "clothes", "claw", "clause", "clear",
        "code", "called", "glad", "gem", "jim", "jimmy", "many", "mini", "jenny", "jar", "service",
        "nervous", "harvest", "hello", "yeah", "the", "and", "a", "is", "it", "you", "i", "that",
    )

    /** Every word of the phrase must be at least this sure. */
    const val MIN_CONFIDENCE = 0.85

    private val textField = Regex("\"text\"\\s*:\\s*\"([^\"]*)\"")
    private val confField = Regex("\"conf\"\\s*:\\s*([0-9.]+)")

    /**
     * Cleans a name typed on the app screen. Returns null unless it is one word of letters,
     * 2 to 20 long, and not a word the app already uses.
     */
    fun cleanName(typed: String): String? {
        val n = typed.trim().lowercase()
        return n.takeIf { it.length in 2..20 && it.all { c -> c in 'a'..'z' } && it !in RESERVED }
    }

    /** Vosk grammar: phrases, decoys (minus the name itself), and [unk] for everything else. */
    fun grammar(name: String): String =
        (all(name) + DECOYS.filter { it != name } + "[unk]").joinToString(",", "[", "]") { "\"$it\"" }

    /**
     * The phrase heard in a final Vosk result (made with setWords(true)), or null. It must be
     * exactly one phrase said on its own, every word above [MIN_CONFIDENCE].
     */
    fun heard(voskJson: String, name: String = DEFAULT_NAME): String? {
        val text = textField.find(voskJson)?.groupValues?.get(1)?.trim().orEmpty()
        if (text !in all(name)) return null
        val confs = confField.findAll(voskJson).map { it.groupValues[1].toDouble() }.toList()
        return text.takeIf { confs.size == text.split(" ").size && confs.all { c -> c >= MIN_CONFIDENCE } }
    }

    /** The app a phrase opens: Claude or Gemini by name, your own name opens [default]. */
    fun route(phrase: String, default: Assistant): Assistant = FIXED[phrase] ?: default
}
