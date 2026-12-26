package com.vm.dialer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vm.dialer.core.model.AccentColor
import com.vm.dialer.core.model.AppLanguage
import com.vm.dialer.core.model.AppSettings
import com.vm.dialer.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vmDialerDataStore: DataStore<Preferences> by preferencesDataStore(name = "vm_dialer_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val DIAL_TONES = booleanPreferencesKey("dial_tones_enabled")
        val DIAL_VIBRATION = booleanPreferencesKey("dial_vibration_enabled")
        val DEFAULT_SIM_ID = stringPreferencesKey("default_sim_id")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settingsFlow: Flow<AppSettings> = context.vmDialerDataStore.data.map { prefs ->
        AppSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]), // Defaults to HINDI on first run
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            amoledBlack = prefs[Keys.AMOLED_BLACK] ?: false,
            accentColor = AccentColor.fromKey(prefs[Keys.ACCENT_COLOR]),
            dialTonesEnabled = prefs[Keys.DIAL_TONES] ?: true,
            dialVibrationEnabled = prefs[Keys.DIAL_VIBRATION] ?: true,
            defaultSimId = prefs[Keys.DEFAULT_SIM_ID],
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setLanguage(language: AppLanguage) {
        context.vmDialerDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.vmDialerDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.vmDialerDataStore.edit { it[Keys.AMOLED_BLACK] = enabled }
    }

    suspend fun setAccentColor(accent: AccentColor) {
        context.vmDialerDataStore.edit { it[Keys.ACCENT_COLOR] = accent.key }
    }

    suspend fun setDialTonesEnabled(enabled: Boolean) {
        context.vmDialerDataStore.edit { it[Keys.DIAL_TONES] = enabled }
    }

    suspend fun setDialVibrationEnabled(enabled: Boolean) {
        context.vmDialerDataStore.edit { it[Keys.DIAL_VIBRATION] = enabled }
    }

    suspend fun setDefaultSimId(simId: String?) {
        context.vmDialerDataStore.edit { prefs ->
            if (simId.isNullOrBlank()) prefs.remove(Keys.DEFAULT_SIM_ID)
            else prefs[Keys.DEFAULT_SIM_ID] = simId
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.vmDialerDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun applyBackup(settings: AppSettings) {
        context.vmDialerDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = settings.language.code
            prefs[Keys.THEME_MODE] = settings.themeMode.key
            prefs[Keys.AMOLED_BLACK] = settings.amoledBlack
            prefs[Keys.ACCENT_COLOR] = settings.accentColor.key
            prefs[Keys.DIAL_TONES] = settings.dialTonesEnabled
            prefs[Keys.DIAL_VIBRATION] = settings.dialVibrationEnabled
            if (settings.defaultSimId.isNullOrBlank()) prefs.remove(Keys.DEFAULT_SIM_ID)
            else prefs[Keys.DEFAULT_SIM_ID] = settings.defaultSimId
        }
    }

    suspend fun clearAll() {
        context.vmDialerDataStore.edit { it.clear() }
    }
}
