package com.example.voiceassistant.automation

import com.example.voiceassistant.App
import com.example.voiceassistant.ai.AiJson
import com.example.voiceassistant.ai.AiMessage
import com.example.voiceassistant.ai.AiPool
import com.example.voiceassistant.ai.AiRequest
import com.example.voiceassistant.config.ActionStep
import com.example.voiceassistant.config.TargetSpec
import com.example.voiceassistant.service.AutomationAccessibilityService
import kotlinx.coroutines.CancellationException

/**
 * When a saved selector no longer matches, asks the AI which on-screen node the step meant.
 * Never runs on screens that are sensitive or whose app policy forbids sending screen content.
 */
class SelfHealer(private val app: App) {

    data class Healed(val node: DumpNode, val spec: TargetSpec)

    suspend fun heal(svc: AutomationAccessibilityService, step: ActionStep, stepLabel: String): Healed? {
        val pkg = svc.currentPackage
        if (!app.sensitiveScreenPolicy.canSendScreenToAi(pkg, isError = true)) return null
        val appCfg = app.configManager.appEntryForPackage(pkg)?.second
        if (appCfg?.ai?.allowSelectorHealing == false) return null
        val nodes = NodeTreeDumper.snapshot(svc, appCfg?.ai?.maxTreeNodes?.takeIf { it > 0 } ?: 200)
        if (nodes.isEmpty()) return null

        val prompt = buildString {
            append("STEP: ").append(step.name).append(" (").append(step.action).append(")\n")
            append("WANTED: ").append(stepLabel).append('\n')
            append("NODES (index|class|id|text|desc|flags):\n").append(NodeTreeDumper.format(nodes))
        }
        val resp = try {
            app.aiOrchestrator.complete(
                pool = AiPool.FAST,
                request = AiRequest(listOf(AiMessage("user", prompt)), SYSTEM, 0f, 120, true),
                validate = { parseIndex(it) != null }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return null
        }
        val idx = parseIndex(resp.text) ?: return null
        val n = nodes.getOrNull(idx) ?: return null
        val spec = when {
            !n.idSuffix.isNullOrBlank() -> TargetSpec(idSuffix = n.idSuffix)
            !n.text.isNullOrBlank() -> TargetSpec(text = n.text)
            !n.desc.isNullOrBlank() -> TargetSpec(desc = n.desc)
            else -> TargetSpec(treePath = n.treePath)
        }
        return Healed(n, spec)
    }

    private fun parseIndex(text: String): Int? {
        val o = AiJson.extractObject(text) ?: return null
        return AiJson.str(o, "index")?.toIntOrNull()
    }

    private companion object {
        const val SYSTEM = "You pick the one on-screen UI node that matches a described automation step. " +
            "Reply with JSON only: {\"index\": <number>} using an index from the list, or {\"index\": -1} if none fits."
    }
}
