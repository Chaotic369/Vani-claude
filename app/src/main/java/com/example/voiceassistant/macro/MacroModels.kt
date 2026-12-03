package com.example.voiceassistant.macro

import com.example.voiceassistant.config.ActionStep
import kotlinx.serialization.Serializable

/** A saved, voice-triggered, parameterised automation (macros/<id>.json). */
@Serializable
data class Macro(
    val version: Int = 1,
    val id: String,
    val name: String = "",
    val description: String = "",
    /** Package the macro runs in (informational; used to look up per-app policy). */
    val app: String = "",
    val risk: String? = null,
    val triggers: List<String> = emptyList(),
    val slots: List<String> = emptyList(),
    val defaultTimeoutMs: Long = 3000L,
    val steps: List<ActionStep> = emptyList()
)

/** Fills {slot} placeholders. Unknown placeholders are left untouched. */
object SlotFiller {
    fun fill(raw: String, slots: Map<String, String>): String {
        if (slots.isEmpty() || !raw.contains('{')) return raw
        var out = raw
        for ((k, v) in slots) out = out.replace("{$k}", v)
        return out
    }
}

/** A change proposed by the Config Compiler, shown to the user before it is saved. */
data class ConfigPatch(val macro: Macro)

sealed interface CompileResult {
    data class Patch(val patch: ConfigPatch) : CompileResult
    data class Question(val text: String) : CompileResult
    data class Failure(val message: String) : CompileResult
}

data class SaveResult(val ok: Boolean, val message: String)

data class DryRun(val lines: List<String>)

object PatchSummary {
    fun describe(patch: ConfigPatch): String {
        val m = patch.macro
        return buildString {
            append("New macro \"").append(m.name.ifBlank { m.id }).append("\" with ").append(m.steps.size).append(" steps.")
            if (m.triggers.isNotEmpty()) append("\nSay: ").append(m.triggers.take(3).joinToString(" / "))
            if (m.slots.isNotEmpty()) append("\nSlots: ").append(m.slots.joinToString(", "))
        }
    }
}

/** What the recorder captured while the user demonstrated a task. */
data class RecordedSession(val pkg: String?, val steps: List<ActionStep>)
