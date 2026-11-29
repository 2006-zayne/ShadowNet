package com.shadownet.calculator.feature.calculator.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadownet.calculator.core.accessibility.AccessibleCalculatorKey
import com.shadownet.calculator.core.designsystem.theme.AcKeyBg
import com.shadownet.calculator.core.designsystem.theme.AlphaKeyBg
import com.shadownet.calculator.core.designsystem.theme.DarkFaceplateBg
import com.shadownet.calculator.core.designsystem.theme.DarkKeyText
import com.shadownet.calculator.core.designsystem.theme.DarkNumberKeyBg
import com.shadownet.calculator.core.designsystem.theme.DarkOperatorKeyBg
import com.shadownet.calculator.core.designsystem.theme.DarkScientificKeyBg
import com.shadownet.calculator.core.designsystem.theme.DelKeyBg
import com.shadownet.calculator.core.designsystem.theme.FuncKeyBg
import com.shadownet.calculator.core.designsystem.theme.KeyTextLight
import com.shadownet.calculator.core.designsystem.theme.LightFaceplateBg
import com.shadownet.calculator.core.designsystem.theme.LightNumberKeyBg
import com.shadownet.calculator.core.designsystem.theme.LightNumberKeyContent
import com.shadownet.calculator.core.designsystem.theme.LightOperatorKeyBg
import com.shadownet.calculator.core.designsystem.theme.LightOperatorKeyContent
import com.shadownet.calculator.core.designsystem.theme.LightScientificKeyBg
import com.shadownet.calculator.core.designsystem.theme.ShiftKeyBg

/**
 * Casio-inspired scientific calculator keypad.
 *
 * Every visible control is either wired to parser-supported behavior or is explicitly disabled.
 * Shift is single-use for the inverse/cubic/factorial variants below; Alpha is intentionally
 * disabled because no Alpha-assigned functions exist in this calculator.
 */
