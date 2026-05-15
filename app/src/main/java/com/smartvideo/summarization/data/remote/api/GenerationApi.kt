package com.smartvideo.summarization.data.remote.api

import com.smartvideo.summarization.data.remote.dto.GenerateRequest
import com.smartvideo.summarization.data.remote.dto.GenerateResponse
import com.smartvideo.summarization.utils.AppConstants
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Retrofit interface to the Ollama (or compatible) server at
 * [AppConstants.VLM_BASE_URL].
 *
 * Both VLM captioning and LLM summarization use the same endpoint;
 * the model and (optional) base64 images differ.
 */
interface GenerationApi {

    @POST(AppConstants.VLM_ENDPOINT_GENERATE)
    suspend fun generate(@Body req: GenerateRequest): GenerateResponse
}
