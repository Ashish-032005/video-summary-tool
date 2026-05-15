package com.smartvideo.summarization.database.entity

import io.objectbox.annotation.Entity
import io.objectbox.annotation.Id

@Entity
data class SummaryEntity(
    @Id var id: Long = 0,
    var summary: String = "",
    var createdAt: Long = System.currentTimeMillis()
)
