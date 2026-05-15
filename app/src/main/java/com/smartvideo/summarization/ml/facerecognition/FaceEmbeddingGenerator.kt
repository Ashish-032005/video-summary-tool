package com.smartvideo.summarization.ml.facerecognition

import android.content.Context
import android.graphics.Bitmap
import com.smartvideo.summarization.utils.AppConstants
import dagger.hilt.android.qualifiers.ApplicationContext
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.common.ops.NormalizeOp
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import timber.log.Timber
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * Generates a 512-D face embedding from an aligned/cropped face bitmap.
 *
 * Assumptions:
 *  - The shipped TFLite model file [AppConstants.FACE_MODEL_FILE] takes a
 *    [AppConstants.FACE_INPUT_SIZE]x[AppConstants.FACE_INPUT_SIZE] RGB image
 *    and outputs a [AppConstants.FACE_EMBEDDING_DIM]-D float vector.
 *  - Embeddings are L2-normalised so we can use cosine similarity safely.
 */
@Singleton
class FaceEmbeddingGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val interpreter: Interpreter by lazy {
        val opts = Interpreter.Options().apply { setNumThreads(4) }
        val model = FileUtil.loadMappedFile(context, AppConstants.FACE_MODEL_FILE)
        Interpreter(model, opts)
    }

    private val imageProcessor = ImageProcessor.Builder()
        .add(ResizeOp(AppConstants.FACE_INPUT_SIZE, AppConstants.FACE_INPUT_SIZE,
            ResizeOp.ResizeMethod.BILINEAR))
        // FaceNet typically wants (pixel - 127.5) / 128
        .add(NormalizeOp(127.5f, 128f))
        .build()

    /** Generate L2-normalised embedding for the given (already cropped) face. */
    fun generate(face: Bitmap): FloatArray {
        return try {
            val tensorImage = TensorImage(org.tensorflow.lite.DataType.FLOAT32).apply { load(face) }
            val processed = imageProcessor.process(tensorImage)
            val output = Array(1) { FloatArray(AppConstants.FACE_EMBEDDING_DIM) }
            interpreter.run(processed.buffer.asFloatBuffer().toByteBuffer(), output)
            l2Normalize(output[0])
        } catch (t: Throwable) {
            Timber.e(t, "Embedding generation failed")
            FloatArray(AppConstants.FACE_EMBEDDING_DIM)
        }
    }

    private fun java.nio.FloatBuffer.toByteBuffer(): ByteBuffer {
        val bb = ByteBuffer.allocateDirect(remaining() * 4).order(java.nio.ByteOrder.nativeOrder())
        while (hasRemaining()) bb.putFloat(get())
        bb.rewind()
        return bb
    }

    private fun l2Normalize(v: FloatArray): FloatArray {
        var sum = 0f
        for (x in v) sum += x * x
        val n = sqrt(sum.toDouble()).toFloat().coerceAtLeast(1e-8f)
        return FloatArray(v.size) { v[it] / n }
    }

    fun close() { interpreter.close() }
}
