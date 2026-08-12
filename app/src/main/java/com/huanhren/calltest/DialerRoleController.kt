package com.huanhren.calltest

import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.telecom.TelecomManager

class DialerRoleController(
    private val activity: Activity,
) {
    companion object {
        const val REQUEST_CODE_DIALER_ROLE = 2001
    }

    fun isRoleHeld(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = activity.getSystemService(RoleManager::class.java)
            roleManager?.isRoleAvailable(RoleManager.ROLE_DIALER) == true &&
                roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
        } else {
            val telecomManager = activity.getSystemService(TelecomManager::class.java)
            telecomManager?.defaultDialerPackage == activity.packageName
        }
    }

    fun requestRole(): Result<Unit> = runCatching {
        if (isRoleHeld()) return@runCatching

        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = checkNotNull(activity.getSystemService(RoleManager::class.java))
            check(roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                "此设备没有可用的默认电话应用角色"
            }
            roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
        } else {
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(
                    TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
                    activity.packageName,
                )
            }
        }

        activity.startActivityForResult(intent, REQUEST_CODE_DIALER_ROLE)
    }
}
