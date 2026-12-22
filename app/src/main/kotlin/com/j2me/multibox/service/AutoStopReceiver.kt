package com.j2me.multibox.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Triggered by AlarmManager when a Box or global auto-stop timer expires.
 * Sends a package-scoped broadcast directly to running :box_N worker services
 * so only active processes stop cleanly without waking idle slots.
 */
class AutoStopReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AutoStopScheduler.ACTION_AUTO_STOP_TRIGGER) return
        val targetId = intent.getStringExtra(AutoStopScheduler.EXTRA_TARGET_ID) ?: return

        val scheduler = AutoStopScheduler(context)

        if (targetId == AutoStopScheduler.TARGET_ALL) {
            val stopAllIntent = Intent(BoxRunnerService.ACTION_STOP_ALL_BOXES).apply {
                setPackage(context.packageName)
            }
            context.sendBroadcast(stopAllIntent)
            scheduler.clearAllSchedules()
        } else {
            val stopOneIntent = Intent(BoxRunnerService.ACTION_STOP_BOX_BY_ID).apply {
                setPackage(context.packageName)
                putExtra(BoxRunnerService.EXTRA_BOX_ID, targetId)
            }
            context.sendBroadcast(stopOneIntent)
            scheduler.cancelStop(targetId)
        }
    }
}
