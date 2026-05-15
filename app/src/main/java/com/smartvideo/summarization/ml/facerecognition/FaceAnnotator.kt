package com.smartvideo.summarization.ml.facerecognition

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Draws bounding boxes and recognised names onto a copy of the source bitmap.
 * Multiple faces are all rendered.
 */
@Singleton
class FaceAnnotator @Inject constructor() {

    fun annotate(source: Bitmap, matches: List<FaceMatch>): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        if (matches.isEmpty()) return out

        val canvas = Canvas(out)
        val strokeWidth = (out.width.coerceAtLeast(out.height) * 0.005f).coerceAtLeast(3f)
        val textSize = (out.width.coerceAtLeast(out.height) * 0.035f).coerceAtLeast(28f)

        val boxPaint = Paint().apply {
            color = Color.parseColor("#00E676")
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            isAntiAlias = true
        }
        val labelBgPaint = Paint().apply {
            color = Color.parseColor("#CC00C853")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.WHITE
            this.textSize = textSize
            isAntiAlias = true
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }

        for (m in matches) {
            canvas.drawRect(m.boundingBox, boxPaint)
            val label = m.person?.name?.takeIf { it.isNotBlank() } ?: "Unknown"
            val sim = String.format("%.2f", m.similarity)
            val text = "$label  $sim"

            val bounds = Rect()
            textPaint.getTextBounds(text, 0, text.length, bounds)
            val padding = (textSize * 0.25f).toInt()
            val labelLeft = m.boundingBox.left
            val labelBottom = m.boundingBox.top - padding
            val labelTop = labelBottom - bounds.height() - padding * 2
            val labelRight = labelLeft + bounds.width() + padding * 2

            canvas.drawRect(
                labelLeft.toFloat(),
                labelTop.coerceAtLeast(0).toFloat(),
                labelRight.toFloat(),
                labelBottom.coerceAtLeast(0).toFloat(),
                labelBgPaint
            )
            canvas.drawText(
                text,
                (labelLeft + padding).toFloat(),
                (labelBottom - padding).toFloat().coerceAtLeast(textSize),
                textPaint
            )
        }
        return out
    }
}
