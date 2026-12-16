package com.chesspilot.recognition

/** The fixed output order shared by the TensorFlow Lite model and Android app. */
enum class PieceClass(
    val id: String,
    val displayName: String,
    val fenSymbol: Char?,
    val glyph: String,
) {
    EMPTY("empty", "Empty square", null, "·"),
    WHITE_PAWN("white_pawn", "White pawn", 'P', "♙"),
    WHITE_KNIGHT("white_knight", "White knight", 'N', "♘"),
    WHITE_BISHOP("white_bishop", "White bishop", 'B', "♗"),
    WHITE_ROOK("white_rook", "White rook", 'R', "♖"),
    WHITE_QUEEN("white_queen", "White queen", 'Q', "♕"),
    WHITE_KING("white_king", "White king", 'K', "♔"),
    BLACK_PAWN("black_pawn", "Black pawn", 'p', "♟"),
    BLACK_KNIGHT("black_knight", "Black knight", 'n', "♞"),
    BLACK_BISHOP("black_bishop", "Black bishop", 'b', "♝"),
    BLACK_ROOK("black_rook", "Black rook", 'r', "♜"),
    BLACK_QUEEN("black_queen", "Black queen", 'q', "♛"),
    BLACK_KING("black_king", "Black king", 'k', "♚");

    companion object {
        val modelOrder: List<PieceClass> = values().toList()
        fun fromId(id: String): PieceClass? = values().firstOrNull { it.id == id }
    }
}
