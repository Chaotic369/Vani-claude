package com.example.voiceassistant.automation

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.example.voiceassistant.service.AutomationAccessibilityService

/** Flattens the accessibility trees of all interactive windows into a compact, indexed list. */
object NodeTreeDumper {

    fun snapshot(svc: AutomationAccessibilityService, maxNodes: Int = 200): List<DumpNode> {
        val result = ArrayList<DumpNode>(minOf(maxNodes, 64))
        for (root in svc.allRoots()) {
            walk(root, "", maxNodes, result)
            if (result.size >= maxNodes) break
        }
        return result
    }

    private fun walk(node: AccessibilityNodeInfo?, path: String, maxNodes: Int, out: MutableList<DumpNode>) {
        if (node == null || out.size >= maxNodes) return
        if (!node.isVisibleToUser) return
        val simpleClass = node.className?.toString()?.substringAfterLast('.') ?: "View"
        val currentPath = if (path.isEmpty()) simpleClass else "$path/$simpleClass"
        val idSuffix = node.viewIdResourceName?.substringAfterLast('/')
        val text = node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val desc = node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        val interesting = node.isClickable || node.isEditable || node.isScrollable ||
            text != null || desc != null || idSuffix != null
        if (interesting && !bounds.isEmpty) {
            out.add(
                DumpNode(
                    index = out.size,
                    className = simpleClass,
                    idSuffix = idSuffix,
                    text = text,
                    desc = desc,
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    scrollable = node.isScrollable,
                    bounds = bounds,
                    treePath = currentPath,
                    node = node
                )
            )
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxNodes) break
            walk(node.getChild(i), "$currentPath[$i]", maxNodes, out)
        }
    }

    /** Cheap fingerprint of the visible UI, used to detect whether an action changed the screen. */
    fun signature(svc: AutomationAccessibilityService): Int {
        var h = svc.currentPackage.hashCode()
        for (n in snapshot(svc, 80)) {
            h = 31 * h + (n.text?.hashCode() ?: 0)
            h = 31 * h + (n.desc?.hashCode() ?: 0)
            h = 31 * h + n.bounds.hashCode()
        }
        return h
    }

    /** index|class|id|text|desc|flags, one line per node. */
    fun format(nodes: List<DumpNode>, maxItems: Int = 80): String {
        if (nodes.isEmpty()) return "(empty)"
        return nodes.take(maxItems).joinToString("\n") { n ->
            val flags = buildString {
                if (n.clickable) append('c')
                if (n.editable) append('e')
                if (n.scrollable) append('s')
            }
            "${n.index}|${n.className}|${n.idSuffix.orEmpty()}|${n.text.orEmpty().take(40)}|${n.desc.orEmpty().take(40)}|$flags"
        }
    }
}
