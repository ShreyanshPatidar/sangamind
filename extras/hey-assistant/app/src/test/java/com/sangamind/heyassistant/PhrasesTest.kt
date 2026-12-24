package com.sangamind.heyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhrasesTest {
    private fun result(text: String, vararg conf: Double): String {
        val words = text.split(" ").filter { it.isNotEmpty() }
        val items = words.mapIndexed { i, w ->
            """{"conf" : ${conf.getOrElse(i) { 1.0 }}, "end" : 1.0, "start" : 0.5, "word" : "$w"}"""
        }
        return """{"result" : [${items.joinToString(", ")}], "text" : "$text"}"""
    }

    @Test fun hearsEveryPhraseSaidClearly() {
        for (p in Phrases.all("jarvis")) assertEquals(p, Phrases.heard(result(p, 0.98, 0.97), "jarvis"))
    }

    @Test fun rejectsPhraseInsideLongerSpeech() {
        assertNull(Phrases.heard(result("[unk] hey claude", 1.0, 0.95, 0.95)))
        assertNull(Phrases.heard(result("hey gemini [unk]", 0.95, 0.95, 1.0)))
    }

    @Test fun rejectsLowConfidence() {
        assertNull(Phrases.heard(result("okay claude", 0.98, 0.5)))
        assertNull(Phrases.heard(result("hey jarvis", 0.6, 0.99)))
    }

    @Test fun rejectsDecoysUnknownEmptyAndMissingConfidence() {
        assertNull(Phrases.heard(result("okay clothes")))
        assertNull(Phrases.heard(result("[unk]")))
        assertNull(Phrases.heard("""{"text" : ""}"""))
        assertNull(Phrases.heard("""{"text" : "okay claude"}"""))
    }

    @Test fun hearsYourOwnNameOnlyAfterYouSetIt() {
        assertEquals("hey friday", Phrases.heard(result("hey friday", 0.95, 0.95), "friday"))
        assertNull(Phrases.heard(result("hey jarvis", 0.95, 0.95), "friday"))
        assertEquals("hey claude", Phrases.heard(result("hey claude", 0.95, 0.95), "friday"))
    }

    @Test fun hearsOkayAndTheCloudAccent() {
        assertEquals("okay claude", Phrases.heard(result("okay claude", 0.9, 0.75)))
        assertEquals("hey cloud", Phrases.heard(result("hey cloud", 0.9, 0.8)))
        assertEquals(Assistant.CLAUDE, Phrases.route("hey cloud", Assistant.GEMINI))
        assertEquals(Assistant.CLAUDE, Phrases.route("okay clod", Assistant.GEMINI))
    }

    @Test fun hearsTheLogPhrase() {
        assertEquals("hey jarvis log", Phrases.heard(result("hey jarvis log", 0.9, 0.9, 0.8), "jarvis"))
        assertTrue(Phrases.isLog("okay jarvis log"))
        assertFalse(Phrases.isLog("hey jarvis"))
    }

    @Test fun cleansTypedNames() {
        assertEquals("friday", Phrases.cleanName("  Friday "))
        assertNull(Phrases.cleanName("Claude"))
        assertNull(Phrases.cleanName("two words"))
        assertNull(Phrases.cleanName("x"))
        assertNull(Phrases.cleanName("r2d2"))
    }

    @Test fun routesNamedAppsAndYourNameToTheDefault() {
        assertEquals(Assistant.CLAUDE, Phrases.route("hey claude", Assistant.GEMINI))
        assertEquals(Assistant.GEMINI, Phrases.route("okay gemini", Assistant.CLAUDE))
        assertEquals(Assistant.GEMINI, Phrases.route("hey jarvis", Assistant.GEMINI))
        assertEquals(Assistant.CLAUDE, Phrases.route("okay jarvis", Assistant.CLAUDE))
    }

    @Test fun findsEachAppsVoiceButton() {
        assertTrue(Assistant.CLAUDE.isVoiceButton("Voice Mode", null))
        assertTrue(Assistant.GEMINI.isVoiceButton("Start Gemini Live", null))
        assertTrue(Assistant.GEMINI.isVoiceButton(null, "Live"))
        assertFalse(Assistant.GEMINI.isVoiceButton("Delivery", "Olive"))
        assertFalse(Assistant.CLAUDE.isVoiceButton("Send message", null))
    }

    @Test fun grammarHasPhrasesDecoysAndUnknown() {
        val g = Phrases.grammar("jarvis")
        for (p in Phrases.all("jarvis")) assertTrue(g.contains("\"$p\""))
        assertTrue(g.contains("\"hey cloud\""))
        assertTrue(g.endsWith("\"[unk]\"]"))
    }
}
