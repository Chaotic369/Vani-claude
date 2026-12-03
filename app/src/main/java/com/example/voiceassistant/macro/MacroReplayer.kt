package com.example.voiceassistant.macro

import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import com.example.voiceassistant.App
import com.example.voiceassistant.automation.Resolution
import com.example.voiceassistant.automation.SelfHealer
import com.example.voiceassistant.automation.StepOutcome
import com.example.voiceassistant.automation.WaitConditions
import com.example.voiceassistant.config.ActionStep
import com.example.voiceassistant.config.AppConfig
import com.example.voiceassistant.config.TargetSpec
import com.example.voiceassistant.device.AppLauncher
import com.example.voiceassistant.device.MediaController
import com.example.voiceassistant.device.SystemActions
import com.example.voiceassistant.service.AutomationAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonPrimitive

data class ReplayResult(val success: Boolean, val message: String)

/** Executes a list of [ActionStep]s (from an app action or a macro) with slot substitution and safety checks. */
class MacroReplayer(private val app: App) {

    suspend fun run(
        label: String,
        steps: List<ActionStep>,
        slots: Map<String, String>,
        appId: String,
        appCfg: AppConfig?,
        risk: String?,
        defaultTimeoutMs: Long = 3000L,
        progress: ((String) -> Unit)? = null
    ): ReplayResult {
        val svc = AutomationAccessibilityService.instance
            ?: return ReplayResult(false, "Accessibility service isn't connected. Enable it in Setup.")
        if (steps.isEmpty()) return ReplayResult(false, "\"$label\" has no steps.")

        val guard = app.safetyGuard
        val hasOwnConfirm = steps.any { it.action == "confirm" }
        if (!hasOwnConfirm && risk != null && guard.requiresConfirmation(risk, appCfg)) {
            if (!app.confirmationManager.confirm("Run \"$label\"?", risk)) return ReplayResult(false, "Cancelled")
        }

        val healer = SelfHealer(app)
        val readTexts = ArrayList<String>()
        val ordered = steps.sortedBy { it.step }

        for ((i, step) in ordered.withIndex()) {
            progress?.invoke("Step ${i + 1}/${ordered.size}: ${step.name.ifBlank { step.action }}")

            guard.isBlockedScreen(svc.activeRoot(), appCfg)?.let { return ReplayResult(false, it) }
            if (appCfg != null && step.name in appCfg.security.hardBarriers) {
                return ReplayResult(false, "Stopped before \"${step.name}\" — please do this part yourself.")
            }

            val timeout = step.timeoutMs ?: step.waitFor?.timeoutMs ?: defaultTimeoutMs
            val outcome = executeStep(svc, step, slots, appId, appCfg, label, timeout, healer, readTexts)
            when (outcome) {
                is StepOutcome.Ok -> Unit
                is StepOutcome.Failed ->
                    if (!step.optional) return ReplayResult(false, "Step \"${step.name}\" failed: ${outcome.reason}")
                is StepOutcome.Halted -> return ReplayResult(false, outcome.reason)
                is StepOutcome.Declined -> return ReplayResult(false, "Cancelled")
            }
            WaitConditions.await(svc, step.waitFor, timeout)
        }
        val tail = if (readTexts.isEmpty()) "" else ": " + readTexts.joinToString(" | ")
        return ReplayResult(true, "Done: $label$tail")
    }

