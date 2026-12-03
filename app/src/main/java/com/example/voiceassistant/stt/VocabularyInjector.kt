package com.example.voiceassistant.stt

import android.content.Context
import com.example.voiceassistant.App
import com.example.voiceassistant.device.AppLauncher
import com.example.voiceassistant.device.ContactsResolver

/** Builds the runtime hot-word list (aliases, installed app labels, contact names). */
class VocabularyInjector(private val context: Context) {

    fun build(): List<String> {
        val app = context.applicationContext as App
        val vocab = LinkedHashSet<String>()
        val aliases = app.aliasManager.allAliases()
        vocab.addAll(aliases.keys)
        vocab.addAll(aliases.values)
        runCatching { AppLauncher(context).listInstalledApps().forEach { vocab.add(it.label.lowercase()) } }
        runCatching { ContactsResolver(context, app.aliasManager).allNames().forEach { vocab.add(it.lowercase()) } }
        app.configManager.apps.values.forEach { vocab.addAll(it.voice.vocabulary.map { w -> w.lowercase() }) }
        return vocab.filter { it.isNotBlank() }
    }
}
