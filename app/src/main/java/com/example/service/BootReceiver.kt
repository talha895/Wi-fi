package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppPreferences
import com.example.data.LogCategory

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val prefs = AppPreferences.getInstance(context)
        val config = prefs.config.value
        if (config.autoEnableOnData && config.startOnBoot) {
            val started = MonitorService.start(context)
            prefs.appendLog(
                if (started) LogCategory.SYSTEM else LogCategory.ERROR,
                if (started) "Boot Auto-Start OK" else "Boot Auto-Start blocked",
                if (started) "Phone restart ke baad monitoring start ho gayi."
                else "Android ne background start restrict kar diya. App khol kar dubara start karein."
            )
        }
    }
}
