package com.example.fasttvlauncher

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OverlayWidgetService : Service() {

    companion object {
        const val ACTION_REFRESH = "com.example.fasttvlauncher.OVERLAY_REFRESH"
        const val ACTION_SET_HIDDEN = "com.example.fasttvlauncher.OVERLAY_SET_HIDDEN"
        const val EXTRA_HIDDEN = "hidden"

        @Volatile var isLauncherForeground: Boolean = false

        fun startOrUpdate(ctx: Context) {
            if (!Prefs.getOverlayEnabled(ctx)) {
                ctx.stopService(Intent(ctx, OverlayWidgetService::class.java))
                return
            }
            if (!Settings.canDrawOverlays(ctx)) return
            val i = Intent(ctx, OverlayWidgetService::class.java).setAction(ACTION_REFRESH)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(i)
            } else {
                ctx.startService(i)
            }
        }

        fun setLauncherVisible(ctx: Context, visible: Boolean) {
            isLauncherForeground = visible
            if (!Settings.canDrawOverlays(ctx) || !Prefs.getOverlayEnabled(ctx)) return
            val i = Intent(ctx, OverlayWidgetService::class.java)
                .setAction(ACTION_SET_HIDDEN)
                .putExtra(EXTRA_HIDDEN, visible)
            try {
                ctx.startService(i)
            } catch (_: Exception) {
            }
        }
    }

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var tvTime: TextView? = null
    private var tvWeather: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())
    private var weatherText: String = "⛅ --°C Shevgaon"

    private val ticker = object : Runnable {
        override fun run() {
            updateText()
            handler.postDelayed(this, 10_000L)
        }
    }

    private val weatherTicker = object : Runnable {
        override fun run() {
            WeatherNewsHelper.fetchWeather { w ->
                weatherText = w
                handler.post { updateText() }
            }
            handler.postDelayed(this, 15 * 60 * 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        if (Settings.canDrawOverlays(this)) {
            createOverlayView()
            handler.post(ticker)
            handler.post(weatherTicker)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Prefs.getOverlayEnabled(this) || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (rootView == null) {
            createOverlayView()
        }
        if (intent?.action == ACTION_SET_HIDDEN) {
            val hidden = intent.getBooleanExtra(EXTRA_HIDDEN, false)
            rootView?.visibility = if (hidden) View.GONE else View.VISIBLE
        } else {
            rootView?.visibility = if (isLauncherForeground) View.GONE else View.VISIBLE
            applyCornerAndStyle()
            updateText()
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val chId = "tv_overlay_ch"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(chId, "Clock Overlay", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val n = NotificationCompat.Builder(this, chId)
            .setContentTitle("Fast TV Clock Overlay")
            .setContentText("Active in background")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        startForeground(101, n)
    }

    private fun createOverlayView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(14, 6, 14, 6)
        }

        val timeView = TextView(this).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(6f, 1f, 2f, Color.argb(220, 0, 0, 0))
        }
        val weatherView = TextView(this).apply {
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(14, 0, 0, 0)
            setShadowLayer(6f, 1f, 2f, Color.argb(220, 0, 0, 0))
        }

        container.addView(timeView)
        container.addView(weatherView)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        rootView = container
        tvTime = timeView
        tvWeather = weatherView
        params = lp

        applyCornerAndStyle()
        container.visibility = if (isLauncherForeground) View.GONE else View.VISIBLE
        windowManager?.addView(container, lp)
    }

    private fun applyCornerAndStyle() {
        val lp = params ?: return
        val corner = Prefs.getOverlayCorner(this)
        lp.gravity = when (corner) {
            "TOP_LEFT" -> Gravity.TOP or Gravity.START
            "BOTTOM_LEFT" -> Gravity.BOTTOM or Gravity.START
            "BOTTOM_RIGHT" -> Gravity.BOTTOM or Gravity.END
            else -> Gravity.TOP or Gravity.END
        }
        lp.x = 24
        lp.y = 16
        val sz = Prefs.getOverlaySizeSp(this).toFloat()
        tvTime?.textSize = sz
        tvWeather?.textSize = (sz - 2f).coerceAtLeast(10f)
        try {
            rootView?.let { windowManager?.updateViewLayout(it, lp) }
        } catch (_: Exception) {
        }
    }

    private fun updateText() {
        val isMr = Prefs.getOverlayLang(this) == "Marathi"
        val loc = if (isMr) Locale("mr", "IN") else Locale.ENGLISH
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        val dateFmt = SimpleDateFormat("EEE, dd MMM", loc)
        val now = Date()
        tvTime?.text = "${timeFmt.format(now)}  |  ${dateFmt.format(now)}"
        val city = if (isMr) "शेवगाव" else "Shevgaon"
        val tempPart = if (WeatherNewsHelper.lastTempC != null) {
            "${WeatherNewsHelper.weatherIcon(WeatherNewsHelper.lastCode)} ${WeatherNewsHelper.lastTempC}°C  $city"
        } else {
            weatherText.replace("Shevgaon", city)
        }
        tvWeather?.text = tempPart
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            rootView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        rootView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
