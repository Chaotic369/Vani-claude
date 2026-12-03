package com.example.voiceassistant.automation

import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.example.voiceassistant.App
import com.example.voiceassistant.bridge.ShizukuBridge
import com.example.voiceassistant.config.TargetSpec
import com.example.voiceassistant.service.AutomationAccessibilityService

/** Performs clicks and text entry, trying accessibility first, then gestures, then Shizuku. */
class ActionDispatcher(private val svc: AutomationAccessibilityService) {

    fun clickDump(n: DumpNode): StepOutcome = clickNode(n.node, n.label)

    fun clickByText(text: String): StepOutcome {
        if (text.isBlank()) return StepOutcome.Failed("Nothing to tap")
        val r = svc.resolver.resolve(TargetSpec(textContains = text))
            ?: return StepOutcome.Failed("Couldn't find \"$text\" on screen")
        return clickResolution(r, text)
    }

    fun clickResolution(r: Resolution, label: String): StepOutcome {
        r.node?.let { return clickNode(it.node, label) }
        val x = r.x ?: return StepOutcome.Failed("No coordinates for \"$label\"")
        val y = r.y ?: return StepOutcome.Failed("No coordinates for \"$label\"")
        return tapXy(x, y)
    }

    fun tapXy(x: Float, y: Float): StepOutcome = when {
        svc.gestures.tap(x, y) -> StepOutcome.Ok("gesture")
        ShizukuBridge.tap(x.toInt(), y.toInt()) -> StepOutcome.Ok("shizuku")
        else -> StepOutcome.Failed("Tap failed")
    }

    private fun clickNode(node: AccessibilityNodeInfo, label: String): StepOutcome {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return StepOutcome.Ok("click")
        var p = node.parent
        var depth = 0
        while (p != null && depth < 6) {
            if (p.isClickable && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return StepOutcome.Ok("parent_click")
            p = p.parent
            depth++
        }
        val rect = android.graphics.Rect().also { node.getBoundsInScreen(it) }
        if (!rect.isEmpty) {
            val r = tapXy(rect.exactCenterX(), rect.exactCenterY())
            if (r is StepOutcome.Ok) return r
        }
        return StepOutcome.Failed("Couldn't tap \"$label\"")
    }

    /** Sets text on [node]. Password / PIN / OTP fields are never filled. */
    fun typeInto(node: AccessibilityNodeInfo?, text: String): StepOutcome {
        val guard = App.instance.safetyGuard
        val target = node ?: svc.activeRoot()?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return StepOutcome.Failed("No text field to type into")
        if (guard.isSensitiveInput(target)) {
            return StepOutcome.Halted("That field looks like a password, PIN or OTP. Please type it yourself.")
        }
        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return StepOutcome.Ok("set_text")
        if (ShizukuBridge.typeText(text)) return StepOutcome.Ok("shizuku_text")
        return StepOutcome.Failed("Couldn't type into the field")
    }

    /** Presses the keyboard's Enter / Search / Go action on the focused field. */
    fun imeEnter(): StepOutcome {
        val focus = svc.activeRoot()?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (Build.VERSION.SDK_INT >= 30 && focus != null &&
            focus.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        ) {
            return StepOutcome.Ok("ime_enter")
        }
        if (ShizukuBridge.sendKeyEvent(66)) return StepOutcome.Ok("shizuku_enter")
        return StepOutcome.Failed("Couldn't press Enter")
    }
}
