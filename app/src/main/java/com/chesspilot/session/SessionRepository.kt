package com.chesspilot.session

import android.content.Context

/** Stores lightweight session metadata only; screenshots and board contents are never persisted here. */
class SessionRepository(context: Context) {
    private val prefs = context.getSharedPreferences("chesspilot_sessions", Context.MODE_PRIVATE)

    fun start(): Long {
        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_STARTED, now).putInt(KEY_CAPTURES, 0).putBoolean(KEY_ACTIVE, true).apply()
        return now
    }

    fun resume(): Long? = if (prefs.getBoolean(KEY_ACTIVE, false)) prefs.getLong(KEY_STARTED, 0L).takeIf { it > 0L } else null
    fun captureCompleted() { prefs.edit().putInt(KEY_CAPTURES, captureCount() + 1).apply() }
    fun captureCount(): Int = prefs.getInt(KEY_CAPTURES, 0)
    fun end() { prefs.edit().putBoolean(KEY_ACTIVE, false).putLong(KEY_ENDED, System.currentTimeMillis()).apply() }
    fun lastStarted(): Long = prefs.getLong(KEY_STARTED, 0L)

    companion object {
        private const val KEY_STARTED = "started"
        private const val KEY_ENDED = "ended"
        private const val KEY_CAPTURES = "captures"
        private const val KEY_ACTIVE = "active"
    }
}
