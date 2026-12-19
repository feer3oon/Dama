package com.dama.editor.ui

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.dama.editor.data.Adjustments

/**
 * Software approximation of the render pipeline's colour chain, used to show the
 * colour presets on a still frame in the editor preview.
 */
object ColorPreview {

    fun filterFor(adjustments: Adjustments): ColorFilter {
        val matrix = ColorMatrix()
        matrix.setToSaturation((1f + adjustments.saturation).coerceIn(0f, 2.5f))

        if (adjustments.hue != 0f) {
            val hue = ColorMatrix()
            hue.setToRotateBlue(adjustments.hue)
            matrix.timesAssign(hue)
        }

        if (adjustments.temperature != 0f) {
            val temp = ColorMatrix()
            temp.setToScale(
                1f + adjustments.temperature * 0.18f,
                1f + adjustments.temperature * 0.04f,
                1f - adjustments.temperature * 0.18f,
                1f
            )
            matrix.timesAssign(temp)
        }

        val gain = (1f + adjustments.brightness * 0.5f + adjustments.contrast * 0.5f).coerceIn(0.1f, 2.5f)
        val scale = ColorMatrix()
        scale.setToScale(gain, gain, gain, 1f)
        matrix.timesAssign(scale)

        return ColorFilter.colorMatrix(matrix)
    }
}
