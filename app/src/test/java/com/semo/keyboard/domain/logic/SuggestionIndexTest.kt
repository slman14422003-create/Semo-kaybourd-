package com.semo.keyboard.domain.logic

import com.semo.keyboard.domain.model.KeyboardLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionIndexTest {

    @After fun reset() {
        BigDictionary.clear(KeyboardLanguage.ENGLISH)
    }

    @Test fun learnedWordFarDownTheListIsStillSuggested() {
        val learned = ArrayList<String>()
        repeat(900) { learned.add("filler$it") }
        learned.add("qwertyuiop")
        val out = SuggestionEngine.suggest("qwer", KeyboardLanguage.ENGLISH, learned, limit = 3)
        assertTrue(out.toString(), out.contains("qwertyuiop"))
    }

    @Test fun strongerPairOutranksWeakerPair() {
        val pairs = StrongPairs(mapOf("the" to listOf("moon", "market")), mapOf("the" to doubleArrayOf(0.4, 0.9)))
        val out = SuggestionEngine.suggest("m", KeyboardLanguage.ENGLISH, emptyList(), limit = 3, context = "the", bigrams = pairs)
        assertEquals("market", out[0])
        assertEquals("moon", out[1])
    }

    @Test fun strengthDefaultsToOneWhenUnknown() {
        val pairs = StrongPairs(mapOf("a" to listOf("b")), emptyMap())
        assertEquals(1.0, pairs.strength("a", 0), 0.0)
        assertEquals(1.0, pairs.strength("zzz", 3), 0.0)
    }

    @Test fun dictionaryCompletesAndBuildsSwipeIndexLazily() {
        BigDictionary.setWords(KeyboardLanguage.ENGLISH, listOf("hello", "help", "world", "helmet"))
        assertEquals(listOf("hello", "help"), BigDictionary.complete("hel", KeyboardLanguage.ENGLISH, 2))
        val seen = ArrayList<String>()
        BigDictionary.forEachSwipeCandidate('h', 'o', KeyboardLanguage.ENGLISH) { w, _, _ -> seen.add(w) }
        assertTrue(seen.toString(), seen.contains("hello"))
    }
}
