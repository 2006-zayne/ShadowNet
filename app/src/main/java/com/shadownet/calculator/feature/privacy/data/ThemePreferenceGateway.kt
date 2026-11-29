package com.shadownet.calculator.feature.privacy.data

import android.content.Context
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.core.designsystem.theme.ThemePreferenceManager

/**
 * Thin adapter over the foundation [ThemePreferenceManager] so the privacy
 * ViewModel stays free of Android [Context] and remains JVM-testable.
 * This is NOT a competing theme system — all reads/writes delegate to the
 * existing manager and its SharedPreferences store.
 */
interface ThemePreferenceGateway {
    fun current(): ThemeMode
    fun set(mode: ThemeMode)
}

class SharedPreferencesThemePreferenceGateway(context: Context) : ThemePreferenceGateway {
    private val appContext = context.applicationContext
    override fun current(): ThemeMode = ThemePreferenceManager.getThemeMode(appContext)
    override fun set(mode: ThemeMode) = ThemePreferenceManager.setThemeMode(appContext, mode)
}
