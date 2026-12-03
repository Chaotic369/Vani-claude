package com.example.voiceassistant.automation

import com.example.voiceassistant.App
import com.example.voiceassistant.service.AutomationAccessibilityService

/** Auto-taps per-app "popupDismiss" buttons (cookie banners, rating prompts) when a window opens. */
class PopupDismisser(private val svc: AutomationAccessibilityService) {

    private var lastAt = 0L

    fun onWindowChanged(pkg: String) {
        val now = System.currentTimeMillis()
        if (now - lastAt < 1500) return
        val labels = App.instance.configManager.appEntryForPackage(pkg)?.second?.behavior?.popupDismiss.orEmpty()
        if (labels.isEmpty()) return
        val nodes = NodeTreeDumper.snapshot(svc, 150)
        val hit = nodes.firstOrNull { n -> labels.any { l -> n.text.equals(l, true) || n.desc.equals(l, true) } } ?: return
        lastAt = now
        svc.dispatcher.clickDump(hit)
    }
}
