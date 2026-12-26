package com.example.fasttvlauncher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class FeaturedItem(
    val badge: String,
    val title: String,
    val meta: String,
    val providerName: String,
    val backdropUrl: String,
    val ottKey: String
)

object TmdbHelper {
    private val pool = Executors.newSingleThreadExecutor()

    private val FALLBACK_SLIDES = listOf(
        FeaturedItem(
            badge = "NEW • UPCOMING",
            title = "नवीन मराठी व हिंदी चित्रपट",
            meta = "ZEE5  •  JioHotstar  •  Netflix  •  Prime Video",
            providerName = "ZEE5",
            backdropUrl = "",
            ottKey = "ZEE5"
        ),
        FeaturedItem(
            badge = "NEW SERIES • OTT",
            title = "नवीन वेब सिरीज व शो",
            meta = "Press OK to open OTT / Live TV",
            providerName = "JioHotstar",
            backdropUrl = "",
            ottKey = "JioHotstar"
        ),
        FeaturedItem(
            badge = "LIVE TV • SD FULL",
            title = "मराठी व हिंदी लाइव्ह टीव्ही",
            meta = "★ Favorites  •  Zero Ads  •  Press OK",
            providerName = "Live TV",
            backdropUrl = "",
            ottKey = "LiveTV"
        )
    )

    fun fetchFeatured(langPref: String, onDone: (List<FeaturedItem>) -> Unit) {
        val key = BuildConfig.TMDB_API_KEY.trim()
        if (key.isEmpty()) {
            onDone(FALLBACK_SLIDES)
            return
        }
        pool.execute {
            try {
                val origLang = when (langPref) {
                    "Marathi" -> "mr"
                    "Hindi" -> "hi"
                    "EN" -> "en"
                    else -> "hi|mr"
                }
                val url = "https://api.themoviedb.org/3/discover/movie" +
                    "?api_key=$key&region=IN&sort_by=primary_release_date.desc" +
                    "&with_original_language=$origLang&page=1"
                val json = JSONObject(WeatherNewsHelper.httpGet(url, 10_000))
                val results = json.optJSONArray("results")
                val list = mutableListOf<FeaturedItem>()
                if (results != null) {
                    val count = minOf(results.length(), 5)
                    for (i in 0 until count) {
                        val obj = results.getJSONObject(i)
                        val title = obj.optString("title").ifEmpty { continue }
                        val release = obj.optString("release_date", "")
                        val rating = obj.optDouble("vote_average", 0.0)
                        val backdrop = obj.optString("backdrop_path", "")
                        val id = obj.optInt("id", -1)
                        val provider = if (id > 0) fetchInProvider(id, key) else "OTT"
                        val ratingStr = if (rating > 0) "★ ${"%.1f".format(rating)}  •  " else ""
                        val meta = "$ratingStr${release.ifEmpty { "2026" }}"
                        val badge = if (release > "2026-12-26") "UPCOMING" else "NEW RELEASE"
                        val ottKey = when {
                            provider.contains("Zee", true) -> "ZEE5"
                            provider.contains("Hotstar", true) || provider.contains("Jio", true) -> "JioHotstar"
                            provider.contains("Netflix", true) -> "Netflix"
                            provider.contains("Prime", true) || provider.contains("Amazon", true) -> "Prime Video"
                            else -> "LiveTV"
                        }
                        list.add(
                            FeaturedItem(
                                badge = badge,
                                title = title,
                                meta = meta,
                                providerName = provider,
                                backdropUrl = if (backdrop.isNotEmpty()) "https://image.tmdb.org/t/p/w780$backdrop" else "",
                                ottKey = ottKey
                            )
                        )
                    }
                }
                onDone(if (list.isNotEmpty()) list else FALLBACK_SLIDES)
            } catch (_: Exception) {
                onDone(FALLBACK_SLIDES)
            }
        }
    }

    private fun fetchInProvider(movieId: Int, apiKey: String): String {
        return try {
            val url = "https://api.themoviedb.org/3/movie/$movieId/watch/providers?api_key=$apiKey"
            val inObj = JSONObject(WeatherNewsHelper.httpGet(url, 6000))
                .optJSONObject("results")?.optJSONObject("IN")
            val flat = inObj?.optJSONArray("flatrate")
            if (flat != null && flat.length() > 0) {
                flat.getJSONObject(0).optString("provider_name", "Upcoming")
            } else {
                "Coming Soon"
            }
        } catch (_: Exception) {
            "Coming Soon"
        }
    }

    fun loadBitmap(urlStr: String, onDone: (Bitmap?) -> Unit) {
        if (urlStr.isEmpty()) {
            onDone(null)
            return
        }
        pool.execute {
            try {
                val conn = URL(urlStr).openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                conn.disconnect()
                onDone(bmp)
            } catch (_: Exception) {
                onDone(null)
            }
        }
    }
}
