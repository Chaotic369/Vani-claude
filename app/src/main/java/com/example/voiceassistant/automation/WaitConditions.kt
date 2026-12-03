package com.example.voiceassistant.automation

import com.example.voiceassistant.config.WaitSpec
import com.example.voiceassistant.service.AutomationAccessibilityService
import kotlinx.coroutines.delay

/** Polls the UI until a step's wait_for condition holds or the timeout expires. */
object WaitConditions {

    suspend fun await(svc: AutomationAccessibilityService, spec: WaitSpec?, timeoutMs: Long): Boolean {
        if (spec == null) {
            delay(250)
            return true
        }
        val startChange = svc.lastWindowChangeAt
        val startSig = NodeTreeDumper.signature(svc)
        val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(300L)
        while (System.currentTimeMillis() < deadline) {
            if (spec.windowChanged &&
                (svc.lastWindowChangeAt != startChange || NodeTreeDumper.signature(svc) != startSig)
            ) {
                delay(200)
                return true
            }
            spec.textAppeared?.takeIf { it.isNotBlank() }?.let { t ->
                if (NodeTreeDumper.snapshot(svc, 300).any {
                        it.text?.contains(t, true) == true || it.desc?.contains(t, true) == true
                    }
                ) return true
            }
            spec.nodeExists?.let { target ->
                if (svc.resolver.resolve(target) != null) return true
            }
            if (!spec.windowChanged && spec.textAppeared == null && spec.nodeExists == null) return true
            delay(150)
        }
        return false
    }
}
