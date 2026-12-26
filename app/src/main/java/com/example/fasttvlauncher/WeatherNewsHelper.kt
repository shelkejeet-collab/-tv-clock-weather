package com.example.fasttvlauncher

import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object WeatherNewsHelper {
    private val pool = Executors.newSingleThreadExecutor()

    private const val WEATHER_URL =
        "https://api.open-meteo.com/v1/forecast?latitude=19.3504&longitude=75.2194&current=temperature_2m,weather_code,is_day"

    private const val NEWS_RSS_MARATHI =
        "https://news.google.com/rss/search?q=Shevgaon+OR+Ahilyanagar+OR+Maharashtra+News&hl=mr&gl=IN&ceid=IN:mr"

    @Volatile var lastTempC: Int? = null
    @Volatile var lastCode: Int = 2
    @Volatile var lastNews: String = "ताज्या बातम्या लोड होत आहेत… • OK दाबून SmartTube Live News पहा"

    fun weatherIcon(code: Int): String = when (code) {
        0 -> "☀️"
        1, 2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        in 51..67, in 80..82 -> "🌧️"
        in 95..99 -> "⛈️"
        else -> "🌤️"
    }

    fun weatherLabel(code: Int, marathi: Boolean): String {
        val m = when (code) {
            0 -> "स्वच्छ"
            1, 2 -> "अंशतः ढगाळ"
            3 -> "ढगाळ"
            in 51..67, in 80..82 -> "पाऊस"
            in 95..99 -> "वादळी पाऊस"
            else -> "स्वच्छ"
        }
        val e = when (code) {
            0 -> "Clear"
            1, 2 -> "Partly Cloudy"
            3 -> "Cloudy"
            in 51..67, in 80..82 -> "Rain"
            in 95..99 -> "Storm"
            else -> "Clear"
        }
        return if (marathi) m else e
    }

    fun fetchWeather(onDone: (String) -> Unit) {
        pool.execute {
            try {
                val body = httpGet(WEATHER_URL)
                val cur = JSONObject(body).getJSONObject("current")
                lastTempC = cur.getDouble("temperature_2m").toInt()
                lastCode = cur.optInt("weather_code", 2)
                onDone("${weatherIcon(lastCode)} ${lastTempC}°C Shevgaon")
            } catch (_: Exception) {
                val fallback = if (lastTempC != null) "${weatherIcon(lastCode)} ${lastTempC}°C Shevgaon" else "Shevgaon"
                onDone(fallback)
            }
        }
    }

    fun fetchNews(onDone: (String) -> Unit) {
        pool.execute {
            try {
                val xml = httpGet(NEWS_RSS_MARATHI)
                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(StringReader(xml))
                val headlines = mutableListOf<String>()
                var inItem = false
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && headlines.size < 6) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "item" -> inItem = true
                            "title" -> if (inItem) {
                                val t = parser.nextText().trim()
                                if (t.isNotEmpty()) headlines.add(t)
                            }
                        }
                    } else if (event == XmlPullParser.END_TAG && parser.name == "item") {
                        inItem = false
                    }
                    event = parser.next()
                }
                if (headlines.isNotEmpty()) {
                    lastNews = headlines.joinToString("   •   ")
                }
                onDone(lastNews)
            } catch (_: Exception) {
                onDone(lastNews)
            }
        }
    }

    fun httpGet(urlStr: String, timeoutMs: Int = 9000): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV)")
        return try {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
