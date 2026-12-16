package com.chesspilot.chess

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move

/** Status of the side currently to move. */
enum class ChessGameStatus {
    ACTIVE,
    CHECK,
    CHECKMATE,
    STALEMATE,
    DRAW,
}

data class ChessPositionSnapshot(
    val fen: String,
    val sideToMove: String,
    val legalMoves: List<String>,
    val status: ChessGameStatus,
    val isInCheck: Boolean,
    val moveCount: Int,
)

/**
 * Stateful rules wrapper around Chesslib. It retains moves made during this local session so
 * repetition history is not discarded after every move. Imported screenshot positions still
 * start a new local history because earlier moves cannot be inferred from a still image.
 */
class ChessGameSession(initialFen: String) {
    private val board = Board()
    private val baseFen: String
    private val playedMoves = mutableListOf<String>()

    init {
        val canonicalFen = ChessFen.canonicalize(initialFen)
        board.loadFromFen(canonicalFen)
        require(board.getPieceLocation(Piece.WHITE_KING).size == 1) { "Position must contain exactly one white king." }
        require(board.getPieceLocation(Piece.BLACK_KING).size == 1) { "Position must contain exactly one black king." }
        baseFen = board.fen
    }

    @Synchronized
    fun snapshot(): ChessPositionSnapshot {
        val legal = board.legalMoves().map { it.toString() }.sorted()
        val check = board.isKingAttacked
        val status = when {
            board.isMated -> ChessGameStatus.CHECKMATE
            board.isStaleMate -> ChessGameStatus.STALEMATE
            board.isDraw -> ChessGameStatus.DRAW
            check -> ChessGameStatus.CHECK
            else -> ChessGameStatus.ACTIVE
        }
        return ChessPositionSnapshot(
            fen = board.fen,
            sideToMove = if (board.sideToMove == Side.WHITE) "White" else "Black",
            legalMoves = legal,
            status = status,
            isInCheck = check,
            moveCount = playedMoves.size,
        )
    }

    /** Applies only a legal UCI move. Promotions must include q/r/b/n. */
    @Synchronized
    fun playUci(uci: String): ChessPositionSnapshot {
        require(uci.matches(Regex("[a-h][1-8][a-h][1-8][qrbn]?"))) { "Move must be valid UCI notation, for example e2e4 or a7a8q." }
        val requestedMove = Move(uci, board.sideToMove)
        val legalMove = board.legalMoves().firstOrNull { it == requestedMove }
        require(legalMove != null) { "Illegal move: $uci" }
        val normalized = legalMove.toString()
        check(board.doMove(legalMove)) { "The chess rules library rejected the legal move $uci." }
        playedMoves += normalized
        return snapshot()
    }

    @Synchronized
    fun undo(): ChessPositionSnapshot {
        if (playedMoves.isNotEmpty()) {
            board.undoMove()
            playedMoves.removeAt(playedMoves.lastIndex)
        }
        return snapshot()
    }

    @Synchronized
    fun reset(): ChessPositionSnapshot {
        board.loadFromFen(baseFen)
        playedMoves.clear()
        return snapshot()
    }

    /** Stockfish can replay these moves from the imported position, retaining this session's history. */
    @Synchronized
    fun uciPositionCommand(): String = buildString {
        append("position fen ")
        append(baseFen)
        if (playedMoves.isNotEmpty()) {
            append(" moves ")
            append(playedMoves.joinToString(" "))
        }
    }

    @Synchronized
    fun movesUci(): List<String> = playedMoves.toList()
}
