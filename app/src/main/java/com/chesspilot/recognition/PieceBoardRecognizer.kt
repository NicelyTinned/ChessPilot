package com.chesspilot.recognition

import android.content.Context
import android.graphics.Bitmap
import com.chesspilot.calibration.BoardOrientation

/** Classifies all 64 cells of an already rectified chessboard image. */
class PieceBoardRecognizer(context: Context) {
    private val appContext = context.applicationContext

    fun recognize(
        rectifiedBoard: Bitmap,
        orientation: BoardOrientation,
        confidenceThreshold: Float = DEFAULT_CONFIDENCE_THRESHOLD,
        squareInsetFraction: Float = DEFAULT_SQUARE_INSET_FRACTION,
    ): BoardRecognitionResult {
        require(rectifiedBoard.width == rectifiedBoard.height) { "The rectified board must be square." }
        require(rectifiedBoard.width % 8 == 0) { "The rectified board size must be divisible by 8." }
        require(confidenceThreshold in 0f..1f) { "Confidence threshold must be between 0 and 1." }
        require(squareInsetFraction in 0f..0.25f) { "Square inset must be between 0 and 25%." }

        val cellSize = rectifiedBoard.width / 8
        val inset = (cellSize * squareInsetFraction).toInt()
        require(cellSize - 2 * inset >= 32) { "Board image is too small for square classification." }

        val predictions = ArrayList<SquarePrediction>(64)
        PieceClassifier(appContext).use { classifier ->
            for (row in 0 until 8) {
                for (column in 0 until 8) {
                    val left = column * cellSize + inset
                    val top = row * cellSize + inset
                    val cropSize = cellSize - 2 * inset
                    val crop = Bitmap.createBitmap(rectifiedBoard, left, top, cropSize, cropSize)
                    try {
                        val prediction = classifier.classify(crop)
                        predictions += SquarePrediction(
                            row = row,
                            column = column,
                            square = BoardSquareCoordinates.squareName(row, column, orientation),
                            piece = prediction.piece,
                            confidence = prediction.confidence,
                        )
                    } finally {
                        crop.recycle()
                    }
                }
            }
        }
        return BoardPositionBuilder.build(predictions, confidenceThreshold)
    }

    companion object {
        const val DEFAULT_CONFIDENCE_THRESHOLD = 0.65f
        const val DEFAULT_SQUARE_INSET_FRACTION = 0.08f
    }
}
