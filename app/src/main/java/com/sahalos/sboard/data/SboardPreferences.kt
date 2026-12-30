package com.sahalos.sboard.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "sboard_settings")

class SboardPreferences(private val context: Context) {

    private val backupPrefs = context.getSharedPreferences("sboard_prefs_backup", Context.MODE_PRIVATE)

    companion object {
        val KEY_BOTTOM_PADDING = intPreferencesKey("bottom_padding_dp")
        val KEY_KEYBOARD_HEIGHT = floatPreferencesKey("keyboard_height_ratio")
        // Ukuran terpisah per orientasi (v1.0.35): satu nilai bersama membuat
        // resize di lanskap ikut mengecilkan potret. KEY_*_LANDSCAPE kosong
        // berarti "pakai nilai potret" (migrasi: nilai lama langsung berlaku
        // untuk kedua orientasi sampai pengguna mengubah salah satunya).
        val KEY_BOTTOM_PADDING_LANDSCAPE = intPreferencesKey("bottom_padding_dp_landscape")
        val KEY_KEYBOARD_HEIGHT_LANDSCAPE = floatPreferencesKey("keyboard_height_ratio_landscape")
        val KEY_LONG_PRESS_DELAY = longPreferencesKey("long_press_delay_ms")
        val KEY_LONG_PRESS_SYMBOLS = booleanPreferencesKey("long_press_symbols")
        val KEY_SMALL_LONG_PRESS_DIGITS = booleanPreferencesKey("small_long_press_digits")
        val KEY_VIBRATION = booleanPreferencesKey("enable_vibration")
        val KEY_VIBRATION_STRENGTH = intPreferencesKey("vibration_strength")
        val KEY_THEME_ID = stringPreferencesKey("theme_id")
        val KEY_PASSIVE_SUGGESTIONS = booleanPreferencesKey("passive_suggestions")
        val KEY_KEY_POPUP_PREVIEW = booleanPreferencesKey("enable_key_popup_preview")
        val KEY_SPACEBAR_CURSOR_GLIDE = booleanPreferencesKey("enable_spacebar_cursor_glide")
        val KEY_CLIPBOARD_HISTORY = booleanPreferencesKey("enable_clipboard_history")
        val KEY_RECENT_EMOJIS = stringPreferencesKey("recent_emojis")
        val KEY_ENABLE_NUMBER_ROW = booleanPreferencesKey("enable_number_row")
        val KEY_SAVED_EMAILS = stringPreferencesKey("saved_emails")
        // Lapisan latar pribadi (v1.0.59). Berkas gambarnya sendiri ada di
        // filesDir/keyboard_background; preferensi hanya menyimpan keadaan
        // + nilai slider, bukan gambarnya.
        val KEY_KEYBOARD_BACKGROUND_HAS_IMAGE =
            booleanPreferencesKey("keyboard_background_has_image")
        val KEY_KEYBOARD_BACKGROUND_VERSION =
            longPreferencesKey("keyboard_background_version")
        val KEY_KEYBOARD_BACKGROUND_OPACITY =
            intPreferencesKey("keyboard_background_opacity_percent")
        val KEY_KEYBOARD_BACKGROUND_KEY_TRANSPARENCY =
            intPreferencesKey("keyboard_background_key_transparency_percent")
        val KEY_KEYBOARD_BACKGROUND_DIM =
            intPreferencesKey("keyboard_background_dim_percent")
        val KEY_KEYBOARD_BACKGROUND_FIT =
            stringPreferencesKey("keyboard_background_fit")
        val KEY_KEYBOARD_BACKGROUND_CONFIGURED =
            booleanPreferencesKey("keyboard_background_configured")
    }

