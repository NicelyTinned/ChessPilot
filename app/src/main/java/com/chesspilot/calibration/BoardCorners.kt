package com.chesspilot.calibration

import kotlin.math.abs
import kotlin.math.hypot

/** A point expressed as a fraction of the captured image dimensions (0..1). */
data class NormalizedPoint(val x: Float, val y: Float)

/**
 * Four board corners in clockwise order: top-left, top-right, bottom-right,
 * bottom-left. Coordinates are normalized so profiles survive resolution changes.
 */
data class BoardCorners(
    val topLeft: NormalizedPoint,
    val topRight: NormalizedPoint,
    val bottomRight: NormalizedPoint,
    val bottomLeft: NormalizedPoint,
) {
    fun asList(): List<NormalizedPoint> =
        listOf(topLeft, topRight, bottomRight, bottomLeft)

    fun withPoint(index: Int, point: NormalizedPoint): BoardCorners = when (index) {
        0 -> copy(topLeft = point)
        1 -> copy(topRight = point)
        2 -> copy(bottomRight = point)
        3 -> copy(bottomLeft = point)
        else -> this
    }

    /** Reject crossed, concave, tiny, or out-of-image quadrilaterals. */
    fun isValid(minArea: Float = 0.025f): Boolean {
        val points = asList()
        if (points.any { !it.x.isFinite() || !it.y.isFinite() || it.x !in 0f..1f || it.y !in 0f..1f }) {
            return false
        }

        val crosses = points.indices.map { index ->
            val a = points[index]
            val b = points[(index + 1) % 4]
            val c = points[(index + 2) % 4]
            (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
        }
        if (crosses.any { abs(it) < 0.0005f }) return false
        if (!(crosses.all { it > 0f } || crosses.all { it < 0f })) return false

        val twiceArea = points.indices.sumOf { index ->
            val a = points[index]
            val b = points[(index + 1) % 4]
            (a.x * b.y - b.x * a.y).toDouble()
        }.toFloat()
        if (abs(twiceArea) / 2f < minArea) return false

        return points.indices.all { index ->
            val a = points[index]
            val b = points[(index + 1) % 4]
            hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()) > 0.04
        }
    }

    companion object {
        fun default(): BoardCorners = BoardCorners(
            topLeft = NormalizedPoint(0.12f, 0.10f),
            topRight = NormalizedPoint(0.88f, 0.10f),
            bottomRight = NormalizedPoint(0.88f, 0.90f),
            bottomLeft = NormalizedPoint(0.12f, 0.90f),
        )
    }
}
