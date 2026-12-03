package com.example.voiceassistant.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.voiceassistant.App
import com.example.voiceassistant.bridge.ShizukuBridge

data class InstalledAppInfo(val pkg: String, val label: String)

data class LaunchResult(val ok: Boolean, val label: String = "", val pkg: String = "")

/** Resolves spoken app names (labels, packages, user aliases) and launches / closes apps. */
class AppLauncher(private val context: Context) {

    private val aliasManager: AliasManager?
        get() = (context.applicationContext as? App)?.aliasManager

    fun listInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return activities.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            val lbl = ri.loadLabel(pm).toString().trim()
            InstalledAppInfo(pkg, lbl.ifEmpty { pkg })
        }.distinctBy { it.pkg }
    }

    fun resolve(spoken: String): InstalledAppInfo? {
        val q = spoken.trim().lowercase()
        if (q.isEmpty()) return null
        val target = aliasManager?.resolve(q)?.lowercase() ?: q
        val apps = listInstalledApps()
        return apps.firstOrNull { it.label.lowercase() == target || it.pkg.lowercase() == target }
            ?: apps.firstOrNull { it.label.lowercase().contains(target) }
            ?: apps.firstOrNull { it.pkg.lowercase().contains(target) }
    }

    fun open(spoken: String): LaunchResult {
        val info = resolve(spoken)
            ?: return if (CloneAppLauncher(context).launchCloneByLabelOrPackage(spoken)) {
                LaunchResult(true, spoken, spoken)
            } else {
                LaunchResult(false)
            }
        return if (launchPackage(info.pkg)) LaunchResult(true, info.label, info.pkg) else LaunchResult(false)
    }

    fun launchPackage(pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return false
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Force-stops [pkg]. Needs Shizuku; returns false otherwise. */
    fun close(pkg: String): Boolean = ShizukuBridge.forceStop(pkg)
}
