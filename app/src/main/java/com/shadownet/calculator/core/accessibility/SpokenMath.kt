package com.shadownet.calculator.core.accessibility

/**
 * Converts calculator expression text into a concise spoken form for accessibility services.
 *
 * The result is intended for screen-reader focus/announcement only; it is never shown in place of
 * the visible expression. Callers must not invoke this automatically for sensitive input.
 */
fun spokenExpression(expression: String): String {
    if (expression.isBlank()) return "0"

    var spoken = expression

    // Longest function names first so shorter names are not replaced inside them.
    val functionReplacements = listOf(
        "asin(" to "inverse sine of ",
        "acos(" to "inverse cosine of ",
        "atan(" to "inverse tangent of ",
        "sin(" to "sine of ",
        "cos(" to "cosine of ",
        "tan(" to "tangent of ",
        "cbrt(" to "cube root of ",
        "sqrt(" to "square root of ",
        "log(" to "logarithm of ",
        "ln(" to "natural logarithm of ",
        "abs(" to "absolute value of "
    )
    for ((token, spokenToken) in functionReplacements) {
        spoken = spoken.replace(token, spokenToken)
    }

    spoken = spoken
        .replace("√(", "square root of ")
        .replace("∛(", "cube root of ")
        .replace("×", " times ")
        .replace("÷", " divided by ")
        .replace("−", " minus ")
        .replace("-", " minus ")
        .replace("+", " plus ")
        .replace("^", " to the power of ")
        .replace("π", " pi ")
        .replace("(", " open parenthesis ")
        .replace(")", " close parenthesis ")
        .replace("%", " percent ")
        .replace("!", " factorial ")
        .replace(".", " point ")

    return spoken.trim().replace(Regex("\\s+"), " ")
}
