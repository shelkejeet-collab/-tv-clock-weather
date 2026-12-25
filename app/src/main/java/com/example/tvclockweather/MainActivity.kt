package com.example.tvclockweather

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 48, 64, 48)
        }
        val scroll = ScrollView(this).apply { addView(rootLayout) }
        setContentView(scroll)
        renderControls()
    }

    private fun renderControls() {
        val prefs = getSharedPreferences(OverlayWidgetService.PREFS_NAME, MODE_PRIVATE)
        val isEn = prefs.getString(OverlayWidgetService.KEY_LANG, OverlayWidgetService.LANG_MR) ==
            OverlayWidgetService.LANG_EN
        val scale = prefs.getFloat(OverlayWidgetService.KEY_FONT_SCALE, 1.0f)

        rootLayout.removeAllViews()

        val title = TextView(this).apply {
            text = if (isEn) "TV Clock & Weather Settings" else "TV क्लॉक आणि हवामान सेटिंग्ज"
            textSize = 22f
            setPadding(0, 0, 0, 24)
        }
        rootLayout.addView(title)

        // Corner buttons
        val corners = listOf(
            (if (isEn) "Top Right" else "वर-उजवीकडे (Top Right)") to OverlayWidgetService.CORNER_TR,
            (if (isEn) "Top Left" else "वर-डावीकडे (Top Left)") to OverlayWidgetService.CORNER_TL,
            (if (isEn) "Bottom Right" else "खाली-उजवीकडे (Bottom Right)") to OverlayWidgetService.CORNER_BR,
            (if (isEn) "Bottom Left" else "खाली-डावीकडे (Bottom Left)") to OverlayWidgetService.CORNER_BL
        )
        corners.forEach { (label, corner) ->
            rootLayout.addView(Button(this).apply {
                text = label
                setOnClickListener { sendToService { putExtra(OverlayWidgetService.EXTRA_CORNER, corner) } }
            })
        }

        // Font Size controls
        val pct = (scale * 100).roundToInt()
        rootLayout.addView(TextView(this).apply {
            text = if (isEn) "Font Size: $pct%" else "फॉन्ट आकार: $pct%"
            textSize = 16f
            setPadding(0, 24, 0, 8)
        })

        val sizeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnSmaller = Button(this).apply {
            text = if (isEn) "A- Smaller" else "A- लहान करा"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val next = (scale - 0.1f).coerceAtLeast(0.6f)
                prefs.edit().putFloat(OverlayWidgetService.KEY_FONT_SCALE, next).apply()
                sendToService { putExtra(OverlayWidgetService.EXTRA_FONT_SCALE, next) }
                renderControls()
            }
        }
        val btnReset = Button(this).apply {
            text = "100%"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f)
            setOnClickListener {
                prefs.edit().putFloat(OverlayWidgetService.KEY_FONT_SCALE, 1.0f).apply()
                sendToService { putExtra(OverlayWidgetService.EXTRA_FONT_SCALE, 1.0f) }
                renderControls()
            }
        }
        val btnLarger = Button(this).apply {
            text = if (isEn) "A+ Larger" else "A+ मोठा करा"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val next = (scale + 0.1f).coerceAtMost(2.0f)
                prefs.edit().putFloat(OverlayWidgetService.KEY_FONT_SCALE, next).apply()
                sendToService { putExtra(OverlayWidgetService.EXTRA_FONT_SCALE, next) }
                renderControls()
            }
        }
        sizeRow.addView(btnSmaller)
        sizeRow.addView(btnReset)
        sizeRow.addView(btnLarger)
        rootLayout.addView(sizeRow)

        // Language toggle
        rootLayout.addView(Button(this).apply {
            text = if (isEn) "Language: English (Switch to मराठी)" else "भाषा: मराठी (English करा)"
            setOnClickListener {
                val nextLang = if (isEn) OverlayWidgetService.LANG_MR else OverlayWidgetService.LANG_EN
                prefs.edit().putString(OverlayWidgetService.KEY_LANG, nextLang).apply()
                sendToService { putExtra(OverlayWidgetService.EXTRA_LANG, nextLang) }
                renderControls()
            }
        })

        // Stop button
        rootLayout.addView(Button(this).apply {
            text = if (isEn) "Stop Widget" else "विजेट बंद करा"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayWidgetService::class.java))
            }
        })
    }

    private fun sendToService(configure: Intent.() -> Unit) {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        val intent = Intent(this, OverlayWidgetService::class.java).apply(configure)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
