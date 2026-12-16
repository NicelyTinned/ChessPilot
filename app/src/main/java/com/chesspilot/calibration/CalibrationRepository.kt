package com.chesspilot.calibration

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small local-only profile store. Profiles contain normalized corners, never screenshots. */
class CalibrationRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("chesspilot_board_profiles", Context.MODE_PRIVATE)

    fun loadProfiles(): List<CalibrationProfile> {
        val raw = preferences.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val name = item.optString("name").trim()
                    val cornersJson = item.optJSONObject("corners") ?: continue
                    val corners = cornersJson.toBoardCorners() ?: continue
                    if (name.isNotEmpty() && corners.isValid()) {
                        val orientation = runCatching {
                            BoardOrientation.valueOf(item.optString("orientation", BoardOrientation.WHITE_AT_BOTTOM.name))
                        }.getOrDefault(BoardOrientation.WHITE_AT_BOTTOM)
                        add(CalibrationProfile(name, corners, orientation, item.optLong("savedAt", 0L)))
                    }
                }
            }.sortedByDescending { it.savedAt }
        }.getOrDefault(emptyList())
    }

    fun saveProfile(
        name: String,
        corners: BoardCorners,
        orientation: BoardOrientation = BoardOrientation.WHITE_AT_BOTTOM,
    ) {
        require(name.isNotBlank()) { "Enter a profile name." }
        require(corners.isValid()) { "Adjust the corners until they form a valid board." }

        val profiles = loadProfiles().filterNot { it.name.equals(name.trim(), ignoreCase = true) }
        val next = (listOf(CalibrationProfile(name.trim(), corners, orientation, System.currentTimeMillis())) + profiles)
            .take(MAX_PROFILES)
        val array = JSONArray()
        next.forEach { profile ->
            array.put(
                JSONObject()
                    .put("name", profile.name)
                    .put("savedAt", profile.savedAt)
                    .put("orientation", profile.orientation.name)
                    .put("corners", profile.corners.toJson()),
            )
        }
        preferences.edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    fun deleteProfile(name: String) {
        val remaining = loadProfiles().filterNot { it.name == name }
        val array = JSONArray()
        remaining.forEach { profile ->
            array.put(
                JSONObject()
                    .put("name", profile.name)
                    .put("savedAt", profile.savedAt)
                    .put("orientation", profile.orientation.name)
                    .put("corners", profile.corners.toJson()),
            )
        }
        preferences.edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    private fun BoardCorners.toJson(): JSONObject = JSONObject()
        .put("tl", topLeft.toJson())
        .put("tr", topRight.toJson())
        .put("br", bottomRight.toJson())
        .put("bl", bottomLeft.toJson())

    private fun NormalizedPoint.toJson(): JSONObject = JSONObject()
        .put("x", x.toDouble())
        .put("y", y.toDouble())

    private fun JSONObject.toBoardCorners(): BoardCorners? = runCatching {
        BoardCorners(
            topLeft = getJSONObject("tl").toPoint(),
            topRight = getJSONObject("tr").toPoint(),
            bottomRight = getJSONObject("br").toPoint(),
            bottomLeft = getJSONObject("bl").toPoint(),
        )
    }.getOrNull()

    private fun JSONObject.toPoint(): NormalizedPoint =
        NormalizedPoint(getDouble("x").toFloat(), getDouble("y").toFloat())

    private companion object {
        const val KEY_PROFILES = "profiles_json"
        const val MAX_PROFILES = 20
    }
}

data class CalibrationProfile(
    val name: String,
    val corners: BoardCorners,
    val orientation: BoardOrientation,
    val savedAt: Long,
)
