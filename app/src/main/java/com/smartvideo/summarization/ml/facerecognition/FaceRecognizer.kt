package com.smartvideo.summarization.ml.facerecognition

import android.graphics.Bitmap
import android.graphics.Rect
import com.smartvideo.summarization.database.dao.PersonDao
import com.smartvideo.summarization.database.entity.PersonEntity
import com.smartvideo.summarization.ml.facedetection.DetectedFace
import com.smartvideo.summarization.ml.facedetection.FaceDetector
import com.smartvideo.summarization.utils.AppConstants
import com.smartvideo.summarization.utils.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level face recognition orchestrator.
 *
 *   detect -> align/crop -> embed -> cosine-similarity match -> best result.
 *
 * Output [FaceMatch] is null person if no record exceeds the recognition threshold.
 */
data class FaceMatch(
    val boundingBox: Rect,
    val person: PersonEntity?,
    val similarity: Float,
    val embedding: FloatArray,
    val faceBitmap: Bitmap
)

@Singleton
class FaceRecognizer @Inject constructor(
    private val detector: FaceDetector,
    private val embeddingGenerator: FaceEmbeddingGenerator,
    private val personDao: PersonDao
) {

    /**
     * Run the full recognition pipeline on [bitmap].
     * Returns one [FaceMatch] per detected face (possibly empty list).
     */
    suspend fun recognize(bitmap: Bitmap): List<FaceMatch> = withContext(Dispatchers.Default) {
        val detected = detector.detect(bitmap)
        if (detected.isEmpty()) return@withContext emptyList()

        val known = personDao.getAll()
        detected.mapNotNull { df -> match(df, bitmap, known) }
    }

    private fun match(df: DetectedFace, source: Bitmap, known: List<PersonEntity>): FaceMatch? {
        val cropped = cropAndAlign(source, df.boundingBox) ?: return null
        val embedding = embeddingGenerator.generate(cropped)

        var bestPerson: PersonEntity? = null
        var bestSim = -1f
        for (person in known) {
            if (person.embedding.size != AppConstants.FACE_EMBEDDING_DIM) continue
            val sim = cosineSimilarity(embedding, person.embedding)
            if (sim > bestSim) {
                bestSim = sim
                bestPerson = person
            }
        }
        val resolved = if (bestSim >= AppConstants.FACE_RECOGNITION_THRESHOLD) bestPerson else null
        return FaceMatch(df.boundingBox, resolved, bestSim, embedding, cropped)
    }

    /**
     * Simple alignment: crop, square-pad to bounding box centre, then return.
     * For higher accuracy you can plug eye-landmark based affine alignment here
     * using ML Kit's face landmarks (left/right eye, nose etc.).
     */
    private fun cropAndAlign(src: Bitmap, box: Rect): Bitmap? {
        val pad = (maxOf(box.width(), box.height()) * 0.15f).toInt()
        val padded = Rect(
            box.left - pad,
            box.top - pad,
            box.right + pad,
            box.bottom + pad
        )
        return BitmapUtils.safeCrop(src, padded)
    }

    companion object {
        /** Cosine similarity. Both inputs should already be L2-normalised for best results. */
        fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            if (a.size != b.size) return -1f
            var dot = 0f; var na = 0f; var nb = 0f
            for (i in a.indices) {
                dot += a[i] * b[i]
                na += a[i] * a[i]
                nb += b[i] * b[i]
            }
            val denom = (Math.sqrt(na.toDouble()) * Math.sqrt(nb.toDouble())).toFloat()
            return if (denom <= 0f) 0f else dot / denom
        }
    }
}
