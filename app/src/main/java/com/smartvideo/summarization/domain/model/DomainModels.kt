package com.smartvideo.summarization.domain.model

/** Source from which a frame originated. */
enum class FrameSource { GALLERY, CAMERA, MQTT }

/** Display-ready frame status item for the UI list. */
sealed class FrameItem {
    abstract val id: String
    abstract val thumbnailPath: String?

    data class Processing(
        override val id: String,
        override val thumbnailPath: String?
    ) : FrameItem()

    data class Captioned(
        override val id: String,
        override val thumbnailPath: String?,
        val caption: String
    ) : FrameItem()

    data class Skipped(
        override val id: String,
        override val thumbnailPath: String?,
        val reason: String
    ) : FrameItem()
}

/** Recognised person info (for face DB UI). */
data class Person(
    val id: Long,
    val name: String,
    val createdAt: Long
)

/** Unknown face prompt request emitted to UI. */
data class UnknownFacePrompt(
    val faceThumbnailPath: String,
    val embedding: FloatArray
)
