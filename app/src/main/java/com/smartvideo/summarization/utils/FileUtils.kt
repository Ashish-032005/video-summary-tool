package com.smartvideo.summarization.utils

import android.content.Context
import android.graphics.Bitmap
import timber.log.Timber
import java.io.File

/**
 * File-system helpers for caption logs and frame thumbnails.
 * All files live inside app-private storage.
 */
object FileUtils {

    /** Get (and create) the frames directory. */
    fun framesDir(context: Context): File {
        val dir = File(context.filesDir, AppConstants.FRAMES_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Allocate a new frame file path. */
    fun newFrameFile(context: Context, prefix: String = "frame"): File {
        return File(framesDir(context), "${prefix}_${System.currentTimeMillis()}.jpg")
    }

    /** Persist bitmap to disk. */
    fun saveFrame(context: Context, bitmap: Bitmap, prefix: String = "frame"): File? {
        val out = newFrameFile(context, prefix)
        return BitmapUtils.saveJpeg(bitmap, out)
    }

    /** Caption log file (app-private). */
    fun captionsFile(context: Context): File =
        File(context.filesDir, AppConstants.CAPTIONS_FILE)

    /** Append a single caption line. */
    @Synchronized
    fun appendCaption(context: Context, caption: String) {
        try {
            val f = captionsFile(context)
            f.appendText("${caption.trim()}\n")
        } catch (t: Throwable) {
            Timber.e(t, "Failed to append caption")
        }
    }

    /** Read all captions joined by newlines. */
    @Synchronized
    fun readAllCaptions(context: Context): String {
        val f = captionsFile(context)
        return if (f.exists()) f.readText() else ""
    }

    /** Wipe captions log. */
    @Synchronized
    fun clearCaptions(context: Context) {
        try { captionsFile(context).delete() } catch (_: Throwable) { }
    }
}
