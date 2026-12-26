package com.example.fasttvlauncher

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var tvM3uStatus: TextView
    private lateinit var btnOverlayToggle: TextView
    private lateinit var btnCorner: TextView
    private lateinit var btnSize: TextView
    private lateinit var btnLang: TextView
    private lateinit var btnBannerLang: TextView
    private lateinit var btnScale: TextView
    private lateinit var btnBootLaunch: TextView

    private val pickM3u = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            Prefs.setM3uLocalUri(this, uri.toString())
            updateLabels()
            Toast.makeText(this, "लोकल M3U फाईल सेव्ह झाली", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        updateLabels()
    }

    override fun onResume() {
        super.onResume()
        OverlayWidgetService.setLauncherVisible(this, true)
    }

    override fun onPause() {
        OverlayWidgetService.setLauncherVisible(this, false)
        super.onPause()
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0A1320"))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(22), dp(32), dp(22))
        }

        val title = TextView(this).apply {
            text = "Fast TV Launcher v2.1 — Settings"
            setTextColor(Color.WHITE)
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(12))
        }
        box.addView(title)

        // === DEFAULT LAUNCHER, BOOT AUTO-START & NOW PLAYING ===
        box.addView(sectionTitle("Launcher Startup & Now Playing"))
        val startRow = row()
        startRow.addView(makePill("Set as Default Launcher") {
            AppUtils.openSystemSettings(this, Settings.ACTION_HOME_SETTINGS)
        })
        btnBootLaunch = makePill("") {
            val next = !Prefs.getAutoStartOnBoot(this)
            Prefs.setAutoStartOnBoot(this, next)
            updateLabels()
        }
        startRow.addView(btnBootLaunch)
        startRow.addView(makePill("Allow Now Playing (Notification Access)") {
            AppUtils.openSystemSettings(this, "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
        })
        btnBannerLang = makePill("") {
            val langs = listOf("Marathi", "Hindi", "EN", "All")
            val cur = langs.indexOf(Prefs.getFilterLang(this)).coerceAtLeast(0)
            Prefs.setFilterLang(this, langs[(cur + 1) % langs.size])
            updateLabels()
        }
        startRow.addView(btnBannerLang)
        box.addView(startRow)

        // === OVERLAY CONTROLS ===
        box.addView(sectionTitle("Corner Clock & Weather Overlay (External Apps & Live TV)"))
        val ovRow = row()
        btnOverlayToggle = makePill("") {
            val next = !Prefs.getOverlayEnabled(this)
            Prefs.setOverlayEnabled(this, next)
            if (next && !Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                OverlayWidgetService.startOrUpdate(this)
            }
            updateLabels()
        }
        btnCorner = makePill("") {
            val corners = listOf("TOP_RIGHT", "TOP_LEFT", "BOTTOM_RIGHT", "BOTTOM_LEFT")
            val cur = corners.indexOf(Prefs.getOverlayCorner(this)).coerceAtLeast(0)
            Prefs.setOverlayCorner(this, corners[(cur + 1) % corners.size])
            OverlayWidgetService.startOrUpdate(this)
            updateLabels()
        }
        val btnMinus = makePill("A-") {
            Prefs.setOverlaySizeSp(this, Prefs.getOverlaySizeSp(this) - 1)
            OverlayWidgetService.startOrUpdate(this)
            updateLabels()
        }
        btnSize = makePill("") {}
        val btnPlus = makePill("A+") {
            Prefs.setOverlaySizeSp(this, Prefs.getOverlaySizeSp(this) + 1)
            OverlayWidgetService.startOrUpdate(this)
            updateLabels()
        }
        btnLang = makePill("") {
            val next = if (Prefs.getOverlayLang(this) == "Marathi") "English" else "Marathi"
            Prefs.setOverlayLang(this, next)
            OverlayWidgetService.startOrUpdate(this)
            updateLabels()
        }
        ovRow.addView(btnOverlayToggle)
        ovRow.addView(btnCorner)
        ovRow.addView(btnMinus)
        ovRow.addView(btnSize)
        ovRow.addView(btnPlus)
        ovRow.addView(btnLang)
        box.addView(ovRow)

        // === LIVE TV PLAYER & M3U SOURCE ===
        box.addView(sectionTitle("Live TV M3U / M3U8 Source & Screen Mode"))
        tvM3uStatus = TextView(this).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12f
            setPadding(0, 0, 0, dp(6))
        }
        box.addView(tvM3uStatus)

        val m3uRow = row()
        m3uRow.addView(makePill("Set Custom M3U URL") { promptM3uUrl() })
        m3uRow.addView(makePill("Pick Local .M3U File") { pickM3u.launch(arrayOf("*/*")) })
        m3uRow.addView(makePill("Reset Default M3U") {
            Prefs.setM3uUrl(this, Prefs.DEFAULT_M3U_URL)
            updateLabels()
            Toast.makeText(this, "डिफॉल्ट M3U रिसेट झाले", Toast.LENGTH_SHORT).show()
        })
        btnScale = makePill("") {
            Prefs.setVideoResizeMode(this, (Prefs.getVideoResizeMode(this) + 1) % 3)
            updateLabels()
        }
        m3uRow.addView(btnScale)
        box.addView(m3uRow)

        // === TV / INPUT CUSTOM IPTV APPS ===
        box.addView(sectionTitle("TV / Input — Custom IPTV App Shortcuts"))
        val iptvRow = row()
        iptvRow.addView(makePill("Add / Remove IPTV App Shortcuts") { showIptvAppPicker() })
        box.addView(iptvRow)

        // === OTT CARD APP MAPPING ===
        box.addView(sectionTitle("OTT Card App Mapping"))
        val mapRow = row()
        listOf("ZEE5", "JioHotstar", "Netflix", "Prime Video").forEach { key ->
            mapRow.addView(makePill("Map $key") { showOttMapper(key) })
        }
        box.addView(mapRow)

        val backRow = row()
        backRow.addView(makePill("← Back to Launcher") { finish() })
        box.addView(backRow)

        scroll.addView(box)
        return scroll
    }

    private fun updateLabels() {
        btnBootLaunch.text = if (Prefs.getAutoStartOnBoot(this)) "Boot Auto-Open: ON" else "Boot Auto-Open: OFF"
        btnBannerLang.text = "Banner Lang: ${Prefs.getFilterLang(this)}"
        btnOverlayToggle.text = if (Prefs.getOverlayEnabled(this)) "Overlay: ON" else "Overlay: OFF"
        btnCorner.text = "Corner: ${Prefs.getOverlayCorner(this)}"
        btnSize.text = "Size: ${Prefs.getOverlaySizeSp(this)}sp"
        btnLang.text = "Lang: ${Prefs.getOverlayLang(this)}"
        val modeName = when (Prefs.getVideoResizeMode(this)) {
            Prefs.MODE_FIT -> "FIT"
            Prefs.MODE_ZOOM -> "ZOOM"
            else -> "FILL (Full)"
        }
        btnScale.text = "SD Screen: $modeName"
        val local = Prefs.getM3uLocalUri(this)
        tvM3uStatus.text = if (local.isNotEmpty()) {
            "Active: Local .M3U File"
        } else {
            "Active URL: ${Prefs.getM3uUrl(this)}"
        }
    }

    private fun promptM3uUrl() {
        val et = EditText(this).apply {
            setText(Prefs.getM3uUrl(this@SettingsActivity))
            setTextColor(Color.BLACK)
        }
        AlertDialog.Builder(this)
            .setTitle("Paste .M3U / .M3U8 URL")
            .setView(et)
            .setPositiveButton("Save") { _, _ ->
                val url = et.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    Prefs.setM3uUrl(this, url)
                    updateLabels()
                    Toast.makeText(this, "M3U लिंक सेव्ह झाली", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "कृपया वैध http/https लिंक टाका", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showIptvAppPicker() {
        val apps = AppUtils.getInstalledLaunchableApps(this)
        val saved = Prefs.getIptvPackages(this).toMutableSet()
        val names = apps.map { it.label }.toTypedArray()
        val checked = BooleanArray(apps.size) { saved.contains(apps[it].packageName) }

        AlertDialog.Builder(this)
            .setTitle("Select IPTV Apps for TV / Input")
            .setMultiChoiceItems(names, checked) { _, idx, isChecked ->
                val pkg = apps[idx].packageName
                if (isChecked) saved.add(pkg) else saved.remove(pkg)
            }
            .setPositiveButton("Save") { _, _ ->
                Prefs.setIptvPackages(this, saved)
                Toast.makeText(this, "${saved.size} IPTV ॲप्स सेव्ह झाली", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showOttMapper(key: String) {
        val apps = AppUtils.getInstalledLaunchableApps(this)
        val names = (listOf("Default ($key)") + apps.map { it.label }).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Choose app to open for $key")
            .setItems(names) { _, idx ->
                val pkg = if (idx == 0) "" else apps[idx - 1].packageName
                Prefs.setOttMapping(this, key, pkg)
                Toast.makeText(this, "$key अपडेट झाले", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(Color.parseColor("#38BDF8"))
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(12), 0, dp(6))
    }

    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 0, 0, dp(6))
    }

    private fun makePill(text: String, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = 12f
        setBackgroundResource(R.drawable.bg_pill_focus)
        setPadding(dp(12), dp(7), dp(12), dp(7))
        isFocusable = true
        isClickable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(6) }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
