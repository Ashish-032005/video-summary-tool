package com.smartvideo.summarization.data.repository

import com.smartvideo.summarization.database.dao.SummaryDao
import com.smartvideo.summarization.database.entity.SummaryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SummaryRepository @Inject constructor(
    private val dao: SummaryDao
) {
    suspend fun save(summary: String): SummaryEntity = withContext(Dispatchers.IO) {
        val entity = SummaryEntity(summary = summary)
        val id = dao.insert(entity)
        entity.copy(id = id)
    }

    suspend fun latest(): SummaryEntity? = withContext(Dispatchers.IO) { dao.latest() }
}
