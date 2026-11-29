package com.shadownet.calculator.core.designsystem.theme

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observable view over the existing [ThemePreferenceManager] preference.
 *
 * This is NOT a competing theme system: reads and writes delegate to the same
 * SharedPreferences store. A single application-scoped instance lives in
 * `AppDependencies`; every screen observes [mode] so a theme change made on the
 * privacy screen propagates immediately to the calculator, auth and all
 * protected screens without navigation or recomposition tricks.
 */
class ThemePreferenceStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(ThemePreferenceManager.PREFS_NAME, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(ThemePreferenceManager.getThemeMode(appContext))
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == ThemePreferenceManager.KEY_THEME_MODE) {
            _mode.value = ThemePreferenceManager.getThemeMode(appContext)
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    /** Persist [mode] through the existing manager; [mode] flow updates via the listener. */
    fun set(mode: ThemeMode) {
        ThemePreferenceManager.setThemeMode(appContext, mode)
        _mode.value = mode
    }
}
