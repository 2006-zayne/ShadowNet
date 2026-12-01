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

    /**
     * Process-scoped flag: set once [MainActivity] has been created in this
     * process. Survives configuration changes (same process) but resets on
     * process death, letting the activity distinguish a true cold start —
     * where the restored back stack must not surface the lock screen — from
     * an in-process recreation such as rotation.
     */
    companion object {
        @Volatile
        var activityHasRun: Boolean = false
    }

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