    private suspend fun executeStep(
        svc: AutomationAccessibilityService,
        step: ActionStep,
        slots: Map<String, String>,
        appId: String,
        appCfg: AppConfig?,
        label: String,
        timeoutMs: Long,
        healer: SelfHealer,
        readTexts: MutableList<String>
    ): StepOutcome {
        val value = step.value?.let { SlotFiller.fill(it, slots) }
        val target = step.target?.let { fillSpec(it, slots) }
        fun opt(k: String): String? = (step.options[k] as? JsonPrimitive)?.content?.let { SlotFiller.fill(it, slots) }

        return when (step.action) {
            "launch" -> {
                val pkg = target?.packageName ?: appCfg?.packageName?.takeIf { it.isNotBlank() }
                    ?: return StepOutcome.Failed("No package to launch")
                if (AppLauncher(app).launchPackage(pkg)) { delay(900); StepOutcome.Ok("launch") }
                else StepOutcome.Failed("Couldn't open $pkg")
            }
            "launch_intent" -> {
                val v = value ?: return StepOutcome.Failed("No intent")
                try {
                    val intent = if (v.contains("://")) Intent(Intent.ACTION_VIEW, Uri.parse(v)) else Intent(v)
                    app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    delay(700)
                    StepOutcome.Ok("intent")
                } catch (_: Exception) {
                    StepOutcome.Failed("Couldn't open $v")
                }
            }
            "global" -> if (svc.performGlobal(value.orEmpty())) StepOutcome.Ok("global") else StepOutcome.Failed("Global action failed")
            "system" -> {
                val v = value.orEmpty()
                val ok = when {
                    v.startsWith("flashlight") -> SystemActions(app).run("flashlight", mapOf("state" to v.substringAfter('_', "toggle")))
                    else -> SystemActions(app).run(v, emptyMap())
                }
                if (ok) StepOutcome.Ok("system") else StepOutcome.Failed("System action failed")
            }
            "media_key" -> if (MediaController(app).run(value.orEmpty().lowercase())) StepOutcome.Ok("media") else StepOutcome.Failed("Media key failed")
            "key_action" -> when (value.orEmpty().uppercase()) {
                "ENTER" -> svc.dispatcher.imeEnter()
                "BACK" -> if (svc.performGlobal("BACK")) StepOutcome.Ok("back") else StepOutcome.Failed("Back failed")
                else -> StepOutcome.Failed("Unsupported key ${value.orEmpty()}")
            }
            "ime_enter" -> svc.dispatcher.imeEnter()
            "confirm" -> {
                val prompt = step.prompt?.let { SlotFiller.fill(it, slots) } ?: "Continue with \"$label\"?"
                val risk = (step.options["risk"] as? JsonPrimitive)?.content ?: "send"
                if (app.confirmationManager.confirm(prompt, risk)) StepOutcome.Ok("confirmed") else StepOutcome.Declined("declined")
            }
            "halt_for_user" -> StepOutcome.Halted(opt("reason") ?: "Please finish this step yourself.")
            "swipe" -> {
                val from = target?.let { svc.resolver.resolve(it) } ?: return StepOutcome.Failed("No swipe start")
                val m = svc.displayMetrics()
                val x2 = opt("toXPct")?.toFloatOrNull()?.times(m.widthPixels) ?: from.x ?: 0f
                val y2 = opt("toYPct")?.toFloatOrNull()?.times(m.heightPixels) ?: from.y ?: 0f
                if (svc.gestures.swipe(from.x ?: 0f, from.y ?: 0f, x2, y2)) StepOutcome.Ok("swipe") else StepOutcome.Failed("Swipe failed")
            }
            "double_tap" -> {
                val r = target?.let { svc.resolver.resolve(it) } ?: return StepOutcome.Failed("No tap target")
                if (svc.gestures.doubleTap(r.x ?: 0f, r.y ?: 0f)) StepOutcome.Ok("double_tap") else StepOutcome.Failed("Double tap failed")
            }
            "read_text" -> {
                val r = target?.let { resolveWithRetry(svc, it, timeoutMs) }
                val text = r?.node?.let { it.text ?: it.desc }
                if (text != null) { readTexts += text; StepOutcome.Ok("read") } else StepOutcome.Failed("Nothing to read")
            }
            "type_text" -> {
                val node: AccessibilityNodeInfo? = target?.let { spec ->
                    resolveWithRetry(svc, spec, timeoutMs)?.node?.node
                        ?: return StepOutcome.Failed("Couldn't find the text field")
                }
                svc.dispatcher.typeInto(node, value.orEmpty())
            }
            "click" -> {
                val spec = target ?: return StepOutcome.Failed("No target")
                val r = resolveWithRetry(svc, spec, timeoutMs)
                if (r != null) {
                    svc.dispatcher.clickResolution(r, step.name)
                } else {
                    val healed = healer.heal(svc, step, spec.textContains ?: spec.text ?: spec.desc ?: step.name)
                    if (healed == null) {
                        StepOutcome.Failed("Couldn't find \"${spec.textContains ?: spec.text ?: spec.idSuffix ?: step.name}\"")
                    } else {
                        val out = svc.dispatcher.clickDump(healed.node)
                        if (out is StepOutcome.Ok) {
                            app.configManager.updateSelectorCache(appId, "${label}#${step.step}", healed.spec)
                        }
                        out
                    }
                }
            }
            else -> StepOutcome.Failed("Unknown action \"${step.action}\"")
        }
    }

    private suspend fun resolveWithRetry(
        svc: AutomationAccessibilityService,
        spec: TargetSpec,
        timeoutMs: Long
    ): Resolution? {
        val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(500L, 8000L)
        var r = svc.resolver.resolve(spec)
        while (r == null && System.currentTimeMillis() < deadline) {
            delay(250)
            r = svc.resolver.resolve(spec)
        }
        return r
    }

    private fun fillSpec(t: TargetSpec, slots: Map<String, String>): TargetSpec = t.copy(
        text = t.text?.let { SlotFiller.fill(it, slots) },
        textContains = t.textContains?.let { SlotFiller.fill(it, slots) },
        desc = t.desc?.let { SlotFiller.fill(it, slots) },
        descContains = t.descContains?.let { SlotFiller.fill(it, slots) }
    )

}
