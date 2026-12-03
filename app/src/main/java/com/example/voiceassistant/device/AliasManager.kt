package com.example.voiceassistant.device

import android.content.Context
import org.json.JSONObject
import java.io.File

/** User-defined spoken aliases ("mom" -> "Mum Home" or a phone number). Persisted in aliases.json. */
class AliasManager(context: Context) {

    private val file = File(context.applicationContext.filesDir, "aliases.json")
    private val aliases: MutableMap<String, String> = linkedMapOf()

    init {
        load()
    }

    @Synchronized
    fun add(spokenAlias: String, target: String) {
        val key = spokenAlias.trim().lowercase()
        if (key.isEmpty() || target.isBlank()) return
        aliases[key] = target.trim()
        persist()
    }

    @Synchronized
    fun remove(spokenAlias: String): Boolean {
        val removed = aliases.remove(spokenAlias.trim().lowercase()) != null
        if (removed) persist()
        return removed
    }

    @Synchronized
    fun resolve(spokenAlias: String): String? = aliases[spokenAlias.trim().lowercase()]

    fun isAlias(spoken: String): Boolean = resolve(spoken) != null

    @Synchronized
    fun allAliases(): Map<String, String> = aliases.toMap()

    private fun load() {
        if (!file.exists()) return
        try {
            val obj = JSONObject(file.readText())
            for (k in obj.keys()) aliases[k.lowercase()] = obj.optString(k, "")
        } catch (_: Exception) {
        }
    }

    private fun persist() {
        try {
            val obj = JSONObject()
            for ((k, v) in aliases) obj.put(k, v)
            file.writeText(obj.toString(2))
        } catch (_: Exception) {
        }
    }
}
