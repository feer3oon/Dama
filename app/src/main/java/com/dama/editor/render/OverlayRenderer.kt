package com.dama.editor.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.dama.editor.data.Clip
import com.dama.editor.data.Overlay
import com.dama.editor.data.OverlayType

/**
 * Bakes the clip's text and sticker layers into one full-frame ARGB bitmap that the
 * renderer draws on top of the video. Everything is drawn with the platform Canvas,
 * so no font downloads or network access are needed.
 */
object OverlayRenderer {

    fun render(clip: Clip, width: Int, height: Int): Bitmap? {
        if (clip.overlays.isEmpty() || width <= 0 || height <= 0) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = width / 1080f
        clip.overlays.forEach { overlay ->
            drawOverlay(canvas, overlay, width.toFloat(), height.toFloat(), scale)
        }
        return bitmap
    }

    private fun drawOverlay(canvas: Canvas, overlay: Overlay, w: Float, h: Float, frameScale: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overlay.colorArgb
            textSize = overlay.fontSize * frameScale * overlay.scale
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(
                Typeface.DEFAULT,
                when {
                    overlay.bold && overlay.italic -> Typeface.BOLD_ITALIC
                    overlay.bold -> Typeface.BOLD
                    overlay.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
            )
            if (overlay.shadow) {
                setShadowLayer(8f * frameScale, 0f, 3f * frameScale, 0x99000000.toInt())
            }
        }
        val text = overlay.text
        if (text.isEmpty()) return

        canvas.save()
        canvas.translate(overlay.x * w, overlay.y * h)
        canvas.rotate(overlay.rotation)

        if (overlay.backgroundArgb != 0) {
            val metrics = paint.fontMetrics
            val textWidth = paint.measureText(text)
            val padX = 18f * frameScale
            val padY = 12f * frameScale
            val rect = RectF(
                -textWidth / 2f - padX,
                metrics.ascent - padY,
                textWidth / 2f + padX,
                metrics.descent + padY
            )
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = overlay.backgroundArgb }
            canvas.drawRoundRect(rect, 16f * frameScale, 16f * frameScale, bg)
        }

        // Vertically centre the text on the anchor point.
        val metrics = paint.fontMetrics
        val baseline = -(metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, 0f, baseline, paint)
        canvas.restore()

        if (overlay.type == OverlayType.STICKER) {
            // stickers are emoji glyphs, nothing extra to draw
        }
    }
}
