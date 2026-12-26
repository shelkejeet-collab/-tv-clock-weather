package com.example.fasttvlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            OverlayWidgetService.startOrUpdate(context)
            if (Prefs.getAutoStartOnBoot(context)) {
                val appCtx = context.applicationContext
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        val launch = Intent(appCtx, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        }
                        appCtx.startActivity(launch)
                    } catch (_: Exception) {
                    }
                }, 1500L)
            }
        }
    }
}
