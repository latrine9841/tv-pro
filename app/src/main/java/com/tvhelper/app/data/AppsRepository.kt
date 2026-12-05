package com.tvhelper.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.tvhelper.app.model.AppSettings
import com.tvhelper.app.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Discovers ALL launchable apps on Android TV (including sideloaded APKs),
 * caches their icons off the UI thread for 60 FPS scrolling, and supports
 * custom ordering, pinning, hiding, app info, and direct uninstallation.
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

        pm.queryIntentActivities(leanbackIntent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg != context.packageName) {
                allResolveInfos[pkg] = ri.loadLabel(pm).toString()
            }
        }

        pm.queryIntentActivities(standardIntent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg != context.packageName && !allResolveInfos.containsKey(pkg)) {
                allResolveInfos[pkg] = ri.loadLabel(pm).toString()
            }
        }

        val pinnedSet = settings.pinnedAppPackages.toSet()
        val hiddenSet = settings.hiddenAppPackages.toSet()
        val orderMap = settings.customAppOrder.withIndex().associate { it.value to it.index }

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
                    .thenBy { orderMap[it.packageName] ?: Int.MAX_VALUE }
                    .thenByDescending { it.isSideloaded }
                    .thenBy { it.label.lowercase() }
            )
    }

    /**
     * Loads and scales app icons on Dispatchers.IO so Compose never blocks the UI thread.
     */
    suspend fun loadIconsMap(apps: List<InstalledAppInfo>): Map<String, ImageBitmap> =
        withContext(Dispatchers.IO) {
            val map = HashMap<String, ImageBitmap>(apps.size)
            for (app in apps) {
                try {
                    val drawable = pm.getApplicationBanner(app.packageName)
                        ?: pm.getApplicationIcon(app.packageName)
                    val w = if (drawable.intrinsicWidth > drawable.intrinsicHeight * 1.3f) 192 else 96
                    val h = 96
                    map[app.packageName] = drawable.toBitmap(w, h).asImageBitmap()
                } catch (_: Exception) {
                }
            }
            map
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

    fun uninstallApp(packageName: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(packageName: String): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
