package com.vm.dialer.core.util

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

data class PermissionStatus(
    val hasCallPhone: Boolean,
    val hasReadPhoneState: Boolean,
    val hasReadCallLog: Boolean,
    val hasWriteCallLog: Boolean,
    val hasReadContacts: Boolean,
    val hasWriteContacts: Boolean,
    val hasPostNotifications: Boolean,
    val hasFullScreenIntent: Boolean,
    val isDefaultDialer: Boolean
)

object PermissionHelper {

    fun requiredRuntimePermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.ANSWER_PHONE_CALLS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            list.add(Manifest.permission.READ_PHONE_NUMBERS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun isDefaultDialer(context: Context): Boolean {
        return runCatching {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecomManager?.defaultDialerPackage == context.packageName
        }.getOrDefault(false)
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.canUseFullScreenIntent() ?: true
        } else {
            true
        }
    }

    fun getStatus(context: Context): PermissionStatus {
        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else true

        return PermissionStatus(
            hasCallPhone = isGranted(context, Manifest.permission.CALL_PHONE),
            hasReadPhoneState = isGranted(context, Manifest.permission.READ_PHONE_STATE),
            hasReadCallLog = isGranted(context, Manifest.permission.READ_CALL_LOG),
            hasWriteCallLog = isGranted(context, Manifest.permission.WRITE_CALL_LOG),
            hasReadContacts = isGranted(context, Manifest.permission.READ_CONTACTS),
            hasWriteContacts = isGranted(context, Manifest.permission.WRITE_CONTACTS),
            hasPostNotifications = hasNotifications,
            hasFullScreenIntent = canUseFullScreenIntent(context),
            isDefaultDialer = isDefaultDialer(context)
        )
    }

    fun createDefaultDialerIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            } else null
        } else {
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            }
        }
    }
}
