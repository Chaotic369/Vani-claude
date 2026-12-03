package com.example.voiceassistant.automation

import com.example.voiceassistant.config.TargetSpec
import com.example.voiceassistant.service.AutomationAccessibilityService

/** A resolved target: either a node, or raw screen coordinates for xy selectors. */
data class Resolution(val node: DumpNode?, val x: Float?, val y: Float?, val via: String)

/**
 * Finds a [TargetSpec] on screen using the deterministic part of the resolution order:
 * idSuffix -> text -> desc -> classIndex -> treePath -> xy. (AI / OCR healing lives in [SelfHealer].)
 */
class SelectorResolver(private val svc: AutomationAccessibilityService) {

    fun resolve(spec: TargetSpec, nodes: List<DumpNode> = NodeTreeDumper.snapshot(svc, 400)): Resolution? {
        spec.idSuffix?.takeIf { it.isNotBlank() }?.let { id ->
            nodes.firstOrNull { it.idSuffix.equals(id, ignoreCase = true) }?.let { return hit(it, "idSuffix") }
        }
        spec.text?.takeIf { it.isNotBlank() }?.let { t ->
            nodes.firstOrNull { it.text.equals(t, true) || it.desc.equals(t, true) }?.let { return hit(it, "text") }
        }
        spec.textContains?.takeIf { it.isNotBlank() }?.let { t ->
            nodes.firstOrNull { it.text?.contains(t, true) == true }?.let { return hit(it, "textContains") }
            nodes.firstOrNull { it.desc?.contains(t, true) == true }?.let { return hit(it, "textContains") }
        }
        spec.desc?.takeIf { it.isNotBlank() }?.let { d ->
            nodes.firstOrNull { it.desc.equals(d, true) }?.let { return hit(it, "desc") }
        }
        spec.descContains?.takeIf { it.isNotBlank() }?.let { d ->
            nodes.firstOrNull { it.desc?.contains(d, true) == true }?.let { return hit(it, "descContains") }
        }
        spec.classIndex?.takeIf { it.isNotBlank() }?.let { ci ->
            nodes.firstOrNull { "${it.className}[${it.index}]".equals(ci, true) }?.let { return hit(it, "classIndex") }
        }
        spec.treePath?.takeIf { it.isNotBlank() }?.let { p ->
            nodes.firstOrNull { it.treePath == p }?.let { return hit(it, "treePath") }
        }
        spec.xy?.let { xy ->
            val m = svc.displayMetrics()
            val x = xy.x ?: xy.xPct?.let { it * m.widthPixels }
            val y = xy.y ?: xy.yPct?.let { it * m.heightPixels }
            if (x != null && y != null) return Resolution(null, x, y, "xy")
        }
        return null
    }

    private fun hit(n: DumpNode, via: String) = Resolution(n, n.bounds.exactCenterX(), n.bounds.exactCenterY(), via)
}