@Composable
fun KeypadSection(
    angleUnitName: String,
    isShiftActive: Boolean,
    isDarkTheme: Boolean,
    onToggleShift: () -> Unit,
    onDigitClick: (String) -> Unit,
    onOperatorClick: (String) -> Unit,
    onInsertText: (String) -> Unit,
    onClearClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onEqualsClick: () -> Unit,
    onToggleAngleUnit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val faceplateBg = if (isDarkTheme) DarkFaceplateBg else LightFaceplateBg
    val keyBorder = if (isDarkTheme) Color(0xFF323B38) else Color(0xFF94A3B8)

    val sciBg = if (isDarkTheme) DarkScientificKeyBg else LightScientificKeyBg
    val sciContent = if (isDarkTheme) DarkKeyText else Color.White

    val numBg = if (isDarkTheme) DarkNumberKeyBg else LightNumberKeyBg
    val numContent = if (isDarkTheme) DarkKeyText else LightNumberKeyContent

    val opBg = if (isDarkTheme) DarkOperatorKeyBg else LightOperatorKeyBg
    val opContent = if (isDarkTheme) DarkKeyText else LightOperatorKeyContent

    val disabledBg = if (isDarkTheme) Color(0xFF242A27) else Color(0xFFE2E8F0)
    val disabledContent = if (isDarkTheme) Color(0xFF8A938E) else Color(0xFF64748B)
    val angleUnitSpoken = if (angleUnitName == "DEG") "Degrees" else "Radians"
    val keypadScrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(faceplateBg)
            .padding(6.dp)
            .verticalScroll(keypadScrollState),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // --- Modifier / Constant Row ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioModifierKey(
                text = "SHIFT",
                bg = ShiftKeyBg,
                textColor = Color.Black,
                isActive = isShiftActive,
                borderColor = keyBorder,
                modifier = Modifier.weight(1f),
                accessibleName = "Shift",
                stateDescription = if (isShiftActive) "On" else "Off",
                onClick = onToggleShift
            )
            CasioModifierKey(
                text = "ALPHA",
                bg = disabledBg,
                textColor = disabledContent,
                isActive = false,
                borderColor = keyBorder,
                modifier = Modifier.weight(1f),
                accessibleName = "Alpha, not available",
                stateDescription = "Unavailable",
                enabled = false,
                onClick = {}
            )
            CasioModifierKey(
                text = "%",
                bg = FuncKeyBg,
                textColor = KeyTextLight,
                isActive = false,
                borderColor = keyBorder,
                modifier = Modifier.weight(1f),
                accessibleName = "Percent",
                onClick = { onInsertText("%") }
            )
            CasioModifierKey(
                text = "!",
                bg = FuncKeyBg,
                textColor = KeyTextLight,
                isActive = false,
                borderColor = keyBorder,
                modifier = Modifier.weight(1f),
                accessibleName = "Factorial",
                onClick = { onInsertText("!") }
            )
            CasioModifierKey(
                text = "DEG/RAD",
                bg = FuncKeyBg,
                textColor = KeyTextLight,
                isActive = false,
                borderColor = keyBorder,
                modifier = Modifier.weight(1f),
                accessibleName = "Angle unit",
                stateDescription = angleUnitSpoken,
                onClick = onToggleAngleUnit
            )
        }

        // --- Trigonometric and grouping ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell(
                if (isShiftActive) "sin⁻¹" else "sin",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Inverse sine" else "Sine",
                testTag = "calculator_key_sin"
            ) { onInsertText(if (isShiftActive) "asin(" else "sin(") }
            CasioKeyCell(
                if (isShiftActive) "cos⁻¹" else "cos",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Inverse cosine" else "Cosine",
                testTag = "calculator_key_cos"
            ) { onInsertText(if (isShiftActive) "acos(" else "cos(") }
            CasioKeyCell(
                if (isShiftActive) "tan⁻¹" else "tan",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Inverse tangent" else "Tangent",
                testTag = "calculator_key_tan"
            ) { onInsertText(if (isShiftActive) "atan(" else "tan(") }
            CasioKeyCell("(", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("(") }
            CasioKeyCell(")", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText(")") }
        }

        // --- Roots, power and absolute value ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell(
                if (isShiftActive) "∛" else "√",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Cube root" else "Square root",
                testTag = "calculator_key_sqrt"
            ) { onInsertText(if (isShiftActive) "cbrt(" else "√(") }
            CasioKeyCell("|x|", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("abs(") }
            CasioKeyCell(
                if (isShiftActive) "x³" else "x²",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "x cubed" else "x squared",
                testTag = "calculator_key_x2"
            ) { onInsertText(if (isShiftActive) "^3" else "^2") }
            CasioKeyCell(
                if (isShiftActive) "x!" else "x⁻¹",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Factorial" else "Reciprocal",
                testTag = "calculator_key_reciprocal"
            ) { onInsertText(if (isShiftActive) "!" else "^-1") }
            CasioKeyCell("xʸ", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("^") }
        }

        // --- Logarithms, exponentials and constants ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell(
                if (isShiftActive) "10ˣ" else "log",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Power of ten" else "Logarithm base ten",
                testTag = "calculator_key_log"
            ) { onInsertText(if (isShiftActive) "10^(" else "log(") }
            CasioKeyCell(
                if (isShiftActive) "eˣ" else "ln",
                sciBg, sciContent, keyBorder, Modifier.weight(1f),
                accessibleName = if (isShiftActive) "Natural exponential" else "Natural logarithm",
                testTag = "calculator_key_ln"
            ) { onInsertText(if (isShiftActive) "e^(" else "ln(") }
            CasioKeyCell("π", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("π") }
            CasioKeyCell("e", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("e") }
            CasioKeyCell("∛", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("cbrt(") }
        }

        // --- Direct inverse and special functions ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell("sin⁻¹", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("asin(") }
            CasioKeyCell("cos⁻¹", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("acos(") }
            CasioKeyCell("tan⁻¹", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("atan(") }
            CasioKeyCell("x³", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("^3") }
            CasioKeyCell("10ˣ", sciBg, sciContent, keyBorder, Modifier.weight(1f)) { onInsertText("10^(") }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // --- Lower Numeric & Operator Keypad Grid (4x5) ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell("7", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("7") }
            CasioKeyCell("8", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("8") }
            CasioKeyCell("9", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("9") }
            CasioKeyCell("DEL", DelKeyBg, Color(0xFF021A14), keyBorder, Modifier.weight(1f)) { onDeleteClick() }
            CasioKeyCell("AC", AcKeyBg, Color(0xFF021A14), keyBorder, Modifier.weight(1f)) { onClearClick() }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell("4", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("4") }
            CasioKeyCell("5", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("5") }
            CasioKeyCell("6", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("6") }
            CasioKeyCell("×", opBg, opContent, keyBorder, Modifier.weight(1f)) { onOperatorClick("×") }
            CasioKeyCell("÷", opBg, opContent, keyBorder, Modifier.weight(1f)) { onOperatorClick("÷") }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell("1", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("1") }
            CasioKeyCell("2", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("2") }
            CasioKeyCell("3", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("3") }
            CasioKeyCell("+", opBg, opContent, keyBorder, Modifier.weight(1f)) { onOperatorClick("+") }
            CasioKeyCell("−", opBg, opContent, keyBorder, Modifier.weight(1f)) { onOperatorClick("−") }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CasioKeyCell("0", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick("0") }
            CasioKeyCell(".", numBg, numContent, keyBorder, Modifier.weight(1f)) { onDigitClick(".") }
            CasioKeyCell("π", numBg, numContent, keyBorder, Modifier.weight(1f)) { onInsertText("π") }
            CasioKeyCell("e", numBg, numContent, keyBorder, Modifier.weight(1f)) { onInsertText("e") }

            CasioEqualsCell(
                containerColor = opBg,
                contentColor = opContent,
                borderColor = keyBorder,
                modifier = Modifier.weight(1f),
                onEqualsClick = onEqualsClick
            )
        }
    }
}

