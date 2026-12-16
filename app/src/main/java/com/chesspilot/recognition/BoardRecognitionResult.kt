package com.chesspilot.recognition

import com.chesspilot.calibration.BoardOrientation

/** One classified board square. row/column refer to the rectified image, top-left first. */
data class SquarePrediction(
    val row: Int,
    val column: Int,
    val square: String,
    val piece: PieceClass,
    val confidence: Float,
    val manuallyCorrected: Boolean = false,
) {
    init {
        require(row in 0..7)
        require(column in 0..7)
        require(square.matches(Regex("[a-h][1-8]")))
        require(confidence in 0f..1f)
    }
}

data class BoardRecognitionResult(
    val squares: List<SquarePrediction>,
    val placementFen: String,
    val warnings: List<String>,
    val confidenceThreshold: Float,
) {
    val lowConfidenceSquares: List<SquarePrediction>
        get() = squares.filter { !it.manuallyCorrected && it.confidence < confidenceThreshold }
}

/** Converts image grid coordinates to algebraic coordinates for the selected board orientation. */
object BoardSquareCoordinates {
    fun squareName(row: Int, column: Int, orientation: BoardOrientation): String {
        require(row in 0..7 && column in 0..7)
        return when (orientation) {
            BoardOrientation.WHITE_AT_BOTTOM -> "${'a' + column}${8 - row}"
            BoardOrientation.BLACK_AT_BOTTOM -> "${'h' - column}${row + 1}"
        }
    }
}

/** Builds only the piece-placement portion of FEN; turn/castling/en-passant state is not inferred. */
object BoardPositionBuilder {
    fun build(
        squares: List<SquarePrediction>,
        confidenceThreshold: Float = 0.65f,
    ): BoardRecognitionResult {
        require(squares.size == 64) { "A complete board requires exactly 64 classified squares." }
        require(confidenceThreshold in 0f..1f)
        require(squares.map { it.square }.toSet().size == 64) { "Every chess square must appear exactly once." }

        val bySquare = squares.associateBy { it.square }
        val rows = (8 downTo 1).map { rank ->
            buildString {
                var emptyCount = 0
                for (file in 'a'..'h') {
                    val prediction = bySquare["$file$rank"]
                        ?: error("Missing chess square $file$rank")
                    val symbol = prediction.piece.fenSymbol
                    if (symbol == null) {
                        emptyCount++
                    } else {
                        if (emptyCount > 0) append(emptyCount)
                        emptyCount = 0
                        append(symbol)
                    }
                }
                if (emptyCount > 0) append(emptyCount)
            }
        }
        val placement = rows.joinToString("/")

        val pieces = squares.map { it.piece }
        val whiteKings = pieces.count { it == PieceClass.WHITE_KING }
        val blackKings = pieces.count { it == PieceClass.BLACK_KING }
        val warnings = buildList {
            if (whiteKings != 1) add("Expected one white king; detected $whiteKings.")
            if (blackKings != 1) add("Expected one black king; detected $blackKings.")
            val uncertain = squares.filter { !it.manuallyCorrected && it.confidence < confidenceThreshold }
            if (uncertain.isNotEmpty()) {
                add("${uncertain.size} square(s) are below the confidence threshold: ${uncertain.joinToString { it.square }}.")
            }
        }

        return BoardRecognitionResult(
            squares = squares.sortedWith(compareBy<SquarePrediction> { it.row }.thenBy { it.column }),
            placementFen = placement,
            warnings = warnings,
            confidenceThreshold = confidenceThreshold,
        )
    }

    fun correctSquare(
        result: BoardRecognitionResult,
        square: String,
        piece: PieceClass,
    ): BoardRecognitionResult {
        val updated = result.squares.map { prediction ->
            if (prediction.square == square) prediction.copy(piece = piece, manuallyCorrected = true)
            else prediction
        }
        return build(updated, result.confidenceThreshold)
    }
}
