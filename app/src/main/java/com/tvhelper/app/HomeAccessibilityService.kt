package com.tvhelper.app

import android.accessibilityservice.AccessibilityService
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.tvhelper.app.data.ChannelRepository

/**
 * Dynamically discovers ALL installed HOME launcher packages on the device
 * and redirects to TV PRO Dashboard whenever one becomes the active foreground window.
 * Includes a short delayed retry for Android 10 stopAppSwitches() behavior.
 */
class HomeAccessibilityService : AccessibilityService() {

    companion object {
        private val KNOWN_TV_LAUNCHERS = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.google.android.leanbacklauncher",
            "com.android.tv.launcher",
            "com.droidlogic.launcher",
            "com.android.launcher3"
        )

        @Volatile
        var lastDetectedLauncherPkg: String = ""
            private set

        fun isServiceEnabled(context: Context): Boolean {
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                enabled.contains(context.packageName) &&
                    enabled.contains(HomeAccessibilityService::class.java.simpleName)
            } catch (_: Exception) {
                false
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastRedirectMs = 0L
    private var cachedHomePackages: Set<String> = emptySet()
    private var lastPackageQueryMs = 0L

    private fun getHomeLauncherPackages(): Set<String> {
        val now = System.currentTimeMillis()
        if (cachedHomePackages.isEmpty() || now - lastPackageQueryMs > 60_000L) {
            lastPackageQueryMs = now
            val queried = try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                packageManager.queryIntentActivities(intent, 0)
                    .mapNotNull { it.activityInfo?.packageName }
                    .filter {
                        it != packageName &&
                            !it.contains("settings", ignoreCase = true) &&
                            !it.contains("setupwraith", ignoreCase = true)
                    }
                    .toSet()
            } catch (_: Exception) {
                emptySet()
            }
            cachedHomePackages = queried + KNOWN_TV_LAUNCHERS
        }
        return cachedHomePackages
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return

        val homePackages = getHomeLauncherPackages()
        val eventPkg = event.packageName?.toString()
        val activeWindowPkg = try {
            windows?.firstOrNull { it.isActive }?.root?.packageName?.toString()
        } catch (_: Exception) {
            null
        }

        val matchedPkg = when {
            eventPkg != null && eventPkg in homePackages -> eventPkg
            activeWindowPkg != null && activeWindowPkg in homePackages -> activeWindowPkg
            else -> null
        } ?: return

        lastDetectedLauncherPkg = matchedPkg

        val enabled = try {
            ChannelRepository(this).loadSettings().overrideHomeButton
        } catch (_: Exception) {
            return
        }
        if (!enabled) return

        val now = System.currentTimeMillis()
        if (now - lastRedirectMs < 450L) return
        lastRedirectMs = now

        launchTvProNow()
        // Android 10 sometimes ignores immediate startActivity during Home transition;
        // re-check 260ms later and re-trigger if the stock launcher is still in front.
        handler.postDelayed({
            try {
                val stillLauncher = windows?.any {
                    it.isActive && it.root?.packageName?.toString() in homePackages
                } == true
                if (stillLauncher) {
                    launchTvProNow()
                }
            } catch (_: Exception) {
            }
        }, 260L)
    }

    private fun launchTvProNow() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(MainActivity.EXTRA_OPEN_DASHBOARD, true)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            try {
                PendingIntent.getActivity(
                    this,
                    101,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                ).send()
            } catch (_: Exception) {
            }
        }
    }

    override fun onInterrupt() = Unit
}
