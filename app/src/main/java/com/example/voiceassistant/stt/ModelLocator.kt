package com.example.voiceassistant.stt

import android.content.Context
import java.io.File

/** Finds model files either already on disk (app files dir) or bundled in assets (copied once). */
object ModelLocator {

    /** Returns a real file for [relPath] (e.g. "models/silero_vad.onnx"), or null if absent. */
    fun resolveFile(context: Context, relPath: String): File? {
        val target = File(context.filesDir, relPath)
        if (target.isFile && target.length() > 0) return target
        return try {
            target.parentFile?.mkdirs()
            context.assets.open(relPath).use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
            target.takeIf { it.isFile && it.length() > 0 }
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    /** True when a model directory exists on disk or in assets. */
    fun hasDir(context: Context, relPath: String): Boolean {
        if (File(context.filesDir, relPath).isDirectory) return true
        return try {
            context.assets.list(relPath).orEmpty().isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}

/** PCM16 -> float samples in [-1, 1). */
fun ShortArray.toFloats(): FloatArray = FloatArray(size) { this[it] / 32768f }
