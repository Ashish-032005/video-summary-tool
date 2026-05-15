package com.smartvideo.summarization.data.repository

import android.content.Context
import com.smartvideo.summarization.database.dao.FrameDao
import com.smartvideo.summarization.database.entity.FrameEntity
import com.smartvideo.summarization.database.entity.FrameStatus
import com.smartvideo.summarization.utils.FileUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FrameRepository @Inject constructor(
    private val dao: FrameDao,
    @ApplicationContext private val context: Context
) {
    suspend fun saveFrameStub(imagePath: String): FrameEntity = withContext(Dispatchers.IO) {
        val entity = FrameEntity(
            imagePath = imagePath,
            processingStatus = FrameStatus.PENDING.name
        )
        val id = dao.insert(entity)
        entity.copy(id = id)
    }

    suspend fun markCaptioned(entity: FrameEntity, caption: String) = withContext(Dispatchers.IO) {
        entity.caption = caption
        entity.processingStatus = FrameStatus.DONE.name
        dao.update(entity)
        FileUtils.appendCaption(context, caption)
    }

    suspend fun markSkipped(entity: FrameEntity, reason: String) = withContext(Dispatchers.IO) {
        entity.processingStatus = FrameStatus.SKIPPED.name
        entity.skipReason = reason
        dao.update(entity)
    }

    suspend fun markFailed(entity: FrameEntity, reason: String) = withContext(Dispatchers.IO) {
        entity.processingStatus = FrameStatus.FAILED.name
        entity.skipReason = reason
        dao.update(entity)
    }

    suspend fun markProcessing(entity: FrameEntity) = withContext(Dispatchers.IO) {
        entity.processingStatus = FrameStatus.PROCESSING.name
        dao.update(entity)
    }

    fun readCaptions(): String = FileUtils.readAllCaptions(context)

    fun clearCaptions() = FileUtils.clearCaptions(context)
}
