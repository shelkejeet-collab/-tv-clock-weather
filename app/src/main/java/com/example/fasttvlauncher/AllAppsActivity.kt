package com.example.fasttvlauncher

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AllAppsActivity : AppCompatActivity() {

    private lateinit var grid: GridLayout
    private lateinit var tvClock: TextView
    private lateinit var tvWeather: TextView
    private var allApps: List<InstalledApp> = emptyList()
    private var sortAsc = true
    private var queryText = ""
    private val handler = Handler(Looper.getMainLooper())

    private val clockTick = object : Runnable {
        override fun run() {
            val now = Date()
            tvClock.text = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(now)
            handler.postDelayed(this, 10_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        allApps = AppUtils.getInstalledLaunchableApps(this)
        setContentView(buildUi())
        renderGrid()
        WeatherNewsHelper.fetchWeather { w -> runOnUiThread { tvWeather.text = w } }
    }

    override fun onResume() {
        super.onResume()
        OverlayWidgetService.setLauncherVisible(this, true)
        handler.post(clockTick)
    }

    override fun onPause() {
        handler.removeCallbacks(clockTick)
        OverlayWidgetService.setLauncherVisible(this, false)
        super.onPause()
    }

    private fun buildUi(): View {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0A1320"))
            setPadding(dp(24), dp(18), dp(24), dp(14))
        }

        // === TOP BAR (Same clean bar as design mockup) ===
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }
        topBar.addView(makePill("📶") { AppUtils.openSystemSettings(this, Settings.ACTION_WIFI_SETTINGS) })
        topBar.addView(makePill("ᛒ") { AppUtils.openSystemSettings(this, Settings.ACTION_BLUETOOTH_SETTINGS) })
        topBar.addView(makePill("⚙") { startActivity(Intent(this, SettingsActivity::class.java)) })
        topBar.addView(makePill("📺 TV / Input") { AppUtils.showTvInputDialog(this) })
        topBar.addView(makePill("↻") {
            allApps = AppUtils.getInstalledLaunchableApps(this)
            renderGrid()
        })

        // Center Now Playing / Quick Media pill
        val centerSpacer = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }
        centerSpacer.addView(makePill("♪ SmartTube / Media") { AppUtils.launchSmartTubeOrYouTube(this) })
        topBar.addView(centerSpacer, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        tvClock = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, dp(10), 0)
        }
        tvWeather = TextView(this).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            text = "⛅ Shevgaon"
        }
        topBar.addView(tvClock)
        topBar.addView(tvWeather)
        outer.addView(topBar)

        // === SUB-HEADER: ← All Apps | Search | Sort A-Z ===
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        header.addView(makePill("← Home") { finish() })
        val title = TextView(this).apply {
            text = "All Apps"
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), 0, dp(16), 0)
        }
        header.addView(title)

        val etSearch = EditText(this).apply {
            hint = "Search apps..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            setBackgroundResource(R.drawable.bg_app_card)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    queryText = s?.toString().orEmpty()
                    renderGrid()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        header.addView(etSearch, LinearLayout.LayoutParams(dp(210), LinearLayout.LayoutParams.WRAP_CONTENT))

        val spacer = View(this)
        header.addView(spacer, LinearLayout.LayoutParams(dp(10), 1))
        val sortBtn = makePill("⇅ A–Z") {}
        sortBtn.setOnClickListener {
            sortAsc = !sortAsc
            sortBtn.text = if (sortAsc) "⇅ A–Z" else "⇅ Z–A"
            renderGrid()
        }
        header.addView(sortBtn)
        outer.addView(header)

        // === 6-COLUMN APP GRID ===
        val scroll = ScrollView(this)
        grid = GridLayout(this).apply {
            columnCount = 6
            useDefaultMargins = false
        }
        scroll.addView(grid)
        outer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val footer = TextView(this).apply {
            text = "Press BACK to return to Home screen"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        outer.addView(footer)
        return outer
    }

    private fun renderGrid() {
        grid.removeAllViews()
        val pm = packageManager
        val filtered = allApps
            .filter { queryText.isBlank() || it.label.contains(queryText, ignoreCase = true) }
            .let { if (sortAsc) it.sortedBy { a -> a.label.lowercase() } else it.sortedByDescending { a -> a.label.lowercase() } }

        filtered.forEach { app ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_app_card)
                setPadding(dp(10), dp(12), dp(10), dp(12))
                isFocusable = true
                isClickable = true
                setOnClickListener { AppUtils.launchPackage(this@AllAppsActivity, app.packageName) }
            }
            val iv = ImageView(this).apply {
                try {
                    setImageDrawable(pm.getApplicationIcon(app.packageName))
                } catch (_: Exception) {
                }
            }
            val tv = TextView(this).apply {
                text = app.label
                setTextColor(Color.WHITE)
                textSize = 12f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(8), 0, 0, 0)
            }
            card.addView(iv, LinearLayout.LayoutParams(dp(34), dp(34)))
            card.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val glp = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(66)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            grid.addView(card, glp)
        }
    }

    private fun makePill(text: String, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = 12f
        setBackgroundResource(R.drawable.bg_pill_focus)
        setPadding(dp(12), dp(6), dp(12), dp(6))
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
