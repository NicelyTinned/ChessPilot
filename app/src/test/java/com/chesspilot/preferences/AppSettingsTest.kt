package com.chesspilot.preferences

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test fun sanitizeClampsOutOfRangeValues() {
        val s = AppSettings(searchDepth = 999, thinkTimeMs = 1, engineSkill = -4, multiPv = 50, confidenceThreshold = 2f).sanitized()
        assertEquals(40, s.searchDepth); assertEquals(100, s.thinkTimeMs)
        assertEquals(0, s.engineSkill); assertEquals(5, s.multiPv); assertEquals(0.99f, s.confidenceThreshold, 0f)
    }
    @Test fun defaultsAreAlreadyValid() = assertEquals(AppSettings(), AppSettings().sanitized())
}
