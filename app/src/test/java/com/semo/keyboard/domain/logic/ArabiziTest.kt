package com.semo.keyboard.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabiziTest {

    @Test fun latinWordLooksArabizi() {
        assertTrue(Arabizi.looksArabizi("salam"))
        assertTrue(Arabizi.looksArabizi("7abibi"))
        assertTrue(Arabizi.looksArabizi("a".repeat(18)))
    }

    @Test fun tooShortOrTooLongIsRejected() {
        assertFalse(Arabizi.looksArabizi("ab"))
        assertFalse(Arabizi.looksArabizi("a".repeat(19)))
    }

    @Test fun digitsOnlyIsRejected() {
        assertFalse(Arabizi.looksArabizi("12345"))
    }

    @Test fun spacesAndSymbolsAreRejected() {
        assertFalse(Arabizi.looksArabizi("sa lam"))
        assertFalse(Arabizi.looksArabizi("sa-lam"))
    }

    @Test fun arabicLettersAreRejected() {
        assertFalse(Arabizi.looksArabizi("\u0633\u0644\u0627\u0645"))
    }

    @Test fun digitSignalNeedsArabiziDigitAndLetter() {
        assertTrue(Arabizi.hasDigitSignal("7abibi"))
        assertTrue(Arabizi.hasDigitSignal("ma3a"))
        assertFalse(Arabizi.hasDigitSignal("salam"))
        assertFalse(Arabizi.hasDigitSignal("1abc"))
        assertFalse(Arabizi.hasDigitSignal("777"))
    }

    @Test fun trailingTokenTakesLastLatinRun() {
        assertEquals("salam", Arabizi.trailingToken("hello salam"))
        assertEquals("abc", Arabizi.trailingToken("12 abc"))
    }

    @Test fun trailingTokenEmptyWhenShortOrAfterSpace() {
        assertEquals("", Arabizi.trailingToken(""))
        assertEquals("", Arabizi.trailingToken("hi"))
        assertEquals("", Arabizi.trailingToken("salam "))
        assertEquals("", Arabizi.trailingToken("a".repeat(19)))
    }

    @Test fun candidatesAreEmptyWhenDictionaryIsNotLoaded() {
        assertTrue(Arabizi.candidates("salam", 5).isEmpty())
    }
}
