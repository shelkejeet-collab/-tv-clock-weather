package com.example.tvclockweather

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 64, 64, 64)
        }

        val buttons = listOf(
            "वर-उजवीकडे (Top Right)" to OverlayWidgetService.CORNER_TR,
            "वर-डावीकडे (Top Left)" to OverlayWidgetService.CORNER_TL,
            "खाली-उजवीकडे (Bottom Right)" to OverlayWidgetService.CORNER_BR,
            "खाली-डावीकडे (Bottom Left)" to OverlayWidgetService.CORNER_BL
        )

        buttons.forEach { (label, corner) ->
            val btn = Button(this).apply {
                text = label
                setOnClickListener { startOrMoveOverlay(corner) }
            }
            layout.addView(btn)
        }

        val stopBtn = Button(this).apply {
            text = "विजेट बंद करा"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayWidgetService::class.java))
            }
        }
        layout.addView(stopBtn)

        setContentView(layout)
    }

    private fun startOrMoveOverlay(corner: String) {
        if (!Settings.canDrawOverlays(this)) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(permIntent)
            return
        }

        val serviceIntent = Intent(this, OverlayWidgetService::class.java).apply {
            putExtra(OverlayWidgetService.EXTRA_CORNER, corner)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }
}
