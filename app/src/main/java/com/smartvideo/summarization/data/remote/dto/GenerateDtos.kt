package com.smartvideo.summarization.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Ollama-compatible request body for /api/generate.
 * - For VLM (LLaVA): include base64 image in [images].
 * - For LLM summary: omit [images].
 */
@Serializable
data class GenerateRequest(
    val model: String,
    val prompt: String,
    val stream: Boolean = false,
    val images: List<String>? = null,
    val options: GenerateOptions? = null
)

@Serializable
data class GenerateOptions(
    val temperature: Float? = null,
    val num_predict: Int? = null,
    val top_p: Float? = null
)

@Serializable
data class GenerateResponse(
    val model: String? = null,
    val created_at: String? = null,
    val response: String = "",
    val done: Boolean = false
)
