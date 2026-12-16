package com.chesspilot.preferences

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class BoardOrientation { WHITE_BOTTOM, BLACK_BOTTOM, AUTO }

/** Immutable snapshot of all user preferences (spec section 4F). */
data class AppSettings(
    // Engine
    val searchDepth: Int = 16,
    val thinkTimeMs: Int = 1000,
    val engineSkill: Int = 20,        // Stockfish "Skill Level" 0..20
    val multiPv: Int = 1,
    val showEvaluation: Boolean = true,
    // Recognition
    val confidenceThreshold: Float = 0.85f,
    val orientation: BoardOrientation = BoardOrientation.AUTO,
    // General
    val theme: ThemeMode = ThemeMode.DARK,
    val haptics: Boolean = true,
    val debugMode: Boolean = false,
    // Interaction
    val confirmBeforeMove: Boolean = true,
) {
    /** Clamp to supported ranges so corrupt stored values cannot reach the engine. */
    fun sanitized() = copy(
        searchDepth = searchDepth.coerceIn(1, 40),
        thinkTimeMs = thinkTimeMs.coerceIn(100, 30_000),
        engineSkill = engineSkill.coerceIn(0, 20),
        multiPv = multiPv.coerceIn(1, 5),
        confidenceThreshold = confidenceThreshold.coerceIn(0.5f, 0.99f),
    )
}
