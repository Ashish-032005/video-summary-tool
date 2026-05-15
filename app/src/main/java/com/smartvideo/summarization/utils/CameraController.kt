package com.smartvideo.summarization.utils

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import timber.log.Timber
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Encapsulates a CameraX preview + frame analyzer pipeline.
 *
 * Use:
 *   val controller = CameraController()
 *   controller.start(context, lifecycleOwner, previewView) { bitmap -> ... }
 *   ...
 *   controller.stop()
 */
class CameraController {

    private var executor: ExecutorService? = null
    @Volatile private var running = false

    fun start(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onFrame: (android.graphics.Bitmap) -> Unit
    ) {
        if (running) return
        running = true
        executor = Executors.newSingleThreadExecutor()

        val providerFuture: ListenableFuture<ProcessCameraProvider> =
            ProcessCameraProvider.getInstance(context)

        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val analyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(executor!!) { proxy: ImageProxy ->
                            try {
                                val bmp = BitmapUtils.imageProxyToBitmap(proxy)
                                if (bmp != null) onFrame(bmp)
                            } catch (t: Throwable) {
                                Timber.e(t, "Frame analyze error")
                            } finally {
                                proxy.close()
                            }
                        }
                    }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analyzer
                )
            } catch (t: Throwable) {
                Timber.e(t, "Camera bind error")
                running = false
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun stop() {
        running = false
        executor?.shutdown()
        executor = null
    }
}
