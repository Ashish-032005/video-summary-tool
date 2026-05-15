package com.smartvideo.summarization.database.entity

import io.objectbox.annotation.Entity
import io.objectbox.annotation.Id

/** Processing state for a frame. */
enum class FrameStatus { PENDING, PROCESSING, DONE, SKIPPED, FAILED }

@Entity
data class FrameEntity(
    @Id var id: Long = 0,
    var imagePath: String = "",
    var caption: String = "",
    /** Stored as enum name string to keep ObjectBox simple. */
    var processingStatus: String = FrameStatus.PENDING.name,
    var skipReason: String = "",
    var timestamp: Long = System.currentTimeMillis()
)
