package com.semo.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForgettingCurveTest {

    @Test fun oneObservationGivesFourHundredPermille() {
        assertEquals(400, ForgettingCurve.reinforce(0.0, 1))
    }

    @Test fun threeObservationsBecomeTrusted() {
        var p = ForgettingCurve.reinforce(0.0, 1)
        p = ForgettingCurve.reinforce(p / 1000.0, 1)
        p = ForgettingCurve.reinforce(p / 1000.0, 1)
        assertEquals(784, p)
        assertTrue(ForgettingCurve.trusted(LearnedEntry("w", "", p, 0L, 3), 0L))
    }

    @Test fun singleObservationIsNotTrusted() {
        assertFalse(ForgettingCurve.trusted(LearnedEntry("w", "", 400, 0L, 1), 0L))
    }

    @Test fun strengthHalvesAfterOneHalfLife() {
        val e = LearnedEntry("w", "", 1000, 0L, 1)
        assertEquals(0.5, ForgettingCurve.effective(e, 7200L), 1e-9)
    }

    @Test fun pruneKeepsTheStrongestEntries() {
        val list = ArrayList<LearnedEntry>()
        for (p in listOf(100, 200, 300, 400, 500)) list.add(LearnedEntry("w$p", "", p, 0L, 1))
        ForgettingCurve.prune(list, 0L, 3)
        assertEquals(3, list.size)
        assertTrue(list.all { it.permille >= 300 })
    }
}
