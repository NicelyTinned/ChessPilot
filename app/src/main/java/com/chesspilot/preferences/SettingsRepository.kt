package com.chesspilot.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("chesspilot_settings")

class SettingsRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.dataStore)

    private object K {
        val depth = intPreferencesKey("depth")
        val time = intPreferencesKey("think_ms")
        val skill = intPreferencesKey("skill")
        val multiPv = intPreferencesKey("multi_pv")
        val showEval = booleanPreferencesKey("show_eval")
        val conf = floatPreferencesKey("confidence")
        val orient = stringPreferencesKey("orientation")
        val theme = stringPreferencesKey("theme")
        val haptics = booleanPreferencesKey("haptics")
        val debug = booleanPreferencesKey("debug")
        val confirm = booleanPreferencesKey("confirm_move")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            searchDepth = p[K.depth] ?: d.searchDepth,
            thinkTimeMs = p[K.time] ?: d.thinkTimeMs,
            engineSkill = p[K.skill] ?: d.engineSkill,
            multiPv = p[K.multiPv] ?: d.multiPv,
            showEvaluation = p[K.showEval] ?: d.showEvaluation,
            confidenceThreshold = p[K.conf] ?: d.confidenceThreshold,
            orientation = enumOr(p[K.orient], d.orientation),
            theme = enumOr(p[K.theme], d.theme),
            haptics = p[K.haptics] ?: d.haptics,
            debugMode = p[K.debug] ?: d.debugMode,
            confirmBeforeMove = p[K.confirm] ?: d.confirmBeforeMove,
        ).sanitized()
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val cur = AppSettings(
                p[K.depth] ?: 16, p[K.time] ?: 1000, p[K.skill] ?: 20, p[K.multiPv] ?: 1,
                p[K.showEval] ?: true, p[K.conf] ?: 0.85f,
                enumOr(p[K.orient], BoardOrientation.AUTO), enumOr(p[K.theme], ThemeMode.DARK),
                p[K.haptics] ?: true, p[K.debug] ?: false, p[K.confirm] ?: true,
            )
            val n = transform(cur).sanitized()
            p[K.depth] = n.searchDepth; p[K.time] = n.thinkTimeMs; p[K.skill] = n.engineSkill
            p[K.multiPv] = n.multiPv; p[K.showEval] = n.showEvaluation; p[K.conf] = n.confidenceThreshold
            p[K.orient] = n.orientation.name; p[K.theme] = n.theme.name
            p[K.haptics] = n.haptics; p[K.debug] = n.debugMode; p[K.confirm] = n.confirmBeforeMove
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback
}
