package com.chesspilot.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ChessGameSessionTest {
    @Test
    fun startingPositionHasTwentyLegalMoves() {
        val session = ChessGameSession(ChessFen.START_POSITION)
        val snapshot = session.snapshot()
        assertEquals(20, snapshot.legalMoves.size)
        assertEquals("White", snapshot.sideToMove)
        assertEquals(ChessGameStatus.ACTIVE, snapshot.status)
    }

    @Test
    fun appliesMovesAndCanUndoThem() {
        val session = ChessGameSession(ChessFen.START_POSITION)
        val afterFirst = session.playUci("e2e4")
        assertEquals("Black", afterFirst.sideToMove)
        assertEquals(1, afterFirst.moveCount)
        assertTrue(afterFirst.fen.contains(" b "))

        val afterUndo = session.undo()
        assertEquals(0, afterUndo.moveCount)
        assertEquals(ChessFen.START_POSITION, afterUndo.fen)
    }

    @Test
    fun rejectsIllegalMoves() {
        val session = ChessGameSession(ChessFen.START_POSITION)
        assertThrows(IllegalArgumentException::class.java) { session.playUci("e2e5") }
    }

    @Test
    fun detectsFoolsMate() {
        val session = ChessGameSession(ChessFen.START_POSITION)
        session.playUci("f2f3")
        session.playUci("e7e5")
        session.playUci("g2g4")
        val mate = session.playUci("d8h4")
        assertEquals(ChessGameStatus.CHECKMATE, mate.status)
        assertTrue(mate.isInCheck)
        assertTrue(mate.legalMoves.isEmpty())
    }

    @Test
    fun detectsStalemate() {
        val session = ChessGameSession("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        val snapshot = session.snapshot()
        assertEquals(ChessGameStatus.STALEMATE, snapshot.status)
        assertFalse(snapshot.isInCheck)
        assertTrue(snapshot.legalMoves.isEmpty())
    }

    @Test
    fun includesBothCastlingMovesWhenRightsAndSquaresAllowThem() {
        val session = ChessGameSession("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val legal = session.snapshot().legalMoves
        assertTrue(legal.contains("e1g1"))
        assertTrue(legal.contains("e1c1"))
    }


    @Test
    fun enPassantIsGeneratedAndAppliedAsALegalMove() {
        val session = ChessGameSession("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2")
        assertTrue(session.snapshot().legalMoves.contains("e5d6"))
        val after = session.playUci("e5d6")
        assertTrue(after.fen.contains("3P4"))
        assertFalse(after.fen.contains("3pP3"))
    }

    @Test
    fun promotionMoveIsAppliedWithItsSelectedPiece() {
        val session = ChessGameSession("7k/P7/8/8/8/8/8/7K w - - 0 1")
        val after = session.playUci("a7a8q")
        assertTrue(after.fen.startsWith("Q6k/"))
    }

    @Test
    fun exportsTheImportedPositionAndMovesForUci() {
        val session = ChessGameSession(ChessFen.START_POSITION)
        session.playUci("e2e4")
        session.playUci("e7e5")
        assertEquals(
            "position fen ${ChessFen.START_POSITION} moves e2e4 e7e5",
            session.uciPositionCommand(),
        )
    }

    @Test
    fun includesAllPromotionChoices() {
        val session = ChessGameSession("7k/P7/8/8/8/8/8/7K w - - 0 1")
        val legal = session.snapshot().legalMoves
        assertTrue(legal.contains("a7a8q"))
        assertTrue(legal.contains("a7a8r"))
        assertTrue(legal.contains("a7a8b"))
        assertTrue(legal.contains("a7a8n"))
    }
}
