package com.rout.navi.screen.viewer.image.edit

import androidx.compose.ui.geometry.Rect
import kotlin.math.min

/** Perhitungan daerah gambar di dalam kanvas saat ditampilkan pas (fit). */
object ImageFit {

    /**
     * Daerah yang ditempati gambar bila dimuat dengan skala pas di tengah
     * kanvas berukuran [canvasWidth] x [canvasHeight].
     */
    fun rect(canvasWidth: Float, canvasHeight: Float, imageWidth: Int, imageHeight: Int): Rect {
        if (canvasWidth <= 0f || canvasHeight <= 0f || imageWidth <= 0 || imageHeight <= 0) {
            return Rect(0f, 0f, canvasWidth.coerceAtLeast(0f), canvasHeight.coerceAtLeast(0f))
        }
        val scale = min(canvasWidth / imageWidth, canvasHeight / imageHeight)
        val width = imageWidth * scale
        val height = imageHeight * scale
        val left = (canvasWidth - width) / 2f
        val top = (canvasHeight - height) / 2f
        return Rect(left, top, left + width, top + height)
    }
}
