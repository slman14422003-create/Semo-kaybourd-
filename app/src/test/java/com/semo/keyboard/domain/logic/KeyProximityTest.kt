package com.semo.keyboard.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyProximityTest {

    @Test fun liteLowercasesLatin() {
        assertEquals("hello", KeyProximity.lite("Hello"))
    }

    @Test fun liteNormalizesHamzaForms() {
        assertEquals("\u0627\u062D\u0645\u062F", KeyProximity.lite("\u0623\u062D\u0645\u062F"))
        assertEquals("\u0627", KeyProximity.lite("\u0625"))
        assertEquals("\u0627", KeyProximity.lite("\u0622"))
    }

    @Test fun liteStripsTashkeelAndTatweel() {
        assertEquals("\u0643", KeyProximity.lite("\u0643\u064E"))
        assertEquals("\u0643\u0628", KeyProximity.lite("\u0643\u0640\u0628"))
    }

    @Test fun identicalCharsCostNothing() {
        assertEquals(0f, KeyProximity.substitution('a', 'a'), 0f)
    }

    @Test fun confusablePairIsCheapest() {
        assertEquals(0.4f, KeyProximity.substitution('\u0636', '\u0638'), 0f)
    }

    @Test fun vowelSwapCost() {
        assertEquals(0.7f, KeyProximity.substitution('a', 'e'), 0f)
    }

    @Test fun adjacentKeysCost() {
        assertEquals(0.6f, KeyProximity.substitution('q', 'w'), 0f)
    }

    @Test fun distantKeysCostFull() {
        assertEquals(1f, KeyProximity.substitution('q', 'p'), 0f)
    }

    @Test fun identicalStringsCostZero() {
        assertEquals(0f, KeyProximity.cost("cat", "cat"), 0f)
    }

    @Test fun transpositionCost() {
        assertEquals(0.8f, KeyProximity.cost("teh", "the"), 1e-6f)
    }

    @Test fun emptyOrFarApartExceedsLimit() {
        assertEquals(3.4f, KeyProximity.cost("", "abc"), 0f)
        assertEquals(3.4f, KeyProximity.cost("a", "abcd"), 0f)
    }

    @Test fun customLimitIsRespected() {
        assertEquals(1.1f, KeyProximity.cost("a", "b", 0.1f), 0f)
    }
}
