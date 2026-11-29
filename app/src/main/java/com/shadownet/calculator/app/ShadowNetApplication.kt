package com.shadownet.calculator.app

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.shadownet.calculator.core.security.SessionManager
import kotlinx.coroutines.launch

/**
 * Application class. Owns [AppDependencies] and wires process-lifecycle events into
 * the session manager so protected sessions lock on backgrounding.
 */
class ShadowNetApplication : Application() {

    lateinit var dependencies: AppDependencies
        private set

    override fun onCreate() {
        super.onCreate()
        dependencies = AppDependencies(this)
        observeProcessLifecycle()
    }

    private fun observeProcessLifecycle() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onStop(owner: androidx.lifecycle.LifecycleOwner) {
                    dependencies.sessionManager.onAppBackgrounded()
                }

                override fun onStart(owner: androidx.lifecycle.LifecycleOwner) {
                    dependencies.sessionManager.onAppForegrounded()
                }
            }
        )
    }
}
