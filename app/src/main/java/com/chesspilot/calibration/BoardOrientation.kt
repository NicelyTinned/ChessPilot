package com.chesspilot.calibration

/** Describes how screen-space board ranks/files map to chess coordinates. */
enum class BoardOrientation(val label: String) {
    WHITE_AT_BOTTOM("White at bottom"),
    BLACK_AT_BOTTOM("Black at bottom"),
}
