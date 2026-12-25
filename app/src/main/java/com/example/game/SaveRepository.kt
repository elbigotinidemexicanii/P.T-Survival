package com.example.game

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistence layer storing JSON under key "pt2d_save_v1" matching Section 18.
 */
class SaveRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SaveData {
        val raw = prefs.getString(SAVE_KEY, null) ?: return SaveData()
        return runCatching {
            val root = JSONObject(raw)
            val version = root.optInt("version", 1)
            val loopIndex = root.optInt("loopIndex", 0).coerceIn(0, 4)

            val endingsSet = mutableSetOf<String>()
            val endingsArray = root.optJSONArray("endingsUnlocked")
            if (endingsArray != null) {
                for (i in 0 until endingsArray.length()) {
                    endingsArray.optString(i).takeIf { it.isNotBlank() }?.let(endingsSet::add)
                }
            }

            val s = root.optJSONObject("settings") ?: JSONObject()
            val settings = GameSettings(
                masterVol = s.optDouble("masterVol", 0.8).toFloat().coerceIn(0f, 1f),
                ambVol = s.optDouble("ambVol", 0.7).toFloat().coerceIn(0f, 1f),
                radioVol = s.optDouble("radioVol", 0.8).toFloat().coerceIn(0f, 1f),
                sfxVol = s.optDouble("sfxVol", 0.9).toFloat().coerceIn(0f, 1f),
                brightness = s.optDouble("brightness", 1.0).toFloat().coerceIn(0.6f, 1.5f),
                crtEffect = s.optBoolean("crtEffect", true),
                fpsCap = if (s.optInt("fpsCap", 60) <= 30) 30 else 60,
                touchOpacity = s.optDouble("touchOpacity", 0.70).toFloat().coerceIn(0.25f, 1f),
                touchScale = s.optDouble("touchScale", 1.0).toFloat().coerceIn(0.75f, 1.3f),
                vibration = s.optBoolean("vibration", true),
                micEnabled = s.optBoolean("micEnabled", true),
                micThreshold = s.optDouble("micThreshold", 0.15).toFloat().coerceIn(0.06f, 0.35f),
                subtitles = s.optBoolean("subtitles", true),
                visualNoiseMeter = s.optBoolean("visualNoiseMeter", true),
                wakeLock = s.optBoolean("wakeLock", true),
                autoHideTouchOnGamepad = s.optBoolean("autoHideTouchOnGamepad", true),
                language = s.optString("language", "es").let { if (it == "en") "en" else "es" }
            )

            SaveData(
                version = version,
                loopIndex = loopIndex,
                endingsUnlocked = endingsSet,
                settings = settings
            )
        }.getOrDefault(SaveData())
    }

    fun save(data: SaveData) {
        val endingsArray = JSONArray()
        data.endingsUnlocked.forEach { endingsArray.put(it) }

        val s = JSONObject().apply {
            put("masterVol", data.settings.masterVol.toDouble())
            put("ambVol", data.settings.ambVol.toDouble())
            put("radioVol", data.settings.radioVol.toDouble())
            put("sfxVol", data.settings.sfxVol.toDouble())
            put("brightness", data.settings.brightness.toDouble())
            put("crtEffect", data.settings.crtEffect)
            put("fpsCap", data.settings.fpsCap)
            put("touchOpacity", data.settings.touchOpacity.toDouble())
            put("touchScale", data.settings.touchScale.toDouble())
            put("vibration", data.settings.vibration)
            put("micEnabled", data.settings.micEnabled)
            put("micThreshold", data.settings.micThreshold.toDouble())
            put("subtitles", data.settings.subtitles)
            put("visualNoiseMeter", data.settings.visualNoiseMeter)
            put("wakeLock", data.settings.wakeLock)
            put("autoHideTouchOnGamepad", data.settings.autoHideTouchOnGamepad)
            put("language", data.settings.language)
        }

        val root = JSONObject().apply {
            put("version", data.version)
            put("loopIndex", data.loopIndex.coerceIn(0, 4))
            put("endingsUnlocked", endingsArray)
            put("settings", s)
        }

        prefs.edit().putString(SAVE_KEY, root.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "pt2d_prefs"
        private const val SAVE_KEY = "pt2d_save_v1"
    }
}
