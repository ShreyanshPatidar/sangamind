package com.sangamind.heyassistant

/** The wake phrases, and the pure logic that decides whether one was really said. */
object Phrases {
    /** Which app each phrase opens. null means the default app picked on the main screen. */
    val ROUTES: Map<String, Assistant?> = linkedMapOf(
        "hey claude" to Assistant.CLAUDE,
        "ok claude" to Assistant.CLAUDE,
        "hey gemini" to Assistant.GEMINI,
        "ok gemini" to Assistant.GEMINI,
        "hey jarvis" to null,
        "ok jarvis" to null,
    )
    val ALL: List<String> = ROUTES.keys.toList()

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

    /** Vosk grammar: phrases, decoys, and [unk] for everything else. */
    fun grammar(): String = (ALL + DECOYS + "[unk]").joinToString(",", "[", "]") { "\"$it\"" }

    /**
     * The phrase heard in a final Vosk result (made with setWords(true)), or null. It must be
     * exactly one phrase said on its own, every word above [MIN_CONFIDENCE].
     */
    fun heard(voskJson: String): String? {
        val text = textField.find(voskJson)?.groupValues?.get(1)?.trim().orEmpty()
        if (text !in ROUTES) return null
        val confs = confField.findAll(voskJson).map { it.groupValues[1].toDouble() }.toList()
        return text.takeIf { confs.size == text.split(" ").size && confs.all { c -> c >= MIN_CONFIDENCE } }
    }

    /** The app a phrase opens. */
    fun route(phrase: String, default: Assistant): Assistant = ROUTES[phrase] ?: default
}
