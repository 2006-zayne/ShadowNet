package com.shadownet.calculator.feature.calculator.domain

import com.shadownet.calculator.feature.calculator.domain.AngleUnit
import com.shadownet.calculator.feature.calculator.domain.EvaluationResult
import com.shadownet.calculator.feature.calculator.domain.ExpressionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressionParserTest {

    @Test
    fun testBasicArithmetic() {
        val result = ExpressionParser.evaluate("5 + 3 * 2")
        assertTrue(result is EvaluationResult.Success)
        assertEquals("11", (result as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testParenthesesAndPrecedence() {
        val result = ExpressionParser.evaluate("(5 + 3) * 2")
        assertTrue(result is EvaluationResult.Success)
        assertEquals("16", (result as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testPowerAndAssociativity() {
        val result = ExpressionParser.evaluate("2 ^ 3 ^ 2")
        assertTrue(result is EvaluationResult.Success)
        assertEquals("512", (result as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testTrigonometricDegree() {
        val sinResult = ExpressionParser.evaluate("sin(90)", AngleUnit.DEG)
        assertTrue(sinResult is EvaluationResult.Success)
        assertEquals("1", (sinResult as EvaluationResult.Success).formattedResult)

        val cosResult = ExpressionParser.evaluate("cos(0)", AngleUnit.DEG)
        assertTrue(cosResult is EvaluationResult.Success)
        assertEquals("1", (cosResult as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testTrigonometricRadian() {
        val sinResult = ExpressionParser.evaluate("sin(pi / 2)", AngleUnit.RAD)
        assertTrue(sinResult is EvaluationResult.Success)
        assertEquals("1", (sinResult as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testLogarithmicFunctions() {
        val logResult = ExpressionParser.evaluate("log(100)")
        assertTrue(logResult is EvaluationResult.Success)
        assertEquals("2", (logResult as EvaluationResult.Success).formattedResult)

        val lnResult = ExpressionParser.evaluate("ln(e)")
        assertTrue(lnResult is EvaluationResult.Success)
        assertEquals("1", (lnResult as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testSquareRootAndConstants() {
        val sqrtResult = ExpressionParser.evaluate("sqrt(16) + pi")
        assertTrue(sqrtResult is EvaluationResult.Success)
        val success = sqrtResult as EvaluationResult.Success
        assertEquals(4.0 + Math.PI, success.rawValue, 1e-6)
    }

    @Test
    fun testImplicitMultiplication() {
        val result = ExpressionParser.evaluate("2pi")
        assertTrue(result is EvaluationResult.Success)
        assertEquals(2 * Math.PI, (result as EvaluationResult.Success).rawValue, 1e-6)
    }

    @Test
    fun testPercentageAndFactorial() {
        val pctResult = ExpressionParser.evaluate("50%")
        assertTrue(pctResult is EvaluationResult.Success)
        assertEquals("0.5", (pctResult as EvaluationResult.Success).formattedResult)

        val factResult = ExpressionParser.evaluate("5!")
        assertTrue(factResult is EvaluationResult.Success)
        assertEquals("120", (factResult as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun testDivisionByZero() {
        val result = ExpressionParser.evaluate("10 / 0")
        assertTrue(result is EvaluationResult.Error)
        assertEquals("Cannot divide by zero", (result as EvaluationResult.Error).message)
    }

    @Test
    fun testDomainErrorLogNegative() {
        val result = ExpressionParser.evaluate("log(-10)")
        assertTrue(result is EvaluationResult.Error)
        assertTrue((result as EvaluationResult.Error).message.contains("Domain Error"))
    }

    // --- CALC-01/04/05 regressions ---

    @Test
    fun shiftLogPowerOfTenProducesBalancedExpression() {
        // SHIFT+log now inserts bare "10^"; "10^2" must evaluate without parens.
        val result = ExpressionParser.evaluate("10^2")
        assertTrue(result is EvaluationResult.Success)
        assertEquals("100", (result as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun naturalExponentialFunctionEvaluates() {
        val result = ExpressionParser.evaluate("exp(0)")
        assertTrue(result is EvaluationResult.Success)
        assertEquals("1", (result as EvaluationResult.Success).formattedResult)
    }

    @Test
    fun reciprocalTrigonometricAndHyperbolicFunctionsEvaluate() {
        assertEquals("1", successValue("sec(0)"))
        assertEquals("1", successValue("csc(90)", AngleUnit.DEG))
        assertEquals("1", successValue("cot(45)"))
        assertEquals("0", successValue("sinh(0)"))
        assertEquals("1", successValue("cosh(0)"))
        assertEquals("0", successValue("tanh(0)"))
    }

    @Test
    fun reciprocalAndNegativeExponentParseCorrectly() {
        // x⁻¹ key inserts "^-1"; must parse as exponent -1, not subtraction.
        val reciprocal = ExpressionParser.evaluate("2^-1")
        assertTrue(reciprocal is EvaluationResult.Success)
        assertEquals("0.5", (reciprocal as EvaluationResult.Success).formattedResult)

        // Unicode minus after ^ is sanitized to ASCII before tokenizing.
        val unicodeMinus = ExpressionParser.evaluate("2^−1")
        assertTrue(unicodeMinus is EvaluationResult.Success)
        assertEquals("0.5", (unicodeMinus as EvaluationResult.Success).formattedResult)

        val cube = ExpressionParser.evaluate("2^3")
        assertTrue(cube is EvaluationResult.Success)
        assertEquals("8", (cube as EvaluationResult.Success).formattedResult)
    }

    private fun successValue(expression: String, angleUnit: AngleUnit = AngleUnit.DEG): String {
        val result = ExpressionParser.evaluate(expression, angleUnit)
        assertTrue("$expression should succeed", result is EvaluationResult.Success)
        return (result as EvaluationResult.Success).formattedResult
    }
}
