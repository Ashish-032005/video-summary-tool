package com.smartvideo.summarization.ml.facedetection

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Detected face wrapper with crop region and landmarks (optional).
 */
data class DetectedFace(
    val boundingBox: Rect,
    val mlKitFace: Face
)

/**
 * Face detection backed by ML Kit's on-device detector.
 * Fast mode is selected for live processing.
 */
@Singleton
class FaceDetector @Inject constructor() {

    private val detector: FaceDetector by lazy {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setMinFaceSize(0.1f)
            .enableTracking()
            .build()
        FaceDetection.getClient(opts)
    }

    /** Detect faces on a bitmap. */
    suspend fun detect(bitmap: Bitmap): List<DetectedFace> =
        suspendCancellableCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            detector.process(image)
                .addOnSuccessListener { faces ->
                    val mapped = faces.map { DetectedFace(it.boundingBox, it) }
                    cont.resume(mapped)
                }
                .addOnFailureListener { e -> cont.resumeWithException(e) }
        }

    fun close() { detector.close() }
}
