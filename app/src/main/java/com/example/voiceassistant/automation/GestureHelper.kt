package com.example.voiceassistant.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityNodeInfo
import com.example.voiceassistant.service.AutomationAccessibilityService

/** Taps, swipes and scrolls through AccessibilityService.dispatchGesture. */
class GestureHelper(private val svc: AccessibilityService) {

    fun tap(x: Float, y: Float): Boolean = dispatch(listOf(stroke(x, y, x, y, 0L, 50L)))

    fun doubleTap(x: Float, y: Float): Boolean =
        dispatch(listOf(stroke(x, y, x, y, 0L, 50L), stroke(x, y, x, y, 160L, 50L)))

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 260L): Boolean =
        dispatch(listOf(stroke(x1, y1, x2, y2, 0L, durationMs)))

    /** Scrolls the page content "down" or "up" (towards later / earlier content). */
    fun scroll(direction: String): Boolean {
        val down = when (direction.lowercase()) {
            "down", "next" -> true
            "up", "previous" -> false
            else -> return false
        }
        val root = svc.rootInActiveWindow
        val scrollable = root?.let { findScrollable(it) }
        val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        if (scrollable?.performAction(action) == true) return true
        val m = svc.resources.displayMetrics
        val w = m.widthPixels.toFloat()
        val h = m.heightPixels.toFloat()
        return if (down) swipe(w * 0.5f, h * 0.72f, w * 0.5f, h * 0.28f) else swipe(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.72f)
    }

    /** Scrolls up repeatedly until the screen stops changing (max a handful of swipes). */
    fun scrollToTop(): Boolean {
        val s = svc as? AutomationAccessibilityService ?: return scroll("up")
        var last = NodeTreeDumper.signature(s)
        var moved = false
        repeat(8) {
            if (!scroll("up")) return moved
            Thread.sleep(350)
            val now = NodeTreeDumper.signature(s)
            if (now == last) return true
            last = now
            moved = true
        }
        return moved
    }

    private fun stroke(x1: Float, y1: Float, x2: Float, y2: Float, start: Long, dur: Long) =
        GestureDescription.StrokeDescription(
            Path().apply {
                moveTo(x1, y1)
                if (x1 != x2 || y1 != y2) lineTo(x2, y2)
            },
            start,
            dur.coerceAtLeast(1L)
        )

    private fun dispatch(strokes: List<GestureDescription.StrokeDescription>): Boolean {
        val b = GestureDescription.Builder()
        strokes.forEach { b.addStroke(it) }
        return try {
            svc.dispatchGesture(b.build(), null, null)
        } catch (_: Exception) {
            false
        }
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { c -> findScrollable(c)?.let { return it } }
        }
        return null
    }
}
