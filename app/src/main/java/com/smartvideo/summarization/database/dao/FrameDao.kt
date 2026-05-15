package com.smartvideo.summarization.database.dao

import com.smartvideo.summarization.database.entity.FrameEntity
import io.objectbox.Box
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FrameDao @Inject constructor(
    private val box: Box<FrameEntity>
) {
    fun insert(frame: FrameEntity): Long = box.put(frame)
    fun update(frame: FrameEntity) { box.put(frame) }
    fun getAll(): List<FrameEntity> = box.all
    fun count(): Long = box.count()
    fun deleteAll() = box.removeAll()
}
