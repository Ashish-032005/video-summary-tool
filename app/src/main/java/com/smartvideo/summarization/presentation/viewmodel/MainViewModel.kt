package com.smartvideo.summarization.presentation.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartvideo.summarization.data.mqtt.MqttManager
import com.smartvideo.summarization.data.repository.FrameRepository
import com.smartvideo.summarization.data.repository.PersonRepository
import com.smartvideo.summarization.domain.model.FrameItem
import com.smartvideo.summarization.domain.model.FrameSource
import com.smartvideo.summarization.domain.usecase.DecodeMqttFrameUseCase
import com.smartvideo.summarization.domain.usecase.FrameJob
import com.smartvideo.summarization.domain.usecase.FrameQueueManager
import com.smartvideo.summarization.domain.usecase.GenerateSummaryUseCase
import com.smartvideo.summarization.domain.usecase.PipelineResult
import com.smartvideo.summarization.domain.usecase.RegisterPersonUseCase
import com.smartvideo.summarization.domain.usecase.TimeoutDecision
import com.smartvideo.summarization.domain.usecase.UnknownFaceInfo
import com.smartvideo.summarization.presentation.state.FaceDbUiState
import com.smartvideo.summarization.presentation.state.HomeUiState
import com.smartvideo.summarization.presentation.state.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