@Composable
private fun CasioModifierKey(
    text: String,
    bg: Color,
    textColor: Color,
    isActive: Boolean,
    borderColor: Color,
    modifier: Modifier = Modifier,
    accessibleName: String = text,
    stateDescription: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val keyShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    val activeBorder = if (isActive && enabled) Color.White else borderColor

    AccessibleCalculatorKey(
        accessibleName = accessibleName,
        onClick = onClick,
        enabled = enabled,
        containerColor = bg,
        contentColor = textColor,
        modifier = modifier
            .fillMaxHeight()
            .shadow(elevation = if (enabled) 2.5.dp else 0.dp, shape = keyShape)
            .border(if (isActive && enabled) 2.dp else 1.dp, activeBorder, keyShape),
        shape = keyShape,
        stateDescription = stateDescription,
        testTag = "calculator_key_$text"
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
private fun CasioKeyCell(
    primaryLabel: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    accessibleName: String = accessibleKeyName(primaryLabel),
    testTag: String = "calculator_key_$primaryLabel",
    onClick: () -> Unit
) {
    val keyShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    AccessibleCalculatorKey(
        accessibleName = accessibleName,
        onClick = onClick,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .fillMaxHeight()
            .shadow(elevation = 2.5.dp, shape = keyShape)
            .border(1.dp, borderColor, keyShape),
        shape = keyShape,
        testTag = testTag
    ) {
        Text(
            text = primaryLabel,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .clearAndSetSemantics {}
        )
    }
}

private fun accessibleKeyName(primaryLabel: String): String = when (primaryLabel) {
    "." -> "Decimal point"
    "+" -> "Plus"
    "−" -> "Minus"
    "×" -> "Multiply"
    "÷" -> "Divide"
    "AC" -> "All clear"
    "DEL" -> "Delete"
    "√" -> "Square root"
    "∛" -> "Cube root"
    "|x|" -> "Absolute value"
    "x²" -> "x squared"
    "x³" -> "x cubed"
    "x⁻¹" -> "Reciprocal"
    "x!" -> "Factorial"
    "xʸ" -> "Power"
    "log" -> "Logarithm base ten"
    "10ˣ" -> "Power of ten"
    "ln" -> "Natural logarithm"
    "eˣ" -> "Natural exponential"
    "π" -> "Pi"
    "e" -> "Euler's number"
    "%" -> "Percent"
    "!" -> "Factorial"
    "sin" -> "Sine"
    "cos" -> "Cosine"
    "tan" -> "Tangent"
    "sin⁻¹" -> "Inverse sine"
    "cos⁻¹" -> "Inverse cosine"
    "tan⁻¹" -> "Inverse tangent"
    "asin" -> "Inverse sine"
    "acos" -> "Inverse cosine"
    "atan" -> "Inverse tangent"
    "(" -> "Open parenthesis"
    ")" -> "Close parenthesis"
    else -> primaryLabel
}

@Composable
private fun CasioEqualsCell(
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onEqualsClick: () -> Unit
) {
    val keyShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    AccessibleCalculatorKey(
        accessibleName = "Equals",
        onClick = onEqualsClick,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .fillMaxHeight()
            .shadow(elevation = 2.5.dp, shape = keyShape)
            .border(1.dp, borderColor, keyShape),
        shape = keyShape,
        testTag = "calculator_key_equals"
    ) {
        Text(
            text = "=",
            color = contentColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}
