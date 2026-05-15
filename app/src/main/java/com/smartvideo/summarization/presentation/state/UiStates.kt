package com.smartvideo.summarization.presentation.state

import com.smartvideo.summarization.data.mqtt.MqttStatus
import com.smartvideo.summarization.domain.model.FrameItem
import com.smartvideo.summarization.domain.model.Person
import com.smartvideo.summarization.domain.usecase.UnknownFaceInfo

/** Top-level UI state for the home screen. */
data class HomeUiState(
    val mqttStatus: MqttStatus = MqttStatus.DISCONNECTED,
    val totalReceived: Int = 0,
    val totalProcessed: Int = 0,
    val frames: List<FrameItem> = emptyList(),
    val skipped: List<FrameItem.Skipped> = emptyList(),
    val summary: String? = null,
    val isGeneratingSummary: Boolean = false,
    val errorMessage: String? = null
)

/** UI state for the face DB screen. */
data class FaceDbUiState(
    val people: List<Person> = emptyList()
)

/** One-shot UI events. */
sealed class UiEvent {
    data class UnknownFace(val info: UnknownFaceInfo) : UiEvent()
    data class Timeout(val jobId: String) : UiEvent()
    data class Toast(val text: String) : UiEvent()
}
