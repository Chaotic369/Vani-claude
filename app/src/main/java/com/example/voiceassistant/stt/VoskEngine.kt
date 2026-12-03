package com.example.voiceassistant.stt

import android.content.Context
import com.example.voiceassistant.config.SttConfig

/**
 * Placeholder for the Vosk engine. The Vosk AAR is not a project dependency yet, so [load]
 * reports "unavailable" and callers fall back to the Android system recognizer.
 * Replace the body with the real org.vosk integration when the dependency is added.
 */
class VoskEngine(private val context: Context, private val cfg: SttConfig) : SttEngine {
    override fun load(): Boolean = false
    override fun setVocabulary(words: List<String>) = Unit
    override fun start(listener: SttListener) = Unit
    override fun acceptAudio(frame: ShortArray) = Unit
    override fun finalizeUtterance() = Unit
    override fun close() = Unit
}
