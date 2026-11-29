package com.shadownet.calculator.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * WP2 security regression checks. These assert the absence of permissions/features that would
 * weaken the WP1 privacy baseline; they are not a substitute for a privacy review.
 */
@RunWith(AndroidJUnit4::class)
class CalculatorSecurityRegressionTest {

    @Test
    fun backupRemainsDisabled() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val backupFlag = android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP
        assertEquals(0, context.applicationInfo.flags and backupFlag)
    }

    @Test
    fun noEmergencyNetworkLocationMediaOrContactPermissions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = info.requestedPermissions?.toList().orEmpty()

        listOf(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.CAMERA,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ).forEach { permission ->
            assertFalse("Unexpected permission requested: $permission", requested.contains(permission))
        }
    }
}
