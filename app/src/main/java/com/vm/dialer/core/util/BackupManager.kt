package com.vm.dialer.core.util

import com.vm.dialer.core.model.AccentColor
import com.vm.dialer.core.model.AppLanguage
import com.vm.dialer.core.model.AppSettings
import com.vm.dialer.core.model.BackupPayload
import com.vm.dialer.core.model.SimPrefDto
import com.vm.dialer.core.model.SpeedDialEntryDto
import com.vm.dialer.core.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes and validates JSON backups for app-specific data only
 * (settings, speed dial, per-contact SIM preferences). Never touches system contacts/call log.
 */
object BackupManager {

    private const val BACKUP_FORMAT = "vm_dialer_backup"
    private const val BACKUP_VERSION = 1

    fun serialize(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("exportedAt", payload.exportedAt)
            put(
                "settings",
                JSONObject().apply {
                    put("language", payload.settings.language.code)
                    put("themeMode", payload.settings.themeMode.key)
                    put("amoledBlack", payload.settings.amoledBlack)
                    put("accentColor", payload.settings.accentColor.key)
                    put("dialTonesEnabled", payload.settings.dialTonesEnabled)
                    put("dialVibrationEnabled", payload.settings.dialVibrationEnabled)
                    put("defaultSimId", payload.settings.defaultSimId ?: JSONObject.NULL)
                }
            )
            put(
                "speedDials",
                JSONArray().apply {
                    for (sd in payload.speedDials) {
                        put(
                            JSONObject().apply {
                                put("key", sd.key)
                                put("contactLookupKey", sd.contactLookupKey ?: JSONObject.NULL)
                                put("number", sd.number)
                            }
                        )
                    }
                }
            )
            put(
                "simPreferences",
                JSONArray().apply {
                    for (pref in payload.simPreferences) {
                        put(
                            JSONObject().apply {
                                put("contactLookupKey", pref.contactLookupKey)
                                put("simId", pref.simId)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    fun parseAndValidate(jsonString: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(jsonString)
        val format = root.optString("format", "")
        require(format == BACKUP_FORMAT) { "Unrecognized backup format" }
        val version = root.optInt("version", 0)
        require(version in 1..BACKUP_VERSION) { "Unsupported backup version: $version" }

        val settingsObj = root.getJSONObject("settings")
        val settings = AppSettings(
            language = AppLanguage.fromCode(settingsObj.optString("language", "hi")),
            themeMode = ThemeMode.fromKey(settingsObj.optString("themeMode", "system")),
            amoledBlack = settingsObj.optBoolean("amoledBlack", false),
            accentColor = AccentColor.fromKey(settingsObj.optString("accentColor", "teal")),
            dialTonesEnabled = settingsObj.optBoolean("dialTonesEnabled", true),
            dialVibrationEnabled = settingsObj.optBoolean("dialVibrationEnabled", true),
            defaultSimId = settingsObj.optString("defaultSimId", "").takeIf { it.isNotBlank() && it != "null" },
            onboardingCompleted = true
        )

        val speedDials = mutableListOf<SpeedDialEntryDto>()
        val sdArr = root.optJSONArray("speedDials") ?: JSONArray()
        for (i in 0 until sdArr.length()) {
            val item = sdArr.getJSONObject(i)
            val key = item.getInt("key")
            val number = item.getString("number").trim()
            if (key in 2..9 && number.isNotEmpty()) {
                val lookup = item.optString("contactLookupKey", "")
                    .takeIf { it.isNotBlank() && it != "null" }
                speedDials.add(SpeedDialEntryDto(key, lookup, number))
            }
        }

        val simPrefs = mutableListOf<SimPrefDto>()
        val spArr = root.optJSONArray("simPreferences") ?: JSONArray()
        for (i in 0 until spArr.length()) {
            val item = spArr.getJSONObject(i)
            val lookup = item.getString("contactLookupKey").trim()
            val simId = item.getString("simId").trim()
            if (lookup.isNotEmpty() && simId.isNotEmpty()) {
                simPrefs.add(SimPrefDto(lookup, simId))
            }
        }

        BackupPayload(
            version = version,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            settings = settings,
            speedDials = speedDials,
            simPreferences = simPrefs
        )
    }
}
