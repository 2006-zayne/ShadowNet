package com.shadownet.calculator.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// --- Casio Scientific Calculator Theme Palette ---

// Dark Theme Colors
val DarkFaceplateBg = Color(0xFF161A18)
val DarkScientificKeyBg = Color(0xFF222825)   // Upper scientific keys: dark slate charcoal
val DarkNumberKeyBg = Color(0xFF2C3431)      // Lower numeric keys: distinct warm charcoal
val DarkOperatorKeyBg = Color(0xFF333E3B)    // Operators & equals
val DarkKeyText = Color(0xFFF8FAFC)

// Light Theme Colors (Silver/Grey Professional Casio Style)
val LightFaceplateBg = Color(0xFFCBD5E1)     // Silver-gray calculator body
val LightScientificKeyBg = Color(0xFF475569) // Upper scientific keys: distinct slate gray
val LightScientificKeyText = Color(0xFFF8FAFC)
val LightNumberKeyBg = Color(0xFFF1F5F9)     // Lower numeric keys: light grey/white
val LightNumberKeyText = Color(0xFF0F172A)
val LightOperatorKeyBg = Color(0xFF64748B)   // Operators
val LightOperatorKeyText = Color(0xFFFFFFFF)

// Shared Function / Accent Keys
val FuncKeyBg = Color(0xFF1E2321)
val KeyTextLight = Color(0xFFF8FAFC)

val CasioLcdBg = Color(0xFFD4E2DC)
val CasioLcdText = Color(0xFF13221B)
val CasioLcdDarkBg = Color(0xFF151D19)
val CasioLcdDarkText = Color(0xFF34D399)

// Key category accents
val ShiftKeyBg = Color(0xFFEAB308)       // Yellow SHIFT
val AlphaKeyBg = Color(0xFFEC4899)       // Pink ALPHA
val DelKeyBg = Color(0xFF10B981)         // Green DEL
val AcKeyBg = Color(0xFF059669)          // Green AC
val EqualsKeyBg = Color(0xFF2563EB)      // Blue =

// Theme-aware Faceplate Secondary Label Colors
// Black in light mode for crisp contrast, yellow in dark mode.
fun getSecondaryLabelColor(isDark: Boolean): Color = if (isDark) Color(0xFFFACC15) else Color(0xFF0F172A)
fun getAlphaLabelColor(isDark: Boolean): Color = if (isDark) Color(0xFFF472B6) else Color(0xFF9D174D)

// Compatibility Aliases for Theme.kt
val DarkOperatorKeyContent = DarkKeyText
val DarkScientificKeyContent = DarkKeyText
val DarkNumberKeyContent = DarkKeyText
val LightScientificKeyContent = LightScientificKeyText
val LightNumberKeyContent = LightNumberKeyText
val LightOperatorKeyContent = LightOperatorKeyText

val LightBackground = Color(0xFFE2E8F0)
val LightSurface = Color(0xFFCBD5E1)
val LightDisplayBg = Color(0xFFD4E2DC)
val LightDisplayText = Color(0xFF13221B)
val LightDisplayPreview = Color(0xFF2C5E43)

val DarkBackground = Color(0xFF121514)
val DarkSurface = Color(0xFF191E1C)
val DarkDisplayBg = Color(0xFF151D19)
val DarkDisplayText = Color(0xFF34D399)
val DarkDisplayPreview = Color(0xFF10B981)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val ResultText = Color(0xFF34D399)
val ErrorTextLight = Color(0xFFB91C1C)
val ErrorTextDark = Color(0xFFF87171)

// --- Protected-area semantic palette (WP3 design system) ---
// Restrained, calm tones for the private workspace. These feed the Material3
// semantic slots (error, outline, surfaceVariant, containers) rather than raw UI.

val LightError = Color(0xFFB3261E)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9DEDC)
val LightOnErrorContainer = Color(0xFF410E0B)
val LightOutline = Color(0xFF73777F)
val LightOutlineVariant = Color(0xFFC4C7CF)
val LightSurfaceVariant = Color(0xFFE1E2E8)
val LightOnSurfaceVariant = Color(0xFF46464F)
val LightPrimaryContainer = Color(0xFFDDE4F5)
val LightOnPrimaryContainer = Color(0xFF1A2E52)
val LightSecondaryContainer = Color(0xFFE0E1F9)
val LightOnSecondaryContainer = Color(0xFF161B2C)
val LightTertiary = Color(0xFF6B5D4F)
val LightOnTertiary = Color(0xFFFFFFFF)

val DarkError = Color(0xFFF2B8B5)
val DarkOnError = Color(0xFF601410)
val DarkErrorContainer = Color(0xFF8C1D18)
val DarkOnErrorContainer = Color(0xFFF9DEDC)
val DarkOutline = Color(0xFF8E9199)
val DarkOutlineVariant = Color(0xFF44474E)
val DarkSurfaceVariant = Color(0xFF30343A)
val DarkOnSurfaceVariant = Color(0xFFC4C6D0)
val DarkPrimaryContainer = Color(0xFF2A3D63)
val DarkOnPrimaryContainer = Color(0xFFDDE4F5)
val DarkSecondaryContainer = Color(0xFF2C3044)
val DarkOnSecondaryContainer = Color(0xFFE0E1F9)
val DarkTertiary = Color(0xFFD6C3AC)
val DarkOnTertiary = Color(0xFF3B2F21)

/** Status-chip tones. Color is never the only signal; chips always carry a label. */
enum class ShadowStatusTone { NEUTRAL, INFO, SUCCESS, WARNING, DANGER }

fun shadowStatusColors(tone: ShadowStatusTone, isDark: Boolean): Pair<Color, Color> =
    when (tone) {
        ShadowStatusTone.NEUTRAL ->
            (if (isDark) DarkSurfaceVariant else LightSurfaceVariant) to
                (if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant)
        ShadowStatusTone.INFO ->
            (if (isDark) DarkPrimaryContainer else LightPrimaryContainer) to
                (if (isDark) DarkOnPrimaryContainer else LightOnPrimaryContainer)
        ShadowStatusTone.SUCCESS ->
            (if (isDark) Color(0xFF1E4634) else Color(0xFFC8E6D2)) to
                (if (isDark) Color(0xFFA7F3C9) else Color(0xFF0B3B26))
        ShadowStatusTone.WARNING ->
            (if (isDark) Color(0xFF4A3A17) else Color(0xFFF5E5B8)) to
                (if (isDark) Color(0xFFFCD34D) else Color(0xFF4A3208))
        ShadowStatusTone.DANGER ->
            (if (isDark) DarkErrorContainer else LightErrorContainer) to
                (if (isDark) DarkOnErrorContainer else LightOnErrorContainer)
    }
