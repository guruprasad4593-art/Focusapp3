package com.example.focusapp

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class BlockerService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val prefs = getSharedPreferences("focus", Context.MODE_PRIVATE)
        val end = prefs.getLong("endTime", 0L)
        if (System.currentTimeMillis() >= end) return
        val blocked = prefs.getStringSet("blocked", emptySet()) ?: emptySet()
        if (pkg in blocked) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, "Focus chalu hai! Padhai karo \uD83D\uDCDA", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onInterrupt() {}
}
