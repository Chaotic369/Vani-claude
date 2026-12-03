package com.example.voiceassistant.audio

import android.content.Context

/**
 * Silero VAD needs the sherpa-onnx runtime, which is not a project dependency. [create] therefore
 * returns null and callers use [EnergyVad]. Implement this against com.k2fsa.sherpa.onnx once the
 * AAR is added to app/libs.
 */
object SileroVad {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context, threshold: Float): VadEngine? = null
}
