package com.semo.keyboard.domain.logic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveClipTest {

    @Test fun otpWithKeywordIsSensitive() {
        assertTrue(SensitiveClip.looksSensitive("Your verification code is 482913"))
        assertTrue(SensitiveClip.looksSensitive("\u0643\u0648\u062F \u0627\u0644\u062A\u062D\u0642\u0642 482913"))
    }

    @Test fun cardNumberIsSensitive() {
        assertTrue(SensitiveClip.looksSensitive("4111 1111 1111 1111"))
    }

    @Test fun plainTextAndBareNumbersAreNotSensitive() {
        assertFalse(SensitiveClip.looksSensitive("see you tomorrow at 5"))
        assertFalse(SensitiveClip.looksSensitive("2024"))
        assertFalse(SensitiveClip.looksSensitive(""))
    }
}
