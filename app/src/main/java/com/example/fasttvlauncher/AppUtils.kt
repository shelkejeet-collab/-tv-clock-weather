package com.example.fasttvlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.media.tv.TvInputManager
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

data class InstalledApp(val label: String, val packageName: String)

object AppUtils {
    fun getInstalledLaunchableApps(ctx: Context): List<InstalledApp> {
        val pm = ctx.packageManager
        val map = linkedMapOf<String, InstalledApp>()

        val tvIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val mobIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val all: List<ResolveInfo> = pm.queryIntentActivities(tvIntent, 0) + pm.queryIntentActivities(mobIntent, 0)
        for (ri in all) {
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName || map.containsKey(pkg)) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            map[pkg] = InstalledApp(label, pkg)
        }
        return map.values.sortedBy { it.label.lowercase() }
    }

    fun launchPackage(ctx: Context, pkg: String): Boolean {
        val pm = ctx.packageManager
        val i = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        return if (i != null) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            true
        } else {
            false
        }
    }

    fun launchSmartTubeOrYouTube(ctx: Context) {
        val candidates = listOf(
            "org.smarttube.stable",
            "org.smarttube.beta",
            "com.teamsmart.videomanager.tv",
            "com.google.android.youtube.tv",
            "com.google.android.youtube"
        )
        for (pkg in candidates) {
            if (launchPackage(ctx, pkg)) return
        }
        Toast.makeText(ctx, "SmartTube / YouTube सापडले नाही", Toast.LENGTH_SHORT).show()
    }

    fun openOttCard(ctx: Context, key: String, defaultPackages: List<String>) {
        val mapped = Prefs.getOttMapping(ctx, key)
        if (mapped.isNotEmpty() && launchPackage(ctx, mapped)) return
        for (pkg in defaultPackages) {
            if (launchPackage(ctx, pkg)) return
        }
        Toast.makeText(ctx, "$key साठी Settings मधून ॲप निवडा", Toast.LENGTH_SHORT).show()
    }

    fun openSystemSettings(ctx: Context, action: String) {
        try {
            ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    fun showTvInputDialog(ctx: Context) {
        val items = mutableListOf<Pair<String, () -> Unit>>()
        items.add("📺 Live TV / M3U Player (Inbuilt)" to {
            ctx.startActivity(Intent(ctx, IptvActivity::class.java))
        })

        // Custom IPTV app shortcuts added by user in Settings
        val pm = ctx.packageManager
        val customPkgs = Prefs.getIptvPackages(ctx)
        for (pkg in customPkgs) {
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                pkg
            }
            items.add("📡 $label" to {
                if (!launchPackage(ctx, pkg)) {
                    Toast.makeText(ctx, "$label उघडता आले नाही", Toast.LENGTH_SHORT).show()
                }
            })
        }

        // Hardware HDMI / AV inputs (when supported by TV)
        try {
            val tim = ctx.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            val inputs = tim?.tvInputList.orEmpty()
            for (info in inputs) {
                if (info.isPassthroughInput) {
                    val label = info.loadLabel(ctx)?.toString() ?: info.id
                    items.add("🔌 $label" to {
                        try {
                            val i = Intent(Intent.ACTION_VIEW).setData(
                                android.media.tv.TvContract.buildChannelUriForPassthroughInput(info.id)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(i)
                        } catch (_: Exception) {
                            Toast.makeText(ctx, "$label उपलब्ध नाही", Toast.LENGTH_SHORT).show()
                        }
                    })
                }
            }
        } catch (_: Exception) {
        }

        items.add("⚙️ Manage IPTV Apps & M3U in Settings" to {
            ctx.startActivity(Intent(ctx, SettingsActivity::class.java))
        })

        val labels = items.map { it.first }.toTypedArray()
        AlertDialog.Builder(ctx)
            .setTitle("TV / Input")
            .setItems(labels) { _, idx -> items[idx].second.invoke() }
            .setNegativeButton("Close", null)
            .show()
    }
}
