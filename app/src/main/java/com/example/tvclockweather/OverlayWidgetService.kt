package com.example.tvclockweather

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class OverlayWidgetService : Service() {

    companion object {
        const val PREFS_NAME = "tv_overlay_prefs"
        const val KEY_CORNER = "last_corner"
        const val KEY_FONT_SCALE = "font_scale"
        const val KEY_LANG = "app_lang"

        const val EXTRA_CORNER = "extra_corner"
        const val EXTRA_FONT_SCALE = "extra_font_scale"
        const val EXTRA_LANG = "extra_lang"

        const val CORNER_TR = "tr"
        const val CORNER_TL = "tl"
        const val CORNER_BR = "br"
        const val CORNER_BL = "bl"

        const val LANG_MR = "mr"
        const val LANG_EN = "en"

        private const val CHANNEL_ID = "tv_overlay_channel"
        private const val NOTIF_ID = 101
        private const val LAT = 19.3504
        private const val LON = 75.2194
    }

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: View
    private lateinit var params: WindowManager.LayoutParams

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClockAndLabels()
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private val weatherRunnable = object : Runnable {
        override fun run() {
            fetchWeather()
            mainHandler.postDelayed(this, 15 * 60 * 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_clock_weather, null)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 32
            y = 32
        }

        windowManager.addView(overlayView, params)

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        moveToCorner(prefs.getString(KEY_CORNER, CORNER_TR) ?: CORNER_TR)
        applyFontScale(prefs.getFloat(KEY_FONT_SCALE, 1.0f))
        updateClockAndLabels()

        mainHandler.post(clockRunnable)
        mainHandler.post(weatherRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        intent?.getStringExtra(EXTRA_CORNER)?.let { corner ->
            moveToCorner(corner)
        }
        if (intent?.hasExtra(EXTRA_FONT_SCALE) == true) {
            val scale = intent.getFloatExtra(EXTRA_FONT_SCALE, 1.0f).coerceIn(0.6f, 2.0f)
            prefs.edit().putFloat(KEY_FONT_SCALE, scale).apply()
            applyFontScale(scale)
        }
        intent?.getStringExtra(EXTRA_LANG)?.let { lang ->
            prefs.edit().putString(KEY_LANG, lang).apply()
            updateClockAndLabels()
        }
        return START_STICKY
    }

    private fun moveToCorner(corner: String) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString(KEY_CORNER, corner)
            .apply()

        params.gravity = when (corner) {
            CORNER_TL -> Gravity.TOP or Gravity.START
            CORNER_BR -> Gravity.BOTTOM or Gravity.END
            CORNER_BL -> Gravity.BOTTOM or Gravity.START
            else -> Gravity.TOP or Gravity.END
        }
        windowManager.updateViewLayout(overlayView, params)
    }

    private fun applyFontScale(scale: Float) {
        overlayView.findViewById<TextView>(R.id.tvClock)
            .setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f * scale)
        overlayView.findViewById<TextView>(R.id.tvDate)
            .setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * scale)
        overlayView.findViewById<TextView>(R.id.tvWeatherIcon)
            .setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f * scale)
        overlayView.findViewById<TextView>(R.id.tvTemp)
            .setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f * scale)
        overlayView.findViewById<TextView>(R.id.tvCity)
            .setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * scale)
        windowManager.updateViewLayout(overlayView, params)
    }

    private fun updateClockAndLabels() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val isEnglish = prefs.getString(KEY_LANG, LANG_MR) == LANG_EN
        val now = Date()

        val timeFmt = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        val dateLocale = if (isEnglish) Locale.ENGLISH else Locale("mr", "IN")
        val dateFmt = SimpleDateFormat("EEE, d MMM", dateLocale)

        overlayView.findViewById<TextView>(R.id.tvClock).text = timeFmt.format(now)
        overlayView.findViewById<TextView>(R.id.tvDate).text = dateFmt.format(now)
        overlayView.findViewById<TextView>(R.id.tvCity).text = if (isEnglish) "Shevgaon" else "शेवगाव"
    }

    private fun fetchWeather() {
        ioExecutor.execute {
            try {
                val apiUrl =
                    "https://api.open-meteo.com/v1/forecast?latitude=$LAT&longitude=$LON&current=temperature_2m,weather_code,is_day"
                val conn = URL(apiUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val current = JSONObject(body).getJSONObject("current")
                val rounded = Math.round(current.getDouble("temperature_2m"))
                val code = current.optInt("weather_code", 3)
                val isDay = current.optInt("is_day", 1) == 1
                val icon = weatherCodeToEmoji(code, isDay)

                mainHandler.post {
                    overlayView.findViewById<TextView>(R.id.tvTemp).text = "${rounded}°C"
                    overlayView.findViewById<TextView>(R.id.tvWeatherIcon).text = icon
                }
            } catch (_: Exception) {
                // Keep last reading when offline
            }
        }
    }

    private fun weatherCodeToEmoji(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "☀️" else "🌙"
        1, 2 -> if (isDay) "⛅" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        95, 96, 99 -> "⛈️"
        else -> "☁️"
    }

    private fun startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TV Clock Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            val notif = Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("TV Clock & Weather active")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .build()
            startForeground(NOTIF_ID, notif)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(clockRunnable)
        mainHandler.removeCallbacks(weatherRunnable)
        ioExecutor.shutdownNow()
        if (::overlayView.isInitialized && overlayView.isAttachedToWindow) {
            windowManager.removeView(overlayView)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
