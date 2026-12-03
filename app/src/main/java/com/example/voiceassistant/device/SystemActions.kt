package com.example.voiceassistant.device

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import com.example.voiceassistant.service.AutomationAccessibilityService

class SystemActions(private val context: Context) {

    private var torchOn = false

    /** Runs a "system" command from commands.json. [args] carries state / delta / etc. */
    fun run(name: String, args: Map<String, String>): Boolean = when (name) {
        "flashlight" -> when (args["state"]?.lowercase()) {
            "on" -> flashlight(true)
            "off" -> flashlight(false)
            else -> flashlight(!torchOn)
        }
        "volume" -> volume(args["delta"]?.toIntOrNull() ?: 1)
        "screen_off" -> AutomationAccessibilityService.instance?.performGlobal("LOCK_SCREEN") ?: false
        "screenshot" -> AutomationAccessibilityService.instance?.performGlobal("TAKE_SCREENSHOT") ?: false
        else -> false
    }

    fun flashlight(on: Boolean): Boolean = try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull() ?: return false
        cm.setTorchMode(id, on)
        torchOn = on
        true
    } catch (_: Exception) {
        false
    }

    private fun volume(delta: Int): Boolean = try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val dir = if (delta >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        repeat(kotlin.math.abs(delta).coerceIn(1, 15)) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
        }
        true
    } catch (_: Exception) {
        false
    }

    fun webSearch(query: String): Boolean {
        if (query.isBlank()) return false
        return try {
            val uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }
}
