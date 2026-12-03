package com.example.voiceassistant.automation

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/** One on-screen node as seen by the automation layer, with a stable index for this snapshot. */
data class DumpNode(
    val index: Int,
    val className: String,
    val idSuffix: String?,
    val text: String?,
    val desc: String?,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val bounds: Rect,
    val treePath: String,
    val node: AccessibilityNodeInfo
) {
    /** Human readable name used in prompts, confirmations and overlays. */
    val label: String get() = text ?: desc ?: idSuffix ?: className
}

/** Result of one automation step. */
sealed interface StepOutcome {
    /** The step worked. [method] says how (accessibility click, gesture, Shizuku...). */
    data class Ok(val method: String = "") : StepOutcome

    /** The step failed but the run may continue or retry. */
    data class Failed(val reason: String) : StepOutcome

    /** Stop the whole run; the user must take over (PIN field, payment screen...). */
    data class Halted(val reason: String) : StepOutcome

    /** The user said no to a confirmation. */
    data class Declined(val reason: String) : StepOutcome
}
