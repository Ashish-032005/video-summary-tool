package com.smartvideo.summarization.utils

import android.util.Base64

object Base64Utils {

    /** Try to decode a base64 string. Returns null if not valid base64. */
    fun decodeOrNull(raw: String): ByteArray? = try {
        val trimmed = raw.trim().substringAfter(",", raw) // strip data-uri prefix
        Base64.decode(trimmed, Base64.DEFAULT)
    } catch (_: Throwable) { null }

    fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    /** Heuristic: looks like a base64 ascii payload? */
    fun looksLikeBase64(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val sample = bytes.take(64)
        return sample.all {
            val c = it.toInt() and 0xFF
            (c in 0x20..0x7E) // printable ASCII range
        }
    }
}
