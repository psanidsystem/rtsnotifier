package com.psacebu.rtsnotify.util

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager

fun isAppDefaultDialer(context: Context): Boolean {
    val telecomManager = context.getSystemService(TelecomManager::class.java) ?: return false
    return telecomManager.defaultDialerPackage == context.packageName
}

fun createDefaultDialerRequestIntent(context: Context): Intent? {
    if (isAppDefaultDialer(context)) return null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
            return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        }
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
    }

    @Suppress("DEPRECATION")
    return Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).putExtra(
        TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
        context.packageName,
    )
}
