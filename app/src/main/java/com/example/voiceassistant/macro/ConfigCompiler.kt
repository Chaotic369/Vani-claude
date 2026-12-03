package com.example.voiceassistant.macro

import com.example.voiceassistant.ai.AiException
import com.example.voiceassistant.ai.AiJson
import com.example.voiceassistant.ai.AiMessage
import com.example.voiceassistant.ai.AiOrchestrator
import com.example.voiceassistant.ai.AiPool
import com.example.voiceassistant.ai.AiRequest
import com.example.voiceassistant.config.ConfigManager
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Turns a demonstration or a plain-language description into a macro the user can review and save.
 * Output is validated by [PatchValidator]; the compiler can never touch security settings or overrides.json.
 */
class ConfigCompiler(
    private val ai: AiOrchestrator,
    private val config: ConfigManager
) {

    suspend fun compileFromDemo(session: RecordedSession, fgPkg: String?): CompileResult {
        if (session.steps.isEmpty()) return CompileResult.Failure("I didn't catch any taps or typing. Try recording again.")
        val stepsJson = config.json.encodeToString(session.steps)
        val prompt = "The user demonstrated this task in app ${session.pkg ?: fgPkg ?: "unknown"}.\n" +
            "Recorded steps (JSON):\n$stepsJson\n\n" +
            "Create the macro. Keep only meaningful steps, replace typed values that should vary with {slot} placeholders " +
            "and list the slot names in \"slots\"."
        return compile(prompt, session.pkg ?: fgPkg)
    }

    suspend fun compileFromDescription(description: String, fgPkg: String?): CompileResult {
        val prompt = "Foreground app: ${fgPkg ?: "unknown"}.\nUser description: $description"
        return compile(prompt, fgPkg)
    }

    private suspend fun compile(prompt: String, pkg: String?): CompileResult {
        val resp = try {
            ai.complete(
                pool = AiPool.COMPILER,
                request = AiRequest(listOf(AiMessage("user", prompt)), SYSTEM, 0.1f, 1500, true),
                validate = { AiJson.extractObject(it) != null }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            return CompileResult.Failure("The AI couldn't help right now: ${e.message}")
        } catch (t: Throwable) {
            return CompileResult.Failure("Compiling failed: ${t.message ?: t.javaClass.simpleName}")
        }
        val obj = AiJson.extractObject(resp.text) ?: return CompileResult.Failure("The AI returned something I couldn't read.")
        AiJson.str(obj, "question")?.takeIf { it.isNotBlank() }?.let { return CompileResult.Question(it) }
        return decode(obj, pkg)
    }

    private fun decode(obj: JsonObject, pkg: String?): CompileResult {
        val parsed: Macro = try {
            config.json.decodeFromJsonElement<Macro>(obj)
        } catch (t: Throwable) {
            return CompileResult.Failure("The macro the AI wrote was malformed.")
        }
        val macro = if (parsed.app.isBlank() && pkg != null) parsed.copy(app = pkg) else parsed
        PatchValidator.validate(macro)?.let { return CompileResult.Failure(it) }
        return CompileResult.Patch(ConfigPatch(macro))
    }

    fun dryRun(patch: ConfigPatch): DryRun {
        val m = patch.macro
        val lines = ArrayList<String>()
        lines += "Macro ${m.id}: ${m.name}"
        m.steps.sortedBy { it.step }.forEach { s ->
            val tgt = s.target?.let { it.textContains ?: it.text ?: it.idSuffix ?: it.desc ?: it.packageName }.orEmpty()
            lines += "${s.step}. ${s.action} $tgt ${s.value.orEmpty()}".trim()
        }
        return DryRun(lines)
    }

    fun save(patch: ConfigPatch): SaveResult {
        PatchValidator.validate(patch.macro)?.let { return SaveResult(false, it) }
        return if (config.saveMacro(patch.macro)) {
            SaveResult(true, "Saved macro \"${patch.macro.name}\". Say one of its triggers to run it.")
        } else {
            SaveResult(false, "Couldn't save the macro.")
        }
    }

    private companion object {
        val SYSTEM = """
You compile phone-automation macros. Reply with ONE JSON object and nothing else.
Either {"question":"<one short clarifying question>"} or a macro:
{"id":"snake_case_id","name":"Readable name","description":"","app":"<package or empty>","risk":null,"triggers":["3-5 phrases in English, Hindi or Hinglish; use {slot} for variable parts"],"slots":["slot names"],"defaultTimeoutMs":3000,"steps":[{"step":1,"name":"open_app","action":"launch","target":{"package":"com.example"}},{"step":2,"name":"tap_search","action":"click","target":{"textContains":"Search"},"wait_for":{"windowChanged":true}},{"step":3,"name":"type_query","action":"type_text","value":"{query}"}]}
Allowed actions: launch, launch_intent, click, type_text, ime_enter, key_action, global, swipe, double_tap, confirm, halt_for_user, read_text, system, media_key.
Target selectors: idSuffix, text, textContains, desc, descContains, xy{xPct,yPct}.
Rules: set risk to send, pay, call or delete when the macro does any of those and add a confirm step before the final irreversible action. Never type passwords, PINs or OTPs; use halt_for_user instead. Never modify security settings.
        """.trimIndent()
    }
}
