package com.chesspilot.recognition

import com.chesspilot.calibration.BoardOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardPositionBuilderTest {
    @Test
    fun whiteAtBottomMapsTopLeftToA8AndBottomRightToH1() {
        assertEquals("a8", BoardSquareCoordinates.squareName(0, 0, BoardOrientation.WHITE_AT_BOTTOM))
        assertEquals("h1", BoardSquareCoordinates.squareName(7, 7, BoardOrientation.WHITE_AT_BOTTOM))
    }

    @Test
    fun blackAtBottomRotatesFilesAndRanks() {
        assertEquals("h1", BoardSquareCoordinates.squareName(0, 0, BoardOrientation.BLACK_AT_BOTTOM))
        assertEquals("a8", BoardSquareCoordinates.squareName(7, 7, BoardOrientation.BLACK_AT_BOTTOM))
    }

    @Test
    fun initialPositionProducesCorrectPlacementFen() {
        val start = mapOf(
            "a8" to PieceClass.BLACK_ROOK, "b8" to PieceClass.BLACK_KNIGHT,
            "c8" to PieceClass.BLACK_BISHOP, "d8" to PieceClass.BLACK_QUEEN,
            "e8" to PieceClass.BLACK_KING, "f8" to PieceClass.BLACK_BISHOP,
            "g8" to PieceClass.BLACK_KNIGHT, "h8" to PieceClass.BLACK_ROOK,
            "a7" to PieceClass.BLACK_PAWN, "b7" to PieceClass.BLACK_PAWN,
            "c7" to PieceClass.BLACK_PAWN, "d7" to PieceClass.BLACK_PAWN,
            "e7" to PieceClass.BLACK_PAWN, "f7" to PieceClass.BLACK_PAWN,
            "g7" to PieceClass.BLACK_PAWN, "h7" to PieceClass.BLACK_PAWN,
            "a2" to PieceClass.WHITE_PAWN, "b2" to PieceClass.WHITE_PAWN,
            "c2" to PieceClass.WHITE_PAWN, "d2" to PieceClass.WHITE_PAWN,
            "e2" to PieceClass.WHITE_PAWN, "f2" to PieceClass.WHITE_PAWN,
            "g2" to PieceClass.WHITE_PAWN, "h2" to PieceClass.WHITE_PAWN,
            "a1" to PieceClass.WHITE_ROOK, "b1" to PieceClass.WHITE_KNIGHT,
            "c1" to PieceClass.WHITE_BISHOP, "d1" to PieceClass.WHITE_QUEEN,
            "e1" to PieceClass.WHITE_KING, "f1" to PieceClass.WHITE_BISHOP,
            "g1" to PieceClass.WHITE_KNIGHT, "h1" to PieceClass.WHITE_ROOK,
        )
        val squares = buildList {
            for (row in 0..7) for (column in 0..7) {
                val square = BoardSquareCoordinates.squareName(row, column, BoardOrientation.WHITE_AT_BOTTOM)
                add(SquarePrediction(row, column, square, start[square] ?: PieceClass.EMPTY, 0.99f))
            }
        }

        val result = BoardPositionBuilder.build(squares)
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR", result.placementFen)
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun lowConfidenceSquareIsReportedUntilManuallyCorrected() {
        val squares = buildList {
            for (row in 0..7) for (column in 0..7) {
                val square = BoardSquareCoordinates.squareName(row, column, BoardOrientation.WHITE_AT_BOTTOM)
                val piece = when (square) {
                    "e1" -> PieceClass.WHITE_KING
                    "e8" -> PieceClass.BLACK_KING
                    else -> PieceClass.EMPTY
                }
                add(SquarePrediction(row, column, square, piece, if (square == "a4") 0.3f else 0.99f))
            }
        }
        val first = BoardPositionBuilder.build(squares, 0.8f)
        assertEquals(listOf("a4"), first.lowConfidenceSquares.map { it.square })

        val corrected = BoardPositionBuilder.correctSquare(first, "a4", PieceClass.WHITE_PAWN)
        assertTrue(corrected.lowConfidenceSquares.isEmpty())
        assertTrue(corrected.squares.first { it.square == "a4" }.manuallyCorrected)
        assertTrue(corrected.placementFen.contains("P"))
    }
}
