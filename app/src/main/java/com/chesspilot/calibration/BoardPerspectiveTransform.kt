package com.chesspilot.calibration

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint

/** Uses Android's native 3x3 projective Matrix to rectify a calibrated board. */
object BoardPerspectiveTransform {
    /** Returns a clean, perspective-corrected square board without UI grid lines. */
    fun rectifyBoard(
        source: Bitmap,
        corners: BoardCorners,
        outputSize: Int = 768,
    ): Bitmap {
        require(corners.isValid()) { "The four board corners do not form a valid quadrilateral." }
        require(outputSize >= 256 && outputSize % 8 == 0) {
            "The output size must be at least 256 pixels and divisible by 8."
        }

        val points = corners.asList()
        val sourcePoints = floatArrayOf(
            points[0].x * source.width, points[0].y * source.height,
            points[1].x * source.width, points[1].y * source.height,
            points[2].x * source.width, points[2].y * source.height,
            points[3].x * source.width, points[3].y * source.height,
        )
        val destinationPoints = floatArrayOf(
            0f, 0f,
            outputSize.toFloat(), 0f,
            outputSize.toFloat(), outputSize.toFloat(),
            0f, outputSize.toFloat(),
        )
        val transform = Matrix()
        check(transform.setPolyToPoly(sourcePoints, 0, destinationPoints, 0, 4)) {
            "Could not calculate the board perspective transform. Adjust the corner handles."
        }

        return Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888).also { result ->
            Canvas(result).apply {
                drawColor(Color.rgb(28, 31, 29))
                drawBitmap(
                    source,
                    transform,
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
            }
        }
    }

    /** Returns the rectified board with a visual 8×8 grid for calibration preview. */
    fun rectifyWithGrid(
        source: Bitmap,
        corners: BoardCorners,
        outputSize: Int = 768,
    ): Bitmap {
        val result = rectifyBoard(source, corners, outputSize)
        val canvas = Canvas(result)
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 30, 41, 36)
            strokeWidth = (outputSize / 384f).coerceAtLeast(1.5f)
            style = Paint.Style.STROKE
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = (outputSize / 192f).coerceAtLeast(2.5f)
            style = Paint.Style.STROKE
        }
        for (line in 1..7) {
            val position = outputSize * line / 8f
            canvas.drawLine(position, 0f, position, outputSize.toFloat(), gridPaint)
            canvas.drawLine(0f, position, outputSize.toFloat(), position, gridPaint)
        }
        canvas.drawRect(0f, 0f, outputSize.toFloat(), outputSize.toFloat(), borderPaint)
        return result
    }
}
