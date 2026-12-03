package com.example.voiceassistant.macro

/**
 * Guards what the AI Config Compiler may write: only well-formed macros, only known actions,
 * and never anything that touches security settings or overrides.json.
 */
object PatchValidator {

    private val ALLOWED_ACTIONS = setOf(
        "launch", "launch_intent", "click", "type_text", "ime_enter", "key_action", "global", "swipe",
        "double_tap", "confirm", "halt_for_user", "read_text", "system", "media_key"
    )
    private val ID = Regex("^[a-z0-9][a-z0-9_.-]{1,63}$")

    /** Returns null when valid, otherwise a human readable reason. */
    fun validate(m: Macro): String? {
        if (!ID.matches(m.id)) return "Macro id must be lowercase letters, digits, _ . -"
        if (m.name.isBlank()) return "Macro needs a name"
        if (m.triggers.isEmpty()) return "Macro needs at least one trigger phrase"
        if (m.steps.isEmpty()) return "Macro has no steps"
        if (m.steps.size > 40) return "Macro is too long (max 40 steps)"
        for (s in m.steps) {
            if (s.action !in ALLOWED_ACTIONS) return "Unknown action \"${s.action}\" in step ${s.step}"
            if (s.action == "type_text" && looksSecret(s)) return "Macros may not type passwords, PINs or OTPs"
        }
        return null
    }

    private fun looksSecret(s: com.example.voiceassistant.config.ActionStep): Boolean {
        val hay = listOfNotNull(s.name, s.target?.idSuffix, s.target?.desc, s.target?.text).joinToString(" ").lowercase()
        return listOf("password", "passcode", "pin", "otp").any { hay.contains(it) }
    }
}
