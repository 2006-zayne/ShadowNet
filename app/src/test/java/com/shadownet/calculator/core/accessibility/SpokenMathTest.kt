package com.shadownet.calculator.core.accessibility

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenMathTest {

    @Test
    fun parsesBasicArithmetic() {
        assertEquals("2 plus 3", spokenExpression("2+3"))
        assertEquals("10 times 5", spokenExpression("10×5"))
        assertEquals("10 divided by 0", spokenExpression("10÷0"))
        assertEquals("8 minus 2", spokenExpression("8−2"))
    }

    @Test
    fun parsesFunctionsAndConstants() {
        assertEquals("sine of 90 close parenthesis", spokenExpression("sin(90)"))
        assertEquals("inverse sine of 1 close parenthesis", spokenExpression("asin(1)"))
        assertEquals("square root of 16 close parenthesis", spokenExpression("√(16)"))
        assertEquals("pi", spokenExpression("π"))
        assertEquals("2 to the power of 3", spokenExpression("2^3"))
    }

    @Test
    fun parsesPostfixAndParentheses() {
        assertEquals("50 percent", spokenExpression("50%"))
        assertEquals("5 factorial", spokenExpression("5!"))
        assertEquals(
            "open parenthesis 5 plus 3 close parenthesis times 2",
            spokenExpression("(5+3)×2")
        )
    }

    @Test
    fun handlesEmptyAndWhitespace() {
        assertEquals("0", spokenExpression(""))
        assertEquals("0", spokenExpression("   "))
    }
}
