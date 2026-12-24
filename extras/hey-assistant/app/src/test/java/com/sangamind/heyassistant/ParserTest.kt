package com.sangamind.heyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {
    private fun food(s: String) = Parser.parse(s) as Entry.Food
    private fun lift(s: String) = Parser.parse(s) as Entry.Lift

    @Test fun readsAMealWithCounts() {
        val f = food("four rotis and dal")
        assertEquals(listOf("roti" to 4.0, "dal" to 1.0).toSet(), f.items.toSet())
        assertEquals(4 * 3.0 + 9.0, f.macros.p, 0.01)
    }

    @Test fun readsGramsForMeat() {
        val f = food("200 grams chicken and rice")
        assertTrue(f.items.contains("chicken" to 2.0))
        assertEquals(2 * 27.0 + 4.0, f.macros.p, 0.01)
    }

    @Test fun longerFoodNamesWin() {
        val f = food("two spoons peanut butter and a banana")
        assertTrue(f.items.contains("peanut butter" to 2.0))
        assertTrue(f.items.none { it.first == "peanuts" })
        assertTrue(f.items.contains("banana" to 1.0))
    }

    @Test fun readsALift() {
        val l = lift("bench 80 for 8")
        assertEquals("Bench", l.exercise); assertEquals(80.0, l.weightKg, 0.0); assertEquals(8, l.reps)
    }

    @Test fun readsSetsAndKg() {
        val l = lift("incline bench 3 sets of 10 at 30 kg")
        assertEquals("Incline Bench", l.exercise); assertEquals(30.0, l.weightKg, 0.0); assertEquals(10, l.reps); assertEquals(3, l.sets)
    }

    @Test fun readsBodyweightAndHolds() {
        val d = lift("dips 12 reps")
        assertEquals("Dips", d.exercise); assertEquals(12, d.reps); assertEquals(0.0, d.weightKg, 0.0)
        val h = lift("handstand 30 seconds")
        assertEquals(30, h.seconds)
    }

    @Test fun ignoresChatter() {
        assertNull(Parser.parse("what time is it"))
        assertNull(Parser.parse("bench"))
        assertNull(Parser.parse(""))
    }
}
