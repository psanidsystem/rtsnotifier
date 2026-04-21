package com.psacebu.rtsnotify

object AppVisibilityTracker {
    private var visibleActivityCount: Int = 0

    fun onActivityStarted() {
        visibleActivityCount += 1
    }

    fun onActivityStopped() {
        visibleActivityCount = (visibleActivityCount - 1).coerceAtLeast(0)
    }

    fun isAppVisible(): Boolean = visibleActivityCount > 0
}
