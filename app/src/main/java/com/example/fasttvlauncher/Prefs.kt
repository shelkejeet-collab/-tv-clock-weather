package com.example.fasttvlauncher

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "fast_tv_launcher_prefs"
    const val DEFAULT_M3U_URL = "https://raw.githubusercontent.com/shelkejeet-collab/fast-tv-launcher/main/my_channels.m3u"

    const val MODE_FILL = 0
    const val MODE_FIT = 1
    const val MODE_ZOOM = 2

    private fun sp(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun getOverlayEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("overlay_enabled", true)
    fun setOverlayEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("overlay_enabled", v).apply()

    fun getOverlayCorner(ctx: Context): String = sp(ctx).getString("overlay_corner", "TOP_RIGHT") ?: "TOP_RIGHT"
    fun setOverlayCorner(ctx: Context, v: String) = sp(ctx).edit().putString("overlay_corner", v).apply()

    fun getOverlaySizeSp(ctx: Context): Int = sp(ctx).getInt("overlay_size_sp", 16)
    fun setOverlaySizeSp(ctx: Context, v: Int) = sp(ctx).edit().putInt("overlay_size_sp", v.coerceIn(11, 30)).apply()

    fun getOverlayLang(ctx: Context): String = sp(ctx).getString("overlay_lang", "Marathi") ?: "Marathi"
    fun setOverlayLang(ctx: Context, v: String) = sp(ctx).edit().putString("overlay_lang", v).apply()

    fun getFilterLang(ctx: Context): String = sp(ctx).getString("filter_lang", "Marathi") ?: "Marathi"
    fun setFilterLang(ctx: Context, v: String) = sp(ctx).edit().putString("filter_lang", v).apply()

    fun getAutoStartOnBoot(ctx: Context): Boolean = sp(ctx).getBoolean("auto_start_boot", true)
    fun setAutoStartOnBoot(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("auto_start_boot", v).apply()

    fun getM3uUrl(ctx: Context): String = sp(ctx).getString("m3u_url", DEFAULT_M3U_URL) ?: DEFAULT_M3U_URL
    fun setM3uUrl(ctx: Context, v: String) = sp(ctx).edit().putString("m3u_url", v.trim()).putString("m3u_local_uri", "").apply()

    fun getM3uLocalUri(ctx: Context): String = sp(ctx).getString("m3u_local_uri", "") ?: ""
    fun setM3uLocalUri(ctx: Context, v: String) = sp(ctx).edit().putString("m3u_local_uri", v).apply()

    fun getVideoResizeMode(ctx: Context): Int = sp(ctx).getInt("video_resize_mode", MODE_FILL)
    fun setVideoResizeMode(ctx: Context, mode: Int) = sp(ctx).edit().putInt("video_resize_mode", mode).apply()

    fun getFavoriteUrls(ctx: Context): Set<String> =
        sp(ctx).getStringSet("favorite_channel_urls", emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(ctx: Context, url: String): Boolean {
        val current = getFavoriteUrls(ctx).toMutableSet()
        val added = if (current.contains(url)) {
            current.remove(url)
            false
        } else {
            current.add(url)
            true
        }
        sp(ctx).edit().putStringSet("favorite_channel_urls", current).apply()
        return added
    }

    fun getIptvPackages(ctx: Context): Set<String> =
        sp(ctx).getStringSet("iptv_custom_packages", emptySet())?.toSet() ?: emptySet()

    fun setIptvPackages(ctx: Context, pkgs: Set<String>) =
        sp(ctx).edit().putStringSet("iptv_custom_packages", pkgs).apply()

    fun getOttMapping(ctx: Context, key: String): String =
        sp(ctx).getString("ott_map_$key", "") ?: ""

    fun setOttMapping(ctx: Context, key: String, pkg: String) =
        sp(ctx).edit().putString("ott_map_$key", pkg).apply()
}
