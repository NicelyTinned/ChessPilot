package com.chesspilot.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChessFenTest {
    @Test
    fun composesACompleteStartingFen() {
        val fen = ChessFen.compose(ChessFen.START_PLACEMENT, "w", "KQkq", "-", 0, 1)
        assertEquals(ChessFen.START_POSITION, fen)
    }

    @Test
    fun acceptsOrderedPartialCastlingRights() {
        assertEquals(
            "r3k3/8/8/8/8/8/8/4K2R w Kq - 0 1",
            ChessFen.compose("r3k3/8/8/8/8/8/8/4K2R", "w", "Kq", "-", 0, 1),
        )
    }

    @Test
    fun rejectsRanksThatDoNotContainEightSquares() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("8/8/8/8/8/8/8/7", "w", "-", "-", 0, 1)
        }
    }

    @Test
    fun rejectsMissingKings() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("8/8/8/8/8/8/8/8", "w", "-", "-", 0, 1)
        }
    }

    @Test
    fun rejectsDuplicateOrUnorderedCastlingRights() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("8/8/8/8/8/8/4k3/4K3", "w", "QQ", "-", 0, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("8/8/8/8/8/8/4k3/4K3", "w", "qK", "-", 0, 1)
        }
    }

    @Test
    fun rejectsCastlingRightsWithoutTheRequiredRook() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("4k3/8/8/8/8/8/8/4K3", "w", "K", "-", 0, 1)
        }
    }

    @Test
    fun validatesEnPassantSideAndDoubleAdvancedPawn() {
        assertEquals(
            "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2",
            ChessFen.compose("4k3/8/8/3pP3/8/8/8/4K3", "w", "-", "d6", 0, 2),
        )
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("4k3/8/8/3pP3/8/8/8/4K3", "b", "-", "d6", 0, 2)
        }
    }

    @Test
    fun rejectsAdjacentKingsAndPawnsOnPromotionRanks() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("8/8/8/8/8/8/4k3/4K3", "w", "-", "-", 0, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("P3k3/8/8/8/8/8/8/4K3", "w", "-", "-", 0, 1)
        }
    }

    @Test
    fun rejectsInvalidEnPassantSquare() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessFen.compose("8/8/8/8/8/8/4k3/4K3", "w", "-", "e4", 0, 1)
        }
    }
}
