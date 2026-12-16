package com.chesspilot.calibration

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardCornersTest {
    @Test
    fun defaultCornersAreAValidBoard() {
        assertTrue(BoardCorners.default().isValid())
    }

    @Test
    fun crossedCornersAreRejected() {
        val crossed = BoardCorners(
            topLeft = NormalizedPoint(0.15f, 0.15f),
            topRight = NormalizedPoint(0.85f, 0.85f),
            bottomRight = NormalizedPoint(0.85f, 0.15f),
            bottomLeft = NormalizedPoint(0.15f, 0.85f),
        )
        assertFalse(crossed.isValid())
    }

    @Test
    fun outOfBoundsCornerIsRejected() {
        val outside = BoardCorners.default().withPoint(2, NormalizedPoint(1.05f, 0.9f))
        assertFalse(outside.isValid())
    }

    @Test
    fun tinyQuadrilateralIsRejected() {
        val tiny = BoardCorners(
            topLeft = NormalizedPoint(0.45f, 0.45f),
            topRight = NormalizedPoint(0.55f, 0.45f),
            bottomRight = NormalizedPoint(0.55f, 0.55f),
            bottomLeft = NormalizedPoint(0.45f, 0.55f),
        )
        assertFalse(tiny.isValid())
    }
}
