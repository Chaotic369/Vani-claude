package com.example.voiceassistant.macro

import android.view.accessibility.AccessibilityEvent
import com.example.voiceassistant.config.ActionStep
import com.example.voiceassistant.config.TargetSpec
import com.example.voiceassistant.service.AutomationAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Records taps and typed text from accessibility events while the user demonstrates a task. */
class MacroRecorder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private val steps = ArrayList<ActionStep>()
    private var firstPkg: String? = null

    @Volatile var isRecording: Boolean = false
        private set

    /** Starts recording. Returns false when the accessibility service isn't connected. */
    @Synchronized
    fun start(): Boolean {
        if (AutomationAccessibilityService.instance == null) return false
        steps.clear()
        firstPkg = AutomationAccessibilityService.instance?.currentPackage
        isRecording = true
        job?.cancel()
        job = scope.launch {
            AutomationAccessibilityService.events.collect { e -> onEvent(e.type, e.pkg, e.text) }
        }
        return true
    }

    @Synchronized
    fun stop(): RecordedSession {
        isRecording = false
        job?.cancel()
        job = null
        val out = RecordedSession(firstPkg, steps.toList())
        steps.clear()
        return out
    }

    @Synchronized
    private fun onEvent(type: Int, pkg: String?, text: String) {
        if (!isRecording) return
        val t = text.trim()
        if (t.isEmpty()) return
        when (type) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> steps += ActionStep(
                step = steps.size + 1,
                name = "tap_" + t.take(20).lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'),
                action = "click",
                target = TargetSpec(textContains = t)
            )
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                val last = steps.lastOrNull()
                if (last != null && last.action == "type_text") {
                    steps[steps.lastIndex] = last.copy(value = t)
                } else {
                    steps += ActionStep(step = steps.size + 1, name = "type_text", action = "type_text", value = t)
                }
            }
        }
    }

    fun shutdown() = scope.cancel()
}
