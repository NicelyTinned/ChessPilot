package com.chesspilot.chess

/** Builds a complete six-field FEN from the board placement recognized in Phase 3. */
object ChessFen {
    const val START_POSITION = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    const val START_PLACEMENT = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"

    fun compose(
        placement: String,
        sideToMove: String,
        castlingRights: String,
        enPassant: String,
        halfmoveClock: Int,
        fullmoveNumber: Int,
    ): String {
        validatePlacement(placement)
        require(sideToMove == "w" || sideToMove == "b") { "Side to move must be 'w' or 'b'." }
        require(isValidCastling(castlingRights)) { "Castling rights must be -, K, Q, k, q, or a unique ordered combination such as KQkq." }
        require(enPassant == "-" || EN_PASSANT.matches(enPassant)) { "En passant must be '-' or a square on rank 3 or 6." }
        require(halfmoveClock >= 0) { "Halfmove clock cannot be negative." }
        require(fullmoveNumber >= 1) { "Fullmove number must be at least 1." }
        validateCastlingPieces(placement, castlingRights)
        validateEnPassantState(placement, sideToMove, enPassant)
        return "$placement $sideToMove $castlingRights $enPassant $halfmoveClock $fullmoveNumber"
    }

    fun validatePlacement(placement: String) {
        val ranks = placement.split('/')
        require(ranks.size == 8) { "Piece placement must contain exactly eight ranks." }

        var whiteKings = 0
        var blackKings = 0
        ranks.forEachIndexed { rankIndex, rank ->
            var width = 0
            var previousWasDigit = false
            rank.forEach { symbol ->
                when {
                    symbol in '1'..'8' -> {
                        require(!previousWasDigit) { "Adjacent empty-square digits are not valid FEN." }
                        width += symbol.digitToInt()
                        previousWasDigit = true
                    }
                    symbol in "PNBRQKpnbrqk" -> {
                        require(!(symbol == 'P' || symbol == 'p') || rankIndex !in setOf(0, 7)) {
                            "Pawns cannot occupy the first or eighth rank; promote them to another piece."
                        }
                        width++
                        previousWasDigit = false
                        if (symbol == 'K') whiteKings++
                        if (symbol == 'k') blackKings++
                    }
                    else -> throw IllegalArgumentException("Invalid piece-placement symbol '$symbol' on rank ${8 - rankIndex}.")
                }
            }
            require(width == 8) { "FEN rank ${8 - rankIndex} describes $width squares instead of eight." }
        }
        require(whiteKings == 1) { "Expected exactly one white king; found $whiteKings." }
        require(blackKings == 1) { "Expected exactly one black king; found $blackKings." }
        val pieces = squares(placement)
        val whiteKing = pieces.entries.single { it.value == 'K' }.key
        val blackKing = pieces.entries.single { it.value == 'k' }.key
        require(!areAdjacent(whiteKing, blackKing)) { "The two kings cannot occupy adjacent squares." }
    }

    private fun validateCastlingPieces(placement: String, rights: String) {
        if (rights == "-") return
        val pieces = squares(placement)
        val required = mapOf(
            'K' to listOf("e1" to 'K', "h1" to 'R'),
            'Q' to listOf("e1" to 'K', "a1" to 'R'),
            'k' to listOf("e8" to 'k', "h8" to 'r'),
            'q' to listOf("e8" to 'k', "a8" to 'r'),
        )
        rights.forEach { right ->
            required.getValue(right).forEach { (square, piece) ->
                require(pieces[square] == piece) {
                    "Castling right '$right' requires ${piece} on $square."
                }
            }
        }
    }

    private fun validateEnPassantState(placement: String, sideToMove: String, enPassant: String) {
        if (enPassant == "-") return
        val pieces = squares(placement)
        require(pieces[enPassant] == null) { "The en-passant target square must be empty." }
        val rank = enPassant.last()
        val requiredSide = if (rank == '3') "b" else "w"
        require(sideToMove == requiredSide) {
            "An en-passant target on rank $rank is only valid when ${if (requiredSide == "b") "Black" else "White"} is to move."
        }
        val file = enPassant.first()
        val pawnSquare = "$file${if (rank == '3') '4' else '5'}"
        val originSquare = "$file${if (rank == '3') '2' else '7'}"
        val pawn = if (rank == '3') 'P' else 'p'
        require(pieces[pawnSquare] == pawn && pieces[originSquare] == null) {
            "The en-passant target requires the opposing pawn to have just advanced two squares."
        }
    }

    private fun squares(placement: String): Map<String, Char> {
        val result = mutableMapOf<String, Char>()
        placement.split('/').forEachIndexed { rankIndex, row ->
            var file = 0
            row.forEach { symbol ->
                if (symbol in '1'..'8') file += symbol.digitToInt()
                else {
                    result["${('a'.code + file).toChar()}${8 - rankIndex}"] = symbol
                    file++
                }
            }
        }
        return result
    }

    private fun areAdjacent(first: String, second: String): Boolean =
        kotlin.math.abs(first[0] - second[0]) <= 1 && kotlin.math.abs(first[1] - second[1]) <= 1

    fun canonicalize(fen: String): String {
        val fields = fen.trim().split(Regex("\\s+"))
        require(fields.size == 6) { "A complete FEN must contain exactly six fields." }
        return compose(
            placement = fields[0],
            sideToMove = fields[1],
            castlingRights = fields[2],
            enPassant = fields[3],
            halfmoveClock = fields[4].toIntOrNull() ?: throw IllegalArgumentException("Halfmove clock must be a non-negative integer."),
            fullmoveNumber = fields[5].toIntOrNull() ?: throw IllegalArgumentException("Fullmove number must be a positive integer."),
        )
    }

    private fun isValidCastling(value: String): Boolean {
        if (value == "-") return true
        if (value.isEmpty()) return false
        val order = "KQkq"
        if (value.any { it !in order }) return false
        if (value.toSet().size != value.length) return false
        return value == order.filter { it in value }
    }

    private val EN_PASSANT = Regex("[a-h][36]")
}
