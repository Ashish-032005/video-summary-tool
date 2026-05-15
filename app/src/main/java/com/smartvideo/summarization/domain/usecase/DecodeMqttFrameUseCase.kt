package com.smartvideo.summarization.domain.usecase

import android.graphics.Bitmap
import com.smartvideo.summarization.utils.Base64Utils
import com.smartvideo.summarization.utils.BitmapUtils
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decodes an MQTT frame payload. Payloads may be:
 *   - raw image bytes (JPEG / PNG)
 *   - base64-encoded image bytes (ASCII)
 *   - JSON-wrapped base64 (best-effort handled by stripping data-uri prefixes)
 *
 * Returns null on any decode failure.
 */
@Singleton
class DecodeMqttFrameUseCase @Inject constructor() {

    fun decode(payload: ByteArray): Bitmap? {
        // 1. Try raw decode.
        BitmapUtils.decodeSafely(payload)?.let { return it }

        // 2. If it looks like ASCII / base64, try decoding.
        if (Base64Utils.looksLikeBase64(payload)) {
            val asString = try { payload.toString(Charsets.US_ASCII) } catch (_: Throwable) { null }
            if (asString != null) {
                Base64Utils.decodeOrNull(asString)?.let { decoded ->
                    BitmapUtils.decodeSafely(decoded)?.let { return it }
                }
            }
        }
        Timber.w("Failed to decode MQTT frame payload of ${payload.size} bytes")
        return null
    }
}
