package com.shadownet.calculator.core.designsystem.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * CompositionLocal carrying the authoritative [ThemeMode] for the whole app.
 *
 * Provided once by the NavHost host from `AppDependencies.themePreferenceStore.mode`.
 * Every screen reads `LocalThemeMode.current` instead of touching
 * [ThemePreferenceManager] directly, so theme changes propagate reactively and
 * there is exactly one theme authority.
 */
val LocalThemeMode = staticCompositionLocalOf { ThemeMode.SYSTEM }