    val bottomPaddingDp: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_BOTTOM_PADDING] ?: backupPrefs.getInt("bottom_padding_dp", 0)
    }

    // Lanskap: key khusus dulu, lalu nilai potret, lalu backup, lalu default.
    val bottomPaddingLandscape: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_BOTTOM_PADDING_LANDSCAPE]
            ?: prefs[KEY_BOTTOM_PADDING]
            ?: backupPrefs.getInt(
                "bottom_padding_dp_landscape",
                backupPrefs.getInt("bottom_padding_dp", 0)
            )
    }

    val keyboardHeightRatio: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[KEY_KEYBOARD_HEIGHT] ?: backupPrefs.getFloat("keyboard_height_ratio", 1.0f)
    }

    // Lanskap: key khusus dulu, lalu nilai potret, lalu backup, lalu default.
    val keyboardHeightRatioLandscape: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[KEY_KEYBOARD_HEIGHT_LANDSCAPE]
            ?: prefs[KEY_KEYBOARD_HEIGHT]
            ?: backupPrefs.getFloat(
                "keyboard_height_ratio_landscape",
                backupPrefs.getFloat("keyboard_height_ratio", 1.0f)
            )
    }

    val longPressDelayMs: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_LONG_PRESS_DELAY] ?: backupPrefs.getLong("long_press_delay_ms", 300L)
    }

    val enableLongPressSymbols: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_LONG_PRESS_SYMBOLS] ?: backupPrefs.getBoolean("long_press_symbols", true)
    }

    // Default menyala (v1.0.61): angka tekan lama terkirim superscript
    // kecil (²), sesuai klarifikasi user. Matikan untuk angka normal (2).
    val enableSmallLongPressDigits: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_SMALL_LONG_PRESS_DIGITS]
            ?: backupPrefs.getBoolean("small_long_press_digits", true)
    }

    val enableVibration: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_VIBRATION] ?: backupPrefs.getBoolean("enable_vibration", true)
    }

    val vibrationStrength: Flow<Int> = context.dataStore.data.map { prefs ->
        VibrationStrength.sanitize(
            prefs[KEY_VIBRATION_STRENGTH]
                ?: backupPrefs.getInt("vibration_strength", VibrationStrength.DEFAULT)
        )
    }

    val themeId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_THEME_ID] ?: backupPrefs.getString("theme_id", "oled_black") ?: "oled_black"
    }

    val enablePassiveSuggestions: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_PASSIVE_SUGGESTIONS] ?: backupPrefs.getBoolean("passive_suggestions", true)
    }

    val enableKeyPopupPreview: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_KEY_POPUP_PREVIEW] ?: backupPrefs.getBoolean("enable_key_popup_preview", true)
    }

    val enableSpacebarCursorGlide: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_SPACEBAR_CURSOR_GLIDE] ?: backupPrefs.getBoolean("enable_spacebar_cursor_glide", true)
    }

    val enableClipboardHistory: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_CLIPBOARD_HISTORY] ?: backupPrefs.getBoolean("enable_clipboard_history", true)
    }

    val enableNumberRow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_ENABLE_NUMBER_ROW] ?: backupPrefs.getBoolean("enable_number_row", true)
    }

    val recentEmojis: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_RECENT_EMOJIS] ?: backupPrefs.getString("recent_emojis", "") ?: ""
        if (raw.isEmpty()) emptyList() else raw.split("\u0001")
    }

    val savedEmails: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_EMAILS] ?: backupPrefs.getString("saved_emails", "") ?: ""
        if (raw.isEmpty()) emptyList() else raw.split("\u0001")
    }

    val keyboardBackground: Flow<KeyboardBackgroundSettings> =
        context.dataStore.data.map { prefs ->
            KeyboardBackgroundSettings(
                hasImage = prefs[KEY_KEYBOARD_BACKGROUND_HAS_IMAGE]
                    ?: backupPrefs.getBoolean("keyboard_background_has_image", false),
                imageVersion = prefs[KEY_KEYBOARD_BACKGROUND_VERSION]
                    ?: backupPrefs.getLong("keyboard_background_version", 0L),
                imageOpacityPercent = prefs[KEY_KEYBOARD_BACKGROUND_OPACITY]
                    ?: backupPrefs.getInt(
                        "keyboard_background_opacity_percent",
                        KeyboardBackgroundSettings.DEFAULT_IMAGE_OPACITY_PERCENT
                    ),
                keyTransparencyPercent = prefs[KEY_KEYBOARD_BACKGROUND_KEY_TRANSPARENCY]
                    ?: backupPrefs.getInt(
                        "keyboard_background_key_transparency_percent",
                        KeyboardBackgroundSettings.DEFAULT_KEY_TRANSPARENCY_PERCENT
                    ),
                dimPercent = prefs[KEY_KEYBOARD_BACKGROUND_DIM]
                    ?: backupPrefs.getInt(
                        "keyboard_background_dim_percent",
                        KeyboardBackgroundSettings.DEFAULT_DIM_PERCENT
                    ),
                fit = KeyboardBackgroundFit.fromStorage(
                    prefs[KEY_KEYBOARD_BACKGROUND_FIT]
                        ?: backupPrefs.getString("keyboard_background_fit", null)
                ),
                configured = prefs[KEY_KEYBOARD_BACKGROUND_CONFIGURED]
                    ?: backupPrefs.getBoolean("keyboard_background_configured", false)
            ).sanitized()
        }

    suspend fun setBottomPaddingDp(dp: Int) {
        backupPrefs.edit().putInt("bottom_padding_dp", dp).apply()
        context.dataStore.edit { it[KEY_BOTTOM_PADDING] = dp }
    }

    suspend fun setBottomPaddingLandscapeDp(dp: Int) {
        backupPrefs.edit().putInt("bottom_padding_dp_landscape", dp).apply()
        context.dataStore.edit { it[KEY_BOTTOM_PADDING_LANDSCAPE] = dp }
    }

    suspend fun setKeyboardHeightRatio(ratio: Float) {
        backupPrefs.edit().putFloat("keyboard_height_ratio", ratio).apply()
        context.dataStore.edit { it[KEY_KEYBOARD_HEIGHT] = ratio }
    }

    suspend fun setKeyboardHeightRatioLandscape(ratio: Float) {
        backupPrefs.edit().putFloat("keyboard_height_ratio_landscape", ratio).apply()
        context.dataStore.edit { it[KEY_KEYBOARD_HEIGHT_LANDSCAPE] = ratio }
    }

    suspend fun setLongPressDelayMs(delay: Long) {
        backupPrefs.edit().putLong("long_press_delay_ms", delay).apply()
        context.dataStore.edit { it[KEY_LONG_PRESS_DELAY] = delay }
    }

    suspend fun setEnableLongPressSymbols(enabled: Boolean) {
        backupPrefs.edit().putBoolean("long_press_symbols", enabled).apply()
        context.dataStore.edit { it[KEY_LONG_PRESS_SYMBOLS] = enabled }
    }

    suspend fun setEnableSmallLongPressDigits(enabled: Boolean) {
        backupPrefs.edit().putBoolean("small_long_press_digits", enabled).apply()
        context.dataStore.edit { it[KEY_SMALL_LONG_PRESS_DIGITS] = enabled }
    }

    suspend fun setEnableVibration(enabled: Boolean) {
        backupPrefs.edit().putBoolean("enable_vibration", enabled).apply()
        context.dataStore.edit { it[KEY_VIBRATION] = enabled }
    }

    suspend fun setVibrationStrength(level: Int) {
        val sanitized = VibrationStrength.sanitize(level)
        backupPrefs.edit().putInt("vibration_strength", sanitized).apply()
        context.dataStore.edit { it[KEY_VIBRATION_STRENGTH] = sanitized }
    }

    suspend fun setThemeId(themeId: String) {
        backupPrefs.edit().putString("theme_id", themeId).apply()
        context.dataStore.edit { it[KEY_THEME_ID] = themeId }
    }

    suspend fun setEnablePassiveSuggestions(enabled: Boolean) {
        backupPrefs.edit().putBoolean("passive_suggestions", enabled).apply()
        context.dataStore.edit { it[KEY_PASSIVE_SUGGESTIONS] = enabled }
    }

    suspend fun setEnableKeyPopupPreview(enabled: Boolean) {
        backupPrefs.edit().putBoolean("enable_key_popup_preview", enabled).apply()
        context.dataStore.edit { it[KEY_KEY_POPUP_PREVIEW] = enabled }
    }

    suspend fun setEnableSpacebarCursorGlide(enabled: Boolean) {
        backupPrefs.edit().putBoolean("enable_spacebar_cursor_glide", enabled).apply()
        context.dataStore.edit { it[KEY_SPACEBAR_CURSOR_GLIDE] = enabled }
    }

    suspend fun setEnableClipboardHistory(enabled: Boolean) {
        backupPrefs.edit().putBoolean("enable_clipboard_history", enabled).apply()
        context.dataStore.edit { it[KEY_CLIPBOARD_HISTORY] = enabled }
    }

    suspend fun setEnableNumberRow(enabled: Boolean) {
        backupPrefs.edit().putBoolean("enable_number_row", enabled).apply()
        context.dataStore.edit { it[KEY_ENABLE_NUMBER_ROW] = enabled }
    }

    suspend fun addRecentEmoji(emoji: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_RECENT_EMOJIS] ?: backupPrefs.getString("recent_emojis", "") ?: "")
                .split("\u0001")
                .filter { it.isNotEmpty() && it != emoji }
                .toMutableList()
            current.add(0, emoji)
            val joined = current.take(36).joinToString("\u0001")
            backupPrefs.edit().putString("recent_emojis", joined).apply()
            prefs[KEY_RECENT_EMOJIS] = joined
        }
    }

    suspend fun addSavedEmail(email: String) {
        val trimmed = email.trim().lowercase()
        if (!trimmed.contains('@') || !trimmed.contains('.') || trimmed.length < 5) return
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_SAVED_EMAILS] ?: backupPrefs.getString("saved_emails", "") ?: "")
                .split("\u0001")
                .filter { it.isNotEmpty() && it != trimmed }
                .toMutableList()
            current.add(0, trimmed)
            val joined = current.take(8).joinToString("\u0001")
            backupPrefs.edit().putString("saved_emails", joined).apply()
            prefs[KEY_SAVED_EMAILS] = joined
        }
    }

    /** Simpan nilai slider/fit latar; perubahan pengguna menandai configured. */
    suspend fun setKeyboardBackgroundControls(
        imageOpacityPercent: Int,
        keyTransparencyPercent: Int,
        dimPercent: Int,
        fit: KeyboardBackgroundFit
    ) {
        val safe = KeyboardBackgroundSettings(
            imageOpacityPercent = imageOpacityPercent,
            keyTransparencyPercent = keyTransparencyPercent,
            dimPercent = dimPercent,
            fit = fit
        ).sanitized()
        backupPrefs.edit()
            .putInt("keyboard_background_opacity_percent", safe.imageOpacityPercent)
            .putInt(
                "keyboard_background_key_transparency_percent",
                safe.keyTransparencyPercent
            )
            .putInt("keyboard_background_dim_percent", safe.dimPercent)
            .putString("keyboard_background_fit", safe.fit.storageValue)
            .putBoolean("keyboard_background_configured", true)
            .apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_KEYBOARD_BACKGROUND_OPACITY] = safe.imageOpacityPercent
            prefs[KEY_KEYBOARD_BACKGROUND_KEY_TRANSPARENCY] =
                safe.keyTransparencyPercent
            prefs[KEY_KEYBOARD_BACKGROUND_DIM] = safe.dimPercent
            prefs[KEY_KEYBOARD_BACKGROUND_FIT] = safe.fit.storageValue
            prefs[KEY_KEYBOARD_BACKGROUND_CONFIGURED] = true
        }
    }

    /**
     * Tandai gambar baru terpasang. Pemasangan pertama yang belum pernah
     * dikonfigurasi memakai default mockup (90/45/20, penuhi layar);
     * penggantian gambar mempertahankan nilai yang sudah dipilih.
     */
    suspend fun setKeyboardBackgroundInstalled(imageVersion: Long, resetToDefaults: Boolean) {
        val editor = backupPrefs.edit()
            .putBoolean("keyboard_background_has_image", true)
            .putLong("keyboard_background_version", imageVersion)
        if (resetToDefaults) {
            editor
                .putInt(
                    "keyboard_background_opacity_percent",
                    KeyboardBackgroundSettings.DEFAULT_IMAGE_OPACITY_PERCENT
                )
                .putInt(
                    "keyboard_background_key_transparency_percent",
                    KeyboardBackgroundSettings.DEFAULT_KEY_TRANSPARENCY_PERCENT
                )
                .putInt(
                    "keyboard_background_dim_percent",
                    KeyboardBackgroundSettings.DEFAULT_DIM_PERCENT
                )
                .putString(
                    "keyboard_background_fit",
                    KeyboardBackgroundFit.FILL.storageValue
                )
        }
        editor.apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_KEYBOARD_BACKGROUND_HAS_IMAGE] = true
            prefs[KEY_KEYBOARD_BACKGROUND_VERSION] = imageVersion
            if (resetToDefaults) {
                prefs[KEY_KEYBOARD_BACKGROUND_OPACITY] =
                    KeyboardBackgroundSettings.DEFAULT_IMAGE_OPACITY_PERCENT
                prefs[KEY_KEYBOARD_BACKGROUND_KEY_TRANSPARENCY] =
                    KeyboardBackgroundSettings.DEFAULT_KEY_TRANSPARENCY_PERCENT
                prefs[KEY_KEYBOARD_BACKGROUND_DIM] =
                    KeyboardBackgroundSettings.DEFAULT_DIM_PERCENT
                prefs[KEY_KEYBOARD_BACKGROUND_FIT] =
                    KeyboardBackgroundFit.FILL.storageValue
            }
        }
    }

    /** Hapus keadaan gambar; nilai slider dipertahankan untuk gambar berikutnya. */
    suspend fun setKeyboardBackgroundRemoved(imageVersion: Long) {
        backupPrefs.edit()
            .putBoolean("keyboard_background_has_image", false)
            .putLong("keyboard_background_version", imageVersion)
            .apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_KEYBOARD_BACKGROUND_HAS_IMAGE] = false
            prefs[KEY_KEYBOARD_BACKGROUND_VERSION] = imageVersion
        }
    }
}
