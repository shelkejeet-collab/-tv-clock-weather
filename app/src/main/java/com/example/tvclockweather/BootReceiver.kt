package com.example.tvclockweather

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            if (!Settings.canDrawOverlays(context)) return

            val prefs = context.getSharedPreferences("tv_overlay_prefs", Context.MODE_PRIVATE)
            val savedCorner = prefs.getString("last_corner", OverlayWidgetService.CORNER_TR)
                ?: OverlayWidgetService.CORNER_TR

            val serviceIntent = Intent(context, OverlayWidgetService::class.java).apply {
                putExtra(OverlayWidgetService.EXTRA_CORNER, savedCorner)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
}
