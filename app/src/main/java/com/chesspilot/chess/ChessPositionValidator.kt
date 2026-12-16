package com.chesspilot.chess

/** A convenience entry point used by the UI before replacing its current game session. */
object ChessPositionValidator {
    fun validateCompleteFen(fen: String): ChessPositionSnapshot {
        return ChessGameSession(ChessFen.canonicalize(fen)).snapshot()
    }
}
