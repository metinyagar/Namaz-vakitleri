package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "namaz_vakti_settings",
)

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class ThemePalette(
    val key: String,
    val labelTr: String,
    val subtitleTr: String,
) {
    STONE_AMBER("stone_amber", "Kehribar Taş", "Sıcak taş & altın"),
    EMERALD_DOME("emerald_dome", "Zümrüt Kubbe", "Sakin cami yeşili"),
    IZNIK_TURQUOISE("iznik_turquoise", "İznik Çini", "Osmanlı turkuazı"),
    MIDNIGHT_SAPPHIRE("midnight_sapphire", "Gece Safiri", "Yıldızlı lacivert"),
    ROSE_COPPER("rose_copper", "Gül & Bakır", "Sıcak gül kurusu"),
    DYNAMIC_SYSTEM("dynamic_system", "Dinamik Sistem", "Cihaz renkleri");

    companion object {
        fun fromKey(key: String?): ThemePalette =
            entries.firstOrNull { it.key == key } ?: STONE_AMBER
    }
}

data class UserSettings(
    val staticPagesBaseUrl: String = "",
    /** null = not yet asked; true = user consented to send coordinates to api.aladhan.com; false = declined */
    val alAdhanConsent: Boolean? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.STONE_AMBER,
    val largeFontEnabled: Boolean = false,
    val ilmihalFontSizeSp: Int = 16,
    val lastSyncEpochMs: Long = 0L,
    val nextYearWarning: String? = null,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val STATIC_PAGES_BASE_URL = stringPreferencesKey("static_pages_base_url")
        val ALADHAN_CONSENT_STATE = stringPreferencesKey("aladhan_consent_state")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val LARGE_FONT_ENABLED = booleanPreferencesKey("large_font_enabled")
        val ILMIHAL_FONT_SIZE_SP = intPreferencesKey("ilmihal_font_size_sp")
        val LAST_SYNC_EPOCH_MS = longPreferencesKey("last_sync_epoch_ms")
        val NEXT_YEAR_WARNING = stringPreferencesKey("next_year_warning")
    }

    val settingsFlow: Flow<UserSettings> = context.userSettingsDataStore.data.map { prefs ->
        val consent = when (prefs[Keys.ALADHAN_CONSENT_STATE]) {
            "granted" -> true
            "denied" -> false
            else -> null
        }
        UserSettings(
            staticPagesBaseUrl = prefs[Keys.STATIC_PAGES_BASE_URL].orEmpty().trim(),
            alAdhanConsent = consent,
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            themePalette = ThemePalette.fromKey(prefs[Keys.THEME_PALETTE]),
            largeFontEnabled = prefs[Keys.LARGE_FONT_ENABLED] ?: false,
            ilmihalFontSizeSp = (prefs[Keys.ILMIHAL_FONT_SIZE_SP] ?: 16).coerceIn(14, 24),
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_EPOCH_MS] ?: 0L,
            nextYearWarning = prefs[Keys.NEXT_YEAR_WARNING]?.takeIf { it.isNotBlank() },
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setStaticPagesBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.STATIC_PAGES_BASE_URL] = cleaned
        }
    }

    suspend fun setAlAdhanConsent(granted: Boolean) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.ALADHAN_CONSENT_STATE] = if (granted) "granted" else "denied"
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.key
        }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.THEME_PALETTE] = palette.key
        }
    }

    suspend fun setLargeFontEnabled(enabled: Boolean) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.LARGE_FONT_ENABLED] = enabled
        }
    }

    suspend fun setIlmihalFontSizeSp(sizeSp: Int) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.ILMIHAL_FONT_SIZE_SP] = sizeSp.coerceIn(14, 24)
        }
    }

    suspend fun recordSyncTimestamp(epochMs: Long) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_EPOCH_MS] = epochMs
        }
    }

    suspend fun setNextYearWarning(message: String?) {
        context.userSettingsDataStore.edit { prefs ->
            if (message.isNullOrBlank()) {
                prefs.remove(Keys.NEXT_YEAR_WARNING)
            } else {
                prefs[Keys.NEXT_YEAR_WARNING] = message
            }
        }
    }
}
