package com.smartvideo.summarization.vlm

import android.graphics.Bitmap
import com.smartvideo.summarization.data.remote.api.GenerationApi
import com.smartvideo.summarization.data.remote.dto.GenerateOptions
import com.smartvideo.summarization.data.remote.dto.GenerateRequest
import com.smartvideo.summarization.utils.AppConstants
import com.smartvideo.summarization.utils.Base64Utils
import com.smartvideo.summarization.utils.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level wrapper for the VLM/LLM endpoints.
 *
 *  - [generateCaption] : takes an annotated image and returns a 1-line scene caption.
 *  - [generateSummary] : takes concatenated captions and returns a 4-5 bullet summary.
 */
@Singleton
class VlmService @Inject constructor(
    private val api: GenerationApi
) {

    /** Generate a short scene caption for the given annotated bitmap. */
    suspend fun generateCaption(annotated: Bitmap, knownNames: List<String> = emptyList()): String =
        withContext(Dispatchers.IO) {
            val resized = BitmapUtils.resizeMaxSide(annotated, 640)
            val jpeg = BitmapUtils.encodeJpeg(resized, 85)
            val base64 = Base64Utils.encode(jpeg)
            val namesHint = if (knownNames.isEmpty()) "" else
                " The following people may appear: ${knownNames.joinToString(", ")}."
            val req = GenerateRequest(
                model = AppConstants.VLM_MODEL_NAME,
                prompt = buildString {
                    append("Describe what is happening in this image in ONE concise sentence ")
                    append("focusing on people and their actions.")
                    append(namesHint)
                },
                stream = false,
                images = listOf(base64),
                options = GenerateOptions(temperature = 0.2f, num_predict = 80)
            )
            api.generate(req).response.trim()
        }

    /** Generate a 4-5 bullet daily summary from the concatenated captions. */
    suspend fun generateSummary(captionsText: String): String = withContext(Dispatchers.IO) {
        val prompt = buildString {
            appendLine("You are a daily activity summarizer.")
            appendLine("Below are scene captions captured throughout the day, one per line.")
            appendLine("Summarize the day in exactly 4 to 5 short bullet points.")
            appendLine("Each bullet should start with '- ' and describe a distinct activity or observation.")
            appendLine("Do NOT add an introduction or conclusion — output only the bullets.")
            appendLine()
            appendLine("Captions:")
            appendLine(captionsText)
        }
        val req = GenerateRequest(
            model = AppConstants.LLM_MODEL_NAME,
            prompt = prompt,
            stream = false,
            options = GenerateOptions(temperature = 0.3f, num_predict = 300)
        )
        api.generate(req).response.trim()
    }
}
