package com.smartvideo.summarization.database.entity

import io.objectbox.annotation.Entity
import io.objectbox.annotation.Id

/**
 * Registered person in the face database.
 * @property embedding 512-D FaceNet embedding (float[]).
 */
@Entity
data class PersonEntity(
    @Id var id: Long = 0,
    var name: String = "",
    var embedding: FloatArray = FloatArray(0),
    var createdAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PersonEntity) return false
        return id == other.id
    }
    override fun hashCode(): Int = id.hashCode()
}
