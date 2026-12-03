package com.example.voiceassistant.stt

import android.content.Context
import com.example.voiceassistant.config.SttConfig

/**
 * Placeholder for the sherpa-onnx streaming engine. The sherpa-onnx AAR is not on Maven Central
 * and is not a project dependency, so [load] reports "unavailable". Drop the AAR into app/libs
 * and implement this class against com.k2fsa.sherpa.onnx to enable on-device streaming STT.
 */
class SherpaOnnxEngine(private val context: Context, private val cfg: SttConfig) : SttEngine {
    override fun load(): Boolean = false
    override fun setVocabulary(words: List<String>) = Unit
    override fun start(listener: SttListener) = Unit
    override fun acceptAudio(frame: ShortArray) = Unit
    override fun finalizeUtterance() = Unit
    override fun close() = Unit
}
