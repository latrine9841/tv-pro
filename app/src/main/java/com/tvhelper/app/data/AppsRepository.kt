package com.tvhelper.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.tvhelper.app.model.AppSettings
import com.tvhelper.app.model.InstalledAppInfo

/**
 * Discovers ALL launchable apps on the Android TV, including both:
 * - Standard Android TV apps (LEANBACK_LAUNCHER)
 * - Sideloaded phone/tablet APKs (standard LAUNCHER only, which Google TV hides from the home screen!)
 */
class AppsRepository(private val context: Context) {

    private val pm: PackageManager get() = context.packageManager

    fun loadAllApps(settings: AppSettings, includeHidden: Boolean = false): List<InstalledAppInfo> {
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val standardIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val leanbackPackages = pm.queryIntentActivities(leanbackIntent, 0)
            .map { it.activityInfo.packageName }
            .toSet()

        val allResolveInfos = LinkedHashMap<String, String>()

        // Add Leanback apps first
        pm.queryIntentActivities(leanbackIntent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg != context.packageName) {
                allResolveInfos[pkg] = ri.loadLabel(pm).toString()
            }
        }

        // Add standard (sideloaded) apps that Google TV hides
        pm.queryIntentActivities(standardIntent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg != context.packageName && !allResolveInfos.containsKey(pkg)) {
                allResolveInfos[pkg] = ri.loadLabel(pm).toString()
            }
        }

        val pinnedSet = settings.pinnedAppPackages.toSet()
        val hiddenSet = settings.hiddenAppPackages.toSet()

        return allResolveInfos.entries
            .map { (pkg, label) ->
                InstalledAppInfo(
                    packageName = pkg,
                    label = label.ifBlank { pkg },
                    isSideloaded = pkg !in leanbackPackages,
                    isPinned = pkg in pinnedSet,
                    isHidden = pkg in hiddenSet
                )
            }
            .filter { includeHidden || !it.isHidden }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.isPinned }
                    .thenByDescending { it.isSideloaded }
                    .thenBy { it.label.lowercase() }
            )
    }

    fun getAppIcon(packageName: String): Drawable? {
        return try {
            pm.getApplicationBanner(packageName) ?: pm.getApplicationIcon(packageName)
        } catch (_: Exception) {
            try {
                pm.getApplicationIcon(packageName)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
                ?: pm.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
