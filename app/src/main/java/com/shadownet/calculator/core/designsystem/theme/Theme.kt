package com.shadownet.calculator.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

internal fun shadowLightColorScheme() = lightColorScheme(
    primary = LightOperatorKeyBg,
    onPrimary = LightOperatorKeyContent,
    secondary = LightScientificKeyBg,
    onSecondary = LightScientificKeyContent,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    onBackground = LightNumberKeyContent,
    onSurface = LightNumberKeyContent
)

internal fun shadowDarkColorScheme() = darkColorScheme(
    primary = DarkOperatorKeyBg,
    onPrimary = DarkOperatorKeyContent,
    secondary = DarkScientificKeyBg,
    onSecondary = DarkScientificKeyContent,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    onBackground = DarkNumberKeyContent,
    onSurface = DarkNumberKeyContent
)

private val DarkColorScheme = shadowDarkColorScheme()
private val LightColorScheme = shadowLightColorScheme()

/**
 * Theme used by the public calculator surface. Preserves the existing Casio palette
 * and typography; protected-area screens use [ShadowNetTheme].
 */
@Composable
fun CalculatorTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ShadowShapes,
        content = content
    )
}

/**
 * Theme for the protected workspace and all private screens.
 *
 * Uses the same restrained palette as the calculator but the full semantic
 * Material3 scheme (error/outline/containers) required by forms, dialogs and status
 * indicators. Theme mode follows the user's privacy/theme preference via [themeMode];
 * SYSTEM is the default.
 */
@Composable
fun ShadowNetTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    CalculatorTheme(themeMode = themeMode, content = content)
}
