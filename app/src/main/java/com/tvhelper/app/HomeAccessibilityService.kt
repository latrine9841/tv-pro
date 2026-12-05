package com.tvhelper.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.tvhelper.app.data.ChannelRepository

/**
 * Intercepts hardware KEYCODE_HOME and stock Google TV launcher windows
 * so pressing Home on the remote always opens TV PRO immediately.
 */
class HomeAccessibilityService : AccessibilityService() {

    companion object {
        private val STOCK_TV_LAUNCHERS = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.google.android.leanbacklauncher",
            "com.android.tv.launcher"
        )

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

    private var lastRedirectMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Keep service alive and bound cleanly on Android TV 11-14
        try {
            serviceInfo = serviceInfo?.apply {
                flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            }
        } catch (_: Exception) {
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event != null && event.keyCode == KeyEvent.KEYCODE_HOME) {
            val enabled = try {
                ChannelRepository(this).loadSettings().overrideHomeButton
            } catch (_: Exception) {
                true
            }
            if (enabled) {
                if (event.action == KeyEvent.ACTION_UP) {
                    launchTvProDashboard()
                }
                return true
            }
        }
        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in STOCK_TV_LAUNCHERS) return

        val enabled = try {
            ChannelRepository(this).loadSettings().overrideHomeButton
        } catch (_: Exception) {
            return
        }
        if (!enabled) return

        launchTvProDashboard()
    }

    private fun launchTvProDashboard() {
        val now = System.currentTimeMillis()
        if (now - lastRedirectMs < 350L) return
        lastRedirectMs = now

        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(MainActivity.EXTRA_OPEN_DASHBOARD, true)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() = Unit
}
