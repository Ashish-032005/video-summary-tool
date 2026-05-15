package com.smartvideo.summarization.domain.usecase

import android.content.Context
import com.smartvideo.summarization.data.repository.FrameRepository
import com.smartvideo.summarization.data.repository.PersonRepository
import com.smartvideo.summarization.ml.facerecognition.FaceAnnotator
import com.smartvideo.summarization.ml.facerecognition.FaceRecognizer
import com.smartvideo.summarization.ml.framefilter.FrameFilter
import com.smartvideo.summarization.utils.BitmapUtils
import com.smartvideo.summarization.utils.FileUtils
import com.smartvideo.summarization.vlm.VlmService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Core single-frame pipeline. Does NOT include timeout/retry/skipped UI logic —
 * those live in [ProcessFrameQueueUseCase], which composes this use case.
 *
 * Steps:
 *  1. Optional frame-difference filter (for camera).
 *  2. Face detection + recognition (cosine-sim match).
 *  3. Annotate with bounding boxes & names.
 *  4. Run VLM to generate a caption.
 *  5. Persist (thumbnail file + frame entity + caption log).
 *  6. Return [PipelineResult] (with any unknown faces surfaced for UI prompt).
 */
@Singleton
class ProcessFrameUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val frameFilter: FrameFilter,
    private val faceRecognizer: FaceRecognizer,
    private val faceAnnotator: FaceAnnotator,
    private val vlmService: VlmService,
    private val frameRepository: FrameRepository,
    private val personRepository: PersonRepository
) {

    /**
     * Run the pipeline. Throws on hard failure; callers wrap with timeout / retry.
     */
    suspend fun run(job: FrameJob): PipelineResult = withContext(Dispatchers.Default) {
        try {
            // 1. Optional frame-difference filter (camera only).
            if (!job.skipDifferenceFilter && !frameFilter.shouldKeep(job.bitmap)) {
                Timber.d("Frame ${job.id} skipped by difference filter")
                val thumb = persistThumb(job.bitmap, "skipped")
                return@withContext PipelineResult.Skipped(
                    jobId = job.id,
                    thumbnailPath = thumb?.absolutePath,
                    reason = "Visually similar to previous frame"
                )
            }

            // 2. Face recognition.
            val matches = try {
                faceRecognizer.recognize(job.bitmap)
            } catch (t: Throwable) {
                Timber.e(t, "Face recognition error")
                emptyList()
            }

            // 3. Annotate.
            val annotated = if (matches.isNotEmpty()) {
                faceAnnotator.annotate(job.bitmap, matches)
            } else job.bitmap

            // Persist annotated thumb.
            val thumbFile = persistThumb(annotated, "frame")
                ?: throw IllegalStateException("Failed to save thumbnail")

            // 4. Run VLM → caption.
            val knownNames = matches.mapNotNull { it.person?.name }.distinct()
            val caption = vlmService.generateCaption(annotated, knownNames)
                .ifBlank { "(no caption returned)" }

            // 5. Surface unknown faces.
            val unknowns = matches.filter { it.person == null }.mapNotNull { fm ->
                val faceFile = persistThumb(fm.faceBitmap, "face") ?: return@mapNotNull null
                UnknownFaceInfo(faceFile.absolutePath, fm.embedding)
            }

            // 6. Record into ObjectBox + captions.txt
            val saved = frameRepository.saveFrameStub(thumbFile.absolutePath)
            frameRepository.markCaptioned(saved, caption)

            PipelineResult.Captioned(
                jobId = job.id,
                thumbnailPath = thumbFile.absolutePath,
                caption = caption,
                unknownFaces = unknowns
            )
        } catch (t: Throwable) {
            Timber.e(t, "Pipeline error for ${job.id}")
            throw t
        }
    }

    private fun persistThumb(bitmap: android.graphics.Bitmap, prefix: String) =
        FileUtils.saveFrame(context, BitmapUtils.resizeMaxSide(bitmap, 1280), prefix)
}
