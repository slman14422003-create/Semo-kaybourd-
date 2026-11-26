package com.semo.keyboard.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class SentenceRulesTest {

    @Test fun applyWithoutLoadedRulesIsIdentity() {
        assertEquals("some text here", SentenceRules.apply("some text here"))
        assertEquals("", SentenceRules.apply(""))
    }

    @Test fun dedupeRemovesRepeatedFunctionWord() {
        assertEquals("the cat", SentenceRules.dedupe("the the cat"))
        assertEquals("The cat", SentenceRules.dedupe("The the cat"))
    }

    @Test fun dedupeKeepsRepeatedContentWords() {
        assertEquals("cat cat", SentenceRules.dedupe("cat cat"))
    }

    @Test fun dedupeKeepsPunctuatedRepeat() {
        assertEquals("the, the cat", SentenceRules.dedupe("the, the cat"))
    }

    @Test fun dedupeSingleTokenUnchanged() {
        assertEquals("hello", SentenceRules.dedupe("hello"))
    }

    @Test fun englishQuestionGetsMark() {
        assertEquals("how are you?", SentenceRules.finishQuestion("how are you"))
        assertEquals("do you know?", SentenceRules.finishQuestion("do you know"))
    }

    @Test fun trailingWhitespaceIsPreservedAfterMark() {
        assertEquals("how are you? ", SentenceRules.finishQuestion("how are you "))
    }

    @Test fun existingEndMarkIsKept() {
        assertEquals("how are you?", SentenceRules.finishQuestion("how are you?"))
        assertEquals("how are you.", SentenceRules.finishQuestion("how are you."))
    }

    @Test fun nonQuestionsAreUnchanged() {
        assertEquals("hello world", SentenceRules.finishQuestion("hello world"))
        assertEquals("how a cat", SentenceRules.finishQuestion("how a cat"))
        assertEquals("how", SentenceRules.finishQuestion("how"))
    }

    @Test fun arabicQuestionGetsArabicMark() {
        val text = "\u0647\u0644 \u0623\u0646\u062A \u0647\u0646\u0627"
        assertEquals(text + "\u061F", SentenceRules.finishQuestion(text))
    }

    @Test fun spacingAddsSpaceAfterLatinMark() {
        assertEquals("a, b", SentenceRules.spacing("a,b"))
        assertEquals("a! b", SentenceRules.spacing("a!b"))
    }

    @Test fun spacingLeavesNumbersAlone() {
        assertEquals("1,000", SentenceRules.spacing("1,000"))
    }

    @Test fun spacingAddsSpaceAfterArabicComma() {
        assertEquals(
            "\u0643\u0644\u0627\u0645\u060C \u0647\u0646\u0627",
            SentenceRules.spacing("\u0643\u0644\u0627\u0645\u060C\u0647\u0646\u0627")
        )
    }

    @Test fun spacingCollapsesDoubleArabicComma() {
        assertEquals("\u0643\u060C", SentenceRules.spacing("\u0643\u060C\u060C"))
    }
}
