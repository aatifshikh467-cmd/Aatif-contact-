package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaperId
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.ThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aatifDataStore: DataStore<Preferences> by preferencesDataStore(name = "aatif_connect_prefs")

data class LocalAppPreferences(
    val themeConfig: ThemeConfig = ThemeConfig(),
    val languageCode: String = "en",
    val fingerprintEnabled: Boolean = false,
    val autoLockSeconds: Long = 60L,
    val hideMessagePreviews: Boolean = false,
    val screenshotProtection: Boolean = false,
    val disappearingDefault: Boolean = false,
    val nearbyInvisible: Boolean = false,
    val notifyMessageSounds: Boolean = true,
    val notifyCallSounds: Boolean = true,
    val notifyVibration: Boolean = true,
    val adsEnabled: Boolean = false,
    val adsTestMode: Boolean = true,
    val adsConsentGranted: Boolean = false,
    val bannerAdUnitId: String = "ca-app-pub-3940256099942544/6300978111",
    val turnServerUrl: String = "",
    val turnUsername: String = "",
    val turnPassword: String = ""
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val ACCENT = stringPreferencesKey("accent_preset")
        val AMOLED = booleanPreferencesKey("amoled_override")
        val WALLPAPER = stringPreferencesKey("wallpaper_id")
        val BUBBLE = stringPreferencesKey("bubble_style")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val LANGUAGE = stringPreferencesKey("language_code")
        val FINGERPRINT = booleanPreferencesKey("fingerprint_enabled")
        val AUTO_LOCK_SEC = longPreferencesKey("auto_lock_seconds")
        val HIDE_PREVIEWS = booleanPreferencesKey("hide_message_previews")
        val SCREENSHOT_PROT = booleanPreferencesKey("screenshot_protection")
        val DISAPPEARING_DEF = booleanPreferencesKey("disappearing_default")
        val NEARBY_INVISIBLE = booleanPreferencesKey("nearby_invisible")
        val NOTIFY_MSG = booleanPreferencesKey("notify_msg_sounds")
        val NOTIFY_CALL = booleanPreferencesKey("notify_call_sounds")
        val NOTIFY_VIBRATE = booleanPreferencesKey("notify_vibrate")
        val ADS_ENABLED = booleanPreferencesKey("ads_enabled")
        val ADS_TEST_MODE = booleanPreferencesKey("ads_test_mode")
        val ADS_CONSENT = booleanPreferencesKey("ads_consent")
        val BANNER_UNIT_ID = stringPreferencesKey("banner_unit_id")
        val TURN_URL = stringPreferencesKey("turn_server_url")
        val TURN_USER = stringPreferencesKey("turn_username")
        val TURN_PASS = stringPreferencesKey("turn_password")
    }

    val preferencesFlow: Flow<LocalAppPreferences> = context.aatifDataStore.data.map { p ->
        val themeId = AppThemeId.entries.firstOrNull { it.name == p[Keys.THEME_ID] } ?: AppThemeId.MIDNIGHT_NAVY
        val accent = p[Keys.ACCENT]?.let { name -> AccentPreset.entries.firstOrNull { it.name == name } }
        val wallpaper = ChatWallpaperId.entries.firstOrNull { it.name == p[Keys.WALLPAPER] } ?: ChatWallpaperId.NAVY_LATTICE
        val bubble = BubbleStyle.entries.firstOrNull { it.name == p[Keys.BUBBLE] } ?: BubbleStyle.ROUNDED
        val font = FontScaleOption.entries.firstOrNull { it.name == p[Keys.FONT_SCALE] } ?: FontScaleOption.MEDIUM
        LocalAppPreferences(
            themeConfig = ThemeConfig(
                themeId = themeId,
                accentOverride = accent,
                amoledOverride = p[Keys.AMOLED] ?: false,
                wallpaperId = wallpaper,
                bubbleStyle = bubble,
                fontScale = font
            ),
            languageCode = p[Keys.LANGUAGE] ?: "en",
            fingerprintEnabled = p[Keys.FINGERPRINT] ?: false,
            autoLockSeconds = p[Keys.AUTO_LOCK_SEC] ?: 60L,
            hideMessagePreviews = p[Keys.HIDE_PREVIEWS] ?: false,
            screenshotProtection = p[Keys.SCREENSHOT_PROT] ?: false,
            disappearingDefault = p[Keys.DISAPPEARING_DEF] ?: false,
            nearbyInvisible = p[Keys.NEARBY_INVISIBLE] ?: false,
            notifyMessageSounds = p[Keys.NOTIFY_MSG] ?: true,
            notifyCallSounds = p[Keys.NOTIFY_CALL] ?: true,
            notifyVibration = p[Keys.NOTIFY_VIBRATE] ?: true,
            adsEnabled = p[Keys.ADS_ENABLED] ?: false,
            adsTestMode = p[Keys.ADS_TEST_MODE] ?: true,
            adsConsentGranted = p[Keys.ADS_CONSENT] ?: false,
            bannerAdUnitId = p[Keys.BANNER_UNIT_ID] ?: "ca-app-pub-3940256099942544/6300978111",
            turnServerUrl = p[Keys.TURN_URL] ?: "",
            turnUsername = p[Keys.TURN_USER] ?: "",
            turnPassword = p[Keys.TURN_PASS] ?: ""
        )
    }

    suspend fun updateTheme(themeId: AppThemeId) {
        context.aatifDataStore.edit { it[Keys.THEME_ID] = themeId.name }
    }

    suspend fun updateAccent(preset: AccentPreset?) {
        context.aatifDataStore.edit {
            if (preset == null) it.remove(Keys.ACCENT) else it[Keys.ACCENT] = preset.name
        }
    }

    suspend fun updateAmoled(enabled: Boolean) {
        context.aatifDataStore.edit { it[Keys.AMOLED] = enabled }
    }

    suspend fun updateWallpaper(wallpaper: ChatWallpaperId) {
        context.aatifDataStore.edit { it[Keys.WALLPAPER] = wallpaper.name }
    }

    suspend fun updateBubbleStyle(style: BubbleStyle) {
        context.aatifDataStore.edit { it[Keys.BUBBLE] = style.name }
    }

    suspend fun updateFontScale(scale: FontScaleOption) {
        context.aatifDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun updateLanguage(code: String) {
        context.aatifDataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun updateSecurity(
        fingerprint: Boolean,
        autoLockSeconds: Long,
        hidePreviews: Boolean,
        screenshotProtection: Boolean,
        disappearingDefault: Boolean
    ) {
        context.aatifDataStore.edit {
            it[Keys.FINGERPRINT] = fingerprint
            it[Keys.AUTO_LOCK_SEC] = autoLockSeconds
            it[Keys.HIDE_PREVIEWS] = hidePreviews
            it[Keys.SCREENSHOT_PROT] = screenshotProtection
            it[Keys.DISAPPEARING_DEF] = disappearingDefault
        }
    }

    suspend fun updateNearbyInvisible(invisible: Boolean) {
        context.aatifDataStore.edit { it[Keys.NEARBY_INVISIBLE] = invisible }
    }

    suspend fun updateNotifications(msgSound: Boolean, callSound: Boolean, vibrate: Boolean) {
        context.aatifDataStore.edit {
            it[Keys.NOTIFY_MSG] = msgSound
            it[Keys.NOTIFY_CALL] = callSound
            it[Keys.NOTIFY_VIBRATE] = vibrate
        }
    }

    suspend fun updateAdMob(enabled: Boolean, testMode: Boolean, consent: Boolean, bannerUnitId: String) {
        context.aatifDataStore.edit {
            it[Keys.ADS_ENABLED] = enabled
            it[Keys.ADS_TEST_MODE] = testMode
            it[Keys.ADS_CONSENT] = consent
            it[Keys.BANNER_UNIT_ID] = bannerUnitId.trim()
        }
    }

    suspend fun updateTurnServer(url: String, user: String, pass: String) {
        context.aatifDataStore.edit {
            it[Keys.TURN_URL] = url.trim()
            it[Keys.TURN_USER] = user.trim()
            it[Keys.TURN_PASS] = pass
        }
    }
}
