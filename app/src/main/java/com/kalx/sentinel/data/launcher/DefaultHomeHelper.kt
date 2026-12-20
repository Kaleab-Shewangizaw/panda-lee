package com.kalx.sentinel.data.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Default-home status and the official way to ask for it.
 *
 * Since Android 10 the "home app" is a *role* managed by RoleManager. An app can
 * check whether it holds the role and ask the system to show its own
 * confirmation dialog; it can never grant itself the role. If the user has
 * dismissed the dialog repeatedly, the system stops showing it, so we also offer
 * the system "Default home app" settings page as a fallback.
 */
class DefaultHomeHelper(private val context: Context) {

    private val roleManager = context.getSystemService(RoleManager::class.java)

    fun isDefaultHome(): Boolean = roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true

    /** Intent for the system role dialog, or null if the role isn't available. */
    fun requestRoleIntent(): Intent? =
        roleManager?.takeIf { it.isRoleAvailable(RoleManager.ROLE_HOME) }
            ?.createRequestRoleIntent(RoleManager.ROLE_HOME)

    fun homeSettingsIntent(): Intent =
        Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
