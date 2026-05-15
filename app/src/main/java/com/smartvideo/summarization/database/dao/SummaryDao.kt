package com.smartvideo.summarization.database.dao

import com.smartvideo.summarization.database.entity.SummaryEntity
import io.objectbox.Box
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SummaryDao @Inject constructor(
    private val box: Box<SummaryEntity>
) {
    fun insert(summary: SummaryEntity): Long = box.put(summary)
    fun getAll(): List<SummaryEntity> = box.all
    fun latest(): SummaryEntity? = box.all.maxByOrNull { it.createdAt }
    fun deleteAll() = box.removeAll()
}
