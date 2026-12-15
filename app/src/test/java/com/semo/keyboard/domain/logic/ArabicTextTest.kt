package com.semo.keyboard.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicTextTest {

    private val alKitab = "\u0627\u0644\u0643\u062A\u0627\u0628"
    private val kitab = "\u0643\u062A\u0627\u0628"

    @Test fun arabicWordIsDetected() {
        assertTrue(ArabicText.isArabicWord(kitab))
        assertTrue(ArabicText.isArabicWord("123$kitab"))
    }

    @Test fun nonArabicWordIsRejected() {
        assertFalse(ArabicText.isArabicWord("hello"))
        assertFalse(ArabicText.isArabicWord(""))
        assertFalse(ArabicText.isArabicWord("123"))
    }

    @Test fun definiteArticleIsClitic() {
        assertEquals("\u0627\u0644", ArabicText.clitic(alKitab))
    }

    @Test fun singleLetterCliticNeedsThreeLettersLeft() {
        assertEquals("\u0648", ArabicText.clitic("\u0648$kitab"))
        assertEquals("", ArabicText.clitic("\u0648\u0644\u062F"))
    }

    @Test fun wordWithoutCliticReturnsEmpty() {
        assertEquals("", ArabicText.clitic("\u0645\u062F\u0631\u0633\u0647"))
    }

    @Test fun stemsStripArticle() {
        assertEquals(listOf(kitab), ArabicText.stems(alKitab))
    }

    @Test fun stemsStripSuffix() {
        assertEquals(listOf("\u0645\u062F\u0631\u0633"), ArabicText.stems("\u0645\u062F\u0631\u0633\u0647"))
    }

    @Test fun shortWordsHaveNoStems() {
        assertTrue(ArabicText.stems("\u0643\u062A").isEmpty())
    }

    @Test fun lruCacheEvictsLeastRecentlyUsed() {
        val cache = LruCache<String>(2)
        cache.put("a", "1")
        cache.put("b", "2")
        assertEquals("1", cache.get("a"))
        cache.put("c", "3")
        assertNull(cache.get("b"))
        assertEquals("1", cache.get("a"))
        assertEquals("3", cache.get("c"))
    }

    @Test fun lruCacheClear() {
        val cache = LruCache<Int>(3)
        cache.put("x", 1)
        cache.clear()
        assertNull(cache.get("x"))
    }

    @Test fun modelVersionBumpIncrements() {
        val before = ModelVersion.current()
        ModelVersion.bump()
        assertEquals(before + 1, ModelVersion.current())
    }
}
