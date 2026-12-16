package com.chesspilot.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StockfishUciParserTest {
    @Test
    fun parsesCentipawnScoreAndPrincipalVariation() {
        val info = parseStockfishInfoLine(
            "info depth 14 seldepth 20 multipv 1 score cp 37 nodes 2000 pv e2e4 e7e5 g1f3",
        )
        assertEquals(14, info?.depth)
        assertEquals(37, info?.scoreCentipawns)
        assertEquals(1, info?.multiPv)
        assertEquals(listOf("e2e4", "e7e5", "g1f3"), info?.principalVariation)
    }

    @Test
    fun parsesMateScoreAndMultiPvIndex() {
        val info = parseStockfishInfoLine("info depth 18 multipv 3 score mate -2 pv g8f6")
        assertEquals(18, info?.depth)
        assertEquals(-2, info?.mateIn)
        assertEquals(3, info?.multiPv)
        assertEquals(listOf("g8f6"), info?.principalVariation)
    }

    @Test
    fun ignoresNonInfoLines() {
        assertNull(parseStockfishInfoLine("bestmove e2e4 ponder e7e5"))
    }
}
