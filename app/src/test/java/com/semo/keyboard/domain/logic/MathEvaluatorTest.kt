package com.semo.keyboard.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MathEvaluatorTest {

    @Test fun additionIsEvaluated() {
        val r = MathEvaluator.detect("2+3")
        assertNotNull(r)
        assertEquals("2+3", r!!.expression)
        assertEquals("5", r.value)
    }

    @Test fun trailingEqualsIsIgnored() {
        assertEquals("5", MathEvaluator.detect("2+3=")!!.value)
        assertEquals("5", MathEvaluator.detect("2+3 =")!!.value)
    }

    @Test fun spacesInsideExpressionAreKept() {
        val r = MathEvaluator.detect("2 + 3")
        assertEquals("2 + 3", r!!.expression)
        assertEquals("5", r.value)
    }

    @Test fun decimalResultIsTrimmed() {
        assertEquals("2.5", MathEvaluator.detect("10/4")!!.value)
    }

    @Test fun parenthesesAndPrecedence() {
        assertEquals("14", MathEvaluator.detect("2*(3+4)")!!.value)
        assertEquals("14", MathEvaluator.detect("2+3*4")!!.value)
    }

    @Test fun powerIsSupported() {
        assertEquals("8", MathEvaluator.detect("2^3")!!.value)
    }

    @Test fun multiplyAndDivideSymbols() {
        assertEquals("6", MathEvaluator.detect("2\u00D73")!!.value)
        assertEquals("3", MathEvaluator.detect("6\u00F72")!!.value)
    }

    @Test fun arabicDigitsProduceArabicResult() {
        assertEquals("\u0665", MathEvaluator.detect("\u0662+\u0663")!!.value)
    }

    @Test fun leadingMinusAfterSpaceIsPartOfExpression() {
        val r = MathEvaluator.detect("hi -2+3")
        assertEquals("-2+3", r!!.expression)
        assertEquals("1", r.value)
    }

    @Test fun nonExpressionsReturnNull() {
        assertNull(MathEvaluator.detect(""))
        assertNull(MathEvaluator.detect("hello"))
        assertNull(MathEvaluator.detect("5"))
        assertNull(MathEvaluator.detect("="))
    }

    @Test fun dateLikeTextReturnsNull() {
        assertNull(MathEvaluator.detect("1-2-3"))
        assertNull(MathEvaluator.detect("1/2/3"))
    }

    @Test fun expressionGluedToLettersReturnsNull() {
        assertNull(MathEvaluator.detect("abc2+3"))
    }

    @Test fun divisionByZeroReturnsNull() {
        assertNull(MathEvaluator.detect("1/0"))
    }
}
