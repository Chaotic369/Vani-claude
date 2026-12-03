package com.example.voiceassistant.automation

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import com.example.voiceassistant.service.AutomationAccessibilityService

/** Draws numbered badges over tappable elements so the user can say "tap 3". */
class NumberedOverlay(private val svc: AutomationAccessibilityService) {

    private val main = Handler(Looper.getMainLooper())
    private val wm get() = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: BadgeView? = null

    @Volatile private var nodes: List<DumpNode> = emptyList()

    /** Shows badges and returns how many were drawn. */
    fun show(): Int {
        hide()
        val tappable = NodeTreeDumper.snapshot(svc, 300)
            .filter { it.clickable || it.editable }
            .take(40)
            .mapIndexed { i, n -> n.copy(index = i + 1) }
        nodes = tappable
        if (tappable.isEmpty()) return 0
        main.post {
            val v = BadgeView(svc, tappable)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            runCatching { wm.addView(v, lp) }.onSuccess { view = v }
        }
        return tappable.size
    }

    fun hide() {
        main.post {
            view?.let { runCatching { wm.removeView(it) } }
            view = null
        }
    }

    fun nodeAt(index: Int): DumpNode? = nodes.firstOrNull { it.index == index }

    private class BadgeView(context: Context, private val items: List<DumpNode>) : View(context) {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E600AA66") }
        private val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }

        override fun onDraw(canvas: Canvas) {
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            for (n in items) {
                val cx = n.bounds.left.toFloat() - loc[0] + 26f
                val cy = n.bounds.top.toFloat() - loc[1] + 26f
                canvas.drawCircle(cx, cy, 26f, bg)
                canvas.drawText(n.index.toString(), cx, cy + 12f, fg)
            }
        }
    }
}
