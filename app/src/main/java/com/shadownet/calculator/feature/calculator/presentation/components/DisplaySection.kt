package com.shadownet.calculator.feature.calculator.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadownet.calculator.feature.calculator.presentation.CalculatorUiState
import com.shadownet.calculator.core.accessibility.spokenExpression
import com.shadownet.calculator.core.designsystem.theme.CasioLcdDarkBg
import com.shadownet.calculator.core.designsystem.theme.CasioLcdDarkText
import com.shadownet.calculator.core.designsystem.theme.CasioLcdBg
import com.shadownet.calculator.core.designsystem.theme.CasioLcdText
import com.shadownet.calculator.core.designsystem.theme.ErrorTextDark
import com.shadownet.calculator.core.designsystem.theme.ErrorTextLight

/**
 * Spacious Casio-style Natural Textbook LCD Display Panel with double height (210dp)
 * and top-aligned status indicators and toolbar toggles.
 */
@Composable
fun DisplaySection(
    uiState: CalculatorUiState,
    onToggleHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    LaunchedEffect(uiState.expression) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    val lcdBg = if (isDarkTheme) CasioLcdDarkBg else CasioLcdBg
    val lcdText = if (isDarkTheme) CasioLcdDarkText else CasioLcdText
    val lcdBorder = if (isDarkTheme) Color(0xFF26332E) else Color(0xFFBAC8C0)
    val angleUnitSpoken = if (uiState.angleUnit.name == "DEG") "degrees" else "radians"
    val statusDescription = buildString {
        if (uiState.isShiftActive) append("Shift on. ")
        if (uiState.isAlphaActive) append("Alpha on. ")
        append("Math input. ")
        append("Angle unit $angleUnitSpoken. ")
        append(if (uiState.isScientificMode) "Scientific mode." else "Standard mode.")
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            // Allow enlarged text to grow the display instead of clipping essential content.
            .heightIn(min = 210.dp, max = 280.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(lcdBg)
            .border(1.5.dp, lcdBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Very Top Header: Status Indicators (MATH, DEG/RAD, NORM) + Toolbars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .testTag("calculator_status")
                        .semantics(mergeDescendants = true) { contentDescription = statusDescription },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.isShiftActive) {
                        Text(
                            text = "S",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEAB308),
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                    if (uiState.isAlphaActive) {
                        Text(
                            text = "A",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEC4899),
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                    Text(
                        text = "MATH",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = lcdText.copy(alpha = 0.85f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    Text(
                        text = "•",
                        fontSize = 11.sp,
                        color = lcdText.copy(alpha = 0.5f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    Text(
                        text = uiState.angleUnit.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = lcdText.copy(alpha = 0.85f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    Text(
                        text = "•",
                        fontSize = 11.sp,
                        color = lcdText.copy(alpha = 0.5f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    Text(
                        text = if (uiState.isScientificMode) "NORM-11" else "STD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = lcdText.copy(alpha = 0.85f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Appearance settings",
                            tint = lcdText.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onToggleHistory) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Calculation history",
                            tint = lcdText.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Spacious Expression and Result Display Container
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                // Expression Input Display
                val expressionDescription = "Expression: ${spokenExpression(uiState.expression)}"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calculator_display_expression")
                            .semantics { contentDescription = expressionDescription }
                    ) {
                        Text(
                            text = uiState.expression.ifEmpty { "0" },
                            color = if (uiState.expression.isEmpty()) lcdText.copy(alpha = 0.4f) else lcdText,
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp),
                            fontFamily = FontFamily.Monospace,
                            maxLines = 2,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearAndSetSemantics {}
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Result Output
                val resultText = when {
                    uiState.error != null -> uiState.error
                    uiState.resultPreview.isNotEmpty() -> uiState.resultPreview
                    else -> ""
                }

                val resultColor = if (uiState.error != null) {
                    if (isDarkTheme) ErrorTextDark else ErrorTextLight
                } else {
                    lcdText.copy(alpha = 0.9f)
                }

                if (uiState.accessibilityAnnouncement != null) {
                    Box(
                        modifier = Modifier
                            .size(0.dp)
                            .testTag("calculator_accessibility_announcement")
                            .semantics {
                                contentDescription = uiState.accessibilityAnnouncement
                                liveRegion = LiveRegionMode.Polite
                            }
                    )
                }

                if (resultText.isNotEmpty()) {
                    val resultDescription = if (uiState.error != null) {
                        "Error: ${uiState.error}"
                    } else {
                        "Result: ${spokenExpression(resultText)}"
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calculator_display_result")
                            .semantics { contentDescription = resultDescription }
                    ) {
                        Text(
                            text = resultText,
                            color = resultColor,
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearAndSetSemantics {}
                        )
                    }
                }
            }
        }
    }
}
