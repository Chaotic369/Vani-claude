package com.example.voiceassistant.device

import android.content.Context
import android.content.Intent
import android.net.Uri

class CallController(private val context: Context) {

    /** Places a call directly (CALL_PHONE granted) or opens the dialer as a fallback. */
    fun call(number: String): Boolean {
        val cleaned = number.trim()
        if (cleaned.isEmpty()) return false
        val uri = Uri.parse("tel:" + Uri.encode(cleaned))
        return try {
            context.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: SecurityException) {
            try {
                context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
