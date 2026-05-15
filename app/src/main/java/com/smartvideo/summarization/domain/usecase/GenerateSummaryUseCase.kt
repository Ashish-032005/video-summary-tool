package com.smartvideo.summarization.domain.usecase

import com.smartvideo.summarization.data.mqtt.MqttManager
import com.smartvideo.summarization.data.repository.FrameRepository
import com.smartvideo.summarization.data.repository.SummaryRepository
import com.smartvideo.summarization.utils.retryWithBackoff
import com.smartvideo.summarization.vlm.VlmService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GenerateSummaryUseCase @Inject constructor(
    private val vlmService: VlmService,
    private val frameRepository: FrameRepository,
    private val summaryRepository: SummaryRepository,
    private val mqttManager: MqttManager
) {

    /**
     * 1. Read concatenated captions from captions.txt.
     * 2. Send to LLM and get 4–5 bullet summary.
     * 3. Persist + publish to MQTT.
     */
    suspend operator fun invoke(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val captions = frameRepository.readCaptions().trim()
            if (captions.isEmpty()) error("No captions available yet")

            val summary = retryWithBackoff(
                times = 3,
                initialDelayMs = 1500,
                shouldRetry = { it !is kotlin.coroutines.cancellation.CancellationException }
            ) {
                vlmService.generateSummary(captions)
            }.ifBlank { error("Empty summary returned from LLM") }

            summaryRepository.save(summary)
            val published = mqttManager.publishSummary(summary)
            Timber.i("Summary published to MQTT: $published")
            summary
        }
    }
}
