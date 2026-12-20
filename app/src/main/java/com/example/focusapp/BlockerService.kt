package com.example.focusapp

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class BlockerService : AccessibilityService() {

    private var lastCheck = 0L
    private var lastAction = 0L
    private var lastStrike = 0L
    private var strikes = 0

    // Ye view-id app updates ke saath badal sakte hain. Kaam na kare toh yahan naye id jodein.
    private val shortsIds = mapOf(
        "com.instagram.android" to listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_viewer_video_layout"
        ),
        "com.google.android.youtube" to listOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_player"
        )
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return

        val pkg = event.packageName?.toString() ?: return
        val prefs = getSharedPreferences("focus", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now >= prefs.getLong("endTime", 0L)) return

        val blocked = prefs.getStringSet("blocked", emptySet()) ?: emptySet()
        if (pkg in blocked) {
            if (now - lastAction > 1000) {
                lastAction = now
                performGlobalAction(GLOBAL_ACTION_HOME)
                Toast.makeText(this, "Focus chalu hai! Padhai karo", Toast.LENGTH_SHORT).show()
            }
            return
        }

        if (prefs.getBoolean("blockShorts", true) && shortsIds.containsKey(pkg) && now - lastCheck > 600) {
            lastCheck = now
            if (isShortsVisible(pkg)) handleShorts(now)
        }
    }

    private fun isShortsVisible(pkg: String): Boolean {
        val root = rootInActiveWindow ?: return false
        if (root.packageName?.toString() != pkg) return false
        val ids = shortsIds[pkg] ?: return false
        for (id in ids) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            if (!nodes.isNullOrEmpty()) return true
        }
        return false
    }

    private fun handleShorts(now: Long) {
        if (now - lastAction < 1200) return
        strikes = if (now - lastStrike < 4000) strikes + 1 else 1
        lastStrike = now
        lastAction = now
        if (strikes >= 3) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            strikes = 0
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        Toast.makeText(this, "Reels/Shorts session me band hain", Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() {}
}
