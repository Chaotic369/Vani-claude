package com.example.voiceassistant.device

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent

class MediaController(context: Context) {

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Runs a media command by name: play_pause, next, previous, volume_up, volume_down. */
    fun run(name: String): Boolean = when (name) {
        "play_pause" -> sendKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        "next" -> sendKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        "previous" -> sendKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        "volume_up" -> adjust(AudioManager.ADJUST_RAISE)
        "volume_down" -> adjust(AudioManager.ADJUST_LOWER)
        else -> false
    }

    private fun sendKey(keyCode: Int): Boolean = try {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        true
    } catch (_: Exception) {
        false
    }

    private fun adjust(direction: Int): Boolean = try {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        true
    } catch (_: Exception) {
        false
    }
}
