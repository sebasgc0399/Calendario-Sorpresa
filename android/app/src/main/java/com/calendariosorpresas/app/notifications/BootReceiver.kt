package com.calendariosorpresas.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * A reboot clears every alarm: this arms the saved plan again, without the
 * network. It also runs after an app update, in case its alarms were dropped.
 * Only the system sends these two broadcasts.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            armSavedNotices(context)
        }
    }
}
