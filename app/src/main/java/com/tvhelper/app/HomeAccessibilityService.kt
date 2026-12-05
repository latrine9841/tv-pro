package com.tvhelper.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.tvhelper.app.data.ChannelRepository

/**
 * Redirects the Google TV / Android TV Home button to TV PRO whenever enabled in Settings.
 */
class HomeAccessibilityService : AccessibilityService() {

    companion object {
        private val STOCK_TV_LAUNCHERS = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.google.android.leanbacklauncher"
        )
    }

    private var lastRedirectMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in STOCK_TV_LAUNCHERS) return

        val now = System.currentTimeMillis()
        if (now - lastRedirectMs < 450L) return

        val settings = try {
            ChannelRepository(this).loadSettings()
        } catch (_: Exception) {
            return
        }
        if (!settings.overrideHomeButton) return

        lastRedirectMs = now
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            putExtra(MainActivity.EXTRA_OPEN_DASHBOARD, true)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() = Unit
}