/**
 * Single ViewModel for the home screen + face-db dialog logic.
 * Composes:
 *   - MQTT subscription   → DecodeMqttFrameUseCase → FrameQueueManager
 *   - Gallery / camera    → FrameQueueManager
 *   - Queue results       → UI list updates
 *   - Timeout prompts     → UI dialog
 *   - Unknown faces       → UI dialog → RegisterPersonUseCase
 *   - Summary generation  → GenerateSummaryUseCase → MQTT publish
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mqttManager: MqttManager,
    private val decodeMqttFrame: DecodeMqttFrameUseCase,
    private val queue: FrameQueueManager,
    private val personRepository: PersonRepository,
    private val registerPerson: RegisterPersonUseCase,
    private val generateSummary: GenerateSummaryUseCase,
    private val frameRepository: FrameRepository
) : ViewModel() {

    private val _home = MutableStateFlow(HomeUiState())
    val home: StateFlow<HomeUiState> = _home.asStateFlow()

    private val _faceDb = MutableStateFlow(FaceDbUiState())
    val faceDb: StateFlow<FaceDbUiState> = _faceDb.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events get() = _events.receiveAsFlow()

    init {
        observeMqttStatus()
        observeMqttMessages()
        observeQueueCounters()
        observeQueueResults()
        observeTimeoutPrompts()
        observePeople()

        // Auto-connect MQTT on start.
        mqttManager.connect()
    }

    // ─── Observers ──────────────────────────────────────────────────────────

    private fun observeMqttStatus() = viewModelScope.launch {
        mqttManager.status.collect { status ->
            _home.update { it.copy(mqttStatus = status) }
        }
    }

    private fun observeMqttMessages() = viewModelScope.launch(Dispatchers.Default) {
        mqttManager.incoming.collect { msg ->
            val bitmap = decodeMqttFrame.decode(msg.payload)
            if (bitmap != null) {
                queue.enqueue(
                    FrameJob(
                        id = UUID.randomUUID().toString(),
                        bitmap = bitmap,
                        source = FrameSource.MQTT,
                        // MQTT frames are typically curated upstream — don't dedup.
                        skipDifferenceFilter = true
                    )
                )
            } else {
                Timber.w("Could not decode MQTT frame from topic=${msg.topic}")
            }
        }
    }

    private fun observeQueueCounters() {
        viewModelScope.launch {
            queue.received.collect { v -> _home.update { it.copy(totalReceived = v) } }
        }
        viewModelScope.launch {
            queue.processed.collect { v -> _home.update { it.copy(totalProcessed = v) } }
        }
    }

    private fun observeQueueResults() = viewModelScope.launch {
        queue.results.collect { result ->
            when (result) {
                is PipelineResult.Captioned -> {
                    _home.update {
                        it.copy(
                            frames = it.frames + FrameItem.Captioned(
                                id = result.jobId,
                                thumbnailPath = result.thumbnailPath,
                                caption = result.caption
                            )
                        )
                    }
                    result.unknownFaces.forEach { uf ->
                        _events.send(UiEvent.UnknownFace(uf))
                    }
                }
                is PipelineResult.Skipped -> {
                    val item = FrameItem.Skipped(
                        id = result.jobId,
                        thumbnailPath = result.thumbnailPath,
                        reason = result.reason
                    )
                    _home.update { it.copy(skipped = it.skipped + item) }
                }
                is PipelineResult.Failed -> {
                    _home.update {
                        it.copy(skipped = it.skipped + FrameItem.Skipped(
                            id = result.jobId,
                            thumbnailPath = null,
                            reason = "Failed: ${result.reason}"
                        ))
                    }
                }
            }
        }
    }

    private fun observeTimeoutPrompts() = viewModelScope.launch {
        queue.timeoutPrompts.collect { prompt ->
            _events.send(UiEvent.Timeout(prompt.jobId))
        }
    }

    private fun observePeople() = viewModelScope.launch {
        personRepository.people.collect { list ->
            _faceDb.update { it.copy(people = list) }
        }
    }

    // ─── User actions ───────────────────────────────────────────────────────

    /** Called when the user picks an image from gallery. */
    fun onImagePicked(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: return@launch
            // For gallery uploads — show ONE frame as Processing immediately.
            val id = UUID.randomUUID().toString()
            _home.update {
                it.copy(frames = it.frames + FrameItem.Processing(id = id, thumbnailPath = null))
            }
            queue.enqueue(
                FrameJob(
                    id = id,
                    bitmap = bitmap,
                    source = FrameSource.GALLERY,
                    skipDifferenceFilter = true
                )
            )
        } catch (t: Throwable) {
            Timber.e(t, "onImagePicked error")
            _events.send(UiEvent.Toast("Failed to load image"))
        }
    }

    /** Called by CameraController's analyzer callback for each preview frame. */
    fun onCameraFrame(bitmap: Bitmap) {
        // Difference filter applied inside pipeline.
        queue.enqueue(
            FrameJob(
                id = UUID.randomUUID().toString(),
                bitmap = bitmap,
                source = FrameSource.CAMERA,
                skipDifferenceFilter = false
            )
        )
    }

    fun onRegisterUnknownFace(name: String, embedding: FloatArray) =
        viewModelScope.launch {
            val result = registerPerson(name, embedding)
            if (result.isSuccess) {
                _events.send(UiEvent.Toast("Registered $name"))
            } else {
                _events.send(UiEvent.Toast("Could not register: ${result.exceptionOrNull()?.message}"))
            }
        }

    fun onDeletePerson(id: Long) = viewModelScope.launch {
        personRepository.delete(id)
    }

    fun onTimeoutDecision(jobId: String, decision: TimeoutDecision) {
        queue.submitTimeoutDecision(jobId, decision)
    }

    fun onGenerateDailySummary() = viewModelScope.launch {
        _home.update { it.copy(isGeneratingSummary = true, errorMessage = null) }
        val result = withContext(Dispatchers.IO) { generateSummary() }
        if (result.isSuccess) {
            _home.update {
                it.copy(summary = result.getOrNull(), isGeneratingSummary = false)
            }
        } else {
            _home.update {
                it.copy(
                    isGeneratingSummary = false,
                    errorMessage = result.exceptionOrNull()?.message ?: "Failed to generate summary"
                )
            }
        }
    }

    fun reconnectMqtt() { mqttManager.connect() }

    override fun onCleared() {
        super.onCleared()
        // Queue manager and MQTT are app-scoped singletons; we don't close them here.
    }
}
