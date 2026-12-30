package com.sahalos.sboard.data

import android.content.Context
import com.sahalos.sboard.BuildConfig
import com.sahalos.sboard.clipboard.SboardClipboardManager
import com.sahalos.sboard.core.PassiveSuggestionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Cadangan & pulihkan (v1.0.35): kamus yang dipelajari, pintasan teks, klip,
 * dan semua pengaturan — dalam satu berkas JSON yang dipilih pengguna lewat
 * Storage Access Framework. Tidak ada server, tidak ada akun: berkasnya milik
 * pengguna, bisa disimpan di mana saja dan dipulihkan di HP lain.
 *
 * Impor bersifat GABUNG, bukan ganti: data yang sudah ada dipertahankan,
 * frekuensi kata mengambil nilai terbesar.
 */
@Serializable
data class BackupWord(
    val word: String,
    val frequency: Int,
    val lastUsed: Long
)

@Serializable
data class BackupShortcut(
    val shortcut: String,
    val expansion: String
)

@Serializable
data class BackupClip(
    val text: String,
    val timestamp: Long,
    val isPinned: Boolean
)

@Serializable
data class BackupSettings(
    val keyboardHeightRatio: Float = 1.0f,
    val keyboardHeightRatioLandscape: Float? = null,
    val bottomPaddingDp: Int = 0,
    val bottomPaddingDpLandscape: Int? = null,
    val longPressDelayMs: Long = 300L,
    val longPressSymbols: Boolean = true,
    // Null = cadangan lama sebelum angka tekan lama kecil (v1.0.61),
    // jangan ubah nilai sekarang saat memulihkan cadangan lama.
    val smallLongPressDigits: Boolean? = null,
    val enableVibration: Boolean = true,
    // Null = cadangan lama sebelum pilihan kekuatan getar (v1.0.60),
    // jangan ubah nilai sekarang saat memulihkan cadangan lama.
    val vibrationStrength: Int? = null,
    val themeId: String = "oled_black",
    val passiveSuggestions: Boolean = true,
    val keyPopupPreview: Boolean = true,
    val spacebarCursorGlide: Boolean = true,
    val clipboardHistory: Boolean = true,
    val enableNumberRow: Boolean = true,
    // Nilai kontrol latar pribadi ikut cadangan; berkas gambarnya tidak,
    // supaya JSON tetap kecil dan foto pengguna tidak ikut tersebar.
    // Null = cadangan lama sebelum fitur ini, jangan ubah nilai sekarang.
    val keyboardBackgroundOpacityPercent: Int? = null,
    val keyboardBackgroundKeyTransparencyPercent: Int? = null,
    val keyboardBackgroundDimPercent: Int? = null,
    val keyboardBackgroundFit: String? = null
)

@Serializable
data class SboardBackup(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersion: String = "",
    val settings: BackupSettings = BackupSettings(),
    val words: List<BackupWord> = emptyList(),
    val shortcuts: List<BackupShortcut> = emptyList(),
    val clips: List<BackupClip> = emptyList()
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

data class BackupImportResult(
    val words: Int,
    val shortcuts: Int,
    val clips: Int,
    val settingsApplied: Boolean
)

object BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    /** Decode + validasi versi. Dipakai unit test & impor. */
    fun parseBackup(text: String): SboardBackup {
        val backup = json.decodeFromString<SboardBackup>(text)
        require(backup.formatVersion == SboardBackup.CURRENT_FORMAT_VERSION) {
            "Format cadangan tidak dikenal (versi ${backup.formatVersion})."
        }
        return backup
    }

    fun encodeBackup(backup: SboardBackup): String = json.encodeToString(backup)

    /** Kumpulkan semua data yang bisa dipulihkan menjadi satu string JSON. */
    suspend fun exportBackup(
        preferences: SboardPreferences,
        clipboardManager: SboardClipboardManager
    ): String = withContext(Dispatchers.IO) {
        val keyboardBackground = preferences.keyboardBackground.first()
        val settings = BackupSettings(
            keyboardHeightRatio = preferences.keyboardHeightRatio.first(),
            keyboardHeightRatioLandscape = preferences.keyboardHeightRatioLandscape.first(),
            bottomPaddingDp = preferences.bottomPaddingDp.first(),
            bottomPaddingDpLandscape = preferences.bottomPaddingLandscape.first(),
            longPressDelayMs = preferences.longPressDelayMs.first(),
            longPressSymbols = preferences.enableLongPressSymbols.first(),
            smallLongPressDigits = preferences.enableSmallLongPressDigits.first(),
            enableVibration = preferences.enableVibration.first(),
            vibrationStrength = preferences.vibrationStrength.first(),
            themeId = preferences.themeId.first(),
            passiveSuggestions = preferences.enablePassiveSuggestions.first(),
            keyPopupPreview = preferences.enableKeyPopupPreview.first(),
            spacebarCursorGlide = preferences.enableSpacebarCursorGlide.first(),
            clipboardHistory = preferences.enableClipboardHistory.first(),
            enableNumberRow = preferences.enableNumberRow.first(),
            keyboardBackgroundOpacityPercent =
                keyboardBackground.imageOpacityPercent,
            keyboardBackgroundKeyTransparencyPercent =
                keyboardBackground.keyTransparencyPercent,
            keyboardBackgroundDimPercent =
                keyboardBackground.dimPercent,
            keyboardBackgroundFit =
                keyboardBackground.fit.storageValue
        )
        val words = PassiveSuggestionEngine.getAllWords()
            .map { BackupWord(it.word, it.frequency, it.lastUsed) }
        val shortcuts = PassiveSuggestionEngine.getAllShortcuts()
            .map { BackupShortcut(it.shortcut, it.expansion) }
        // Klip sensitif tidak pernah diekspor (sejak v1.0.34 memang tidak direkam).
        val clips = clipboardManager.clips.value
            .filter { !it.isSensitive }
            .map { BackupClip(it.text, it.timestamp, it.isPinned) }
        encodeBackup(
            SboardBackup(
                formatVersion = SboardBackup.CURRENT_FORMAT_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                settings = settings,
                words = words,
                shortcuts = shortcuts,
                clips = clips
            )
        )
    }

    /**
     * Pulihkan dari JSON cadangan. Gabung (merge), bukan ganti: kata, pintasan,
     * dan klip yang sudah ada dipertahankan; frekuensi kata mengambil nilai
     * terbesar antara yang ada dan yang diimpor.
     */
    suspend fun importBackup(
        text: String,
        preferences: SboardPreferences,
        clipboardManager: SboardClipboardManager
    ): BackupImportResult = withContext(Dispatchers.IO) {
        val backup = parseBackup(text)
        val s = backup.settings
        preferences.setKeyboardHeightRatio(s.keyboardHeightRatio)
        if (s.keyboardHeightRatioLandscape != null) {
            preferences.setKeyboardHeightRatioLandscape(s.keyboardHeightRatioLandscape)
        }
        preferences.setBottomPaddingDp(s.bottomPaddingDp)
        if (s.bottomPaddingDpLandscape != null) {
            preferences.setBottomPaddingLandscapeDp(s.bottomPaddingDpLandscape)
        }
        preferences.setLongPressDelayMs(s.longPressDelayMs)
        preferences.setEnableLongPressSymbols(s.longPressSymbols)
        if (s.smallLongPressDigits != null) {
            preferences.setEnableSmallLongPressDigits(s.smallLongPressDigits)
        }
        preferences.setEnableVibration(s.enableVibration)
        if (s.vibrationStrength != null) {
            preferences.setVibrationStrength(s.vibrationStrength)
        }
        preferences.setThemeId(s.themeId)
        preferences.setEnablePassiveSuggestions(s.passiveSuggestions)
        preferences.setEnableKeyPopupPreview(s.keyPopupPreview)
        preferences.setEnableSpacebarCursorGlide(s.spacebarCursorGlide)
        preferences.setEnableClipboardHistory(s.clipboardHistory)
        preferences.setEnableNumberRow(s.enableNumberRow)
        if (s.keyboardBackgroundOpacityPercent != null &&
            s.keyboardBackgroundKeyTransparencyPercent != null &&
            s.keyboardBackgroundDimPercent != null &&
            s.keyboardBackgroundFit != null
        ) {
            preferences.setKeyboardBackgroundControls(
                imageOpacityPercent = s.keyboardBackgroundOpacityPercent,
                keyTransparencyPercent = s.keyboardBackgroundKeyTransparencyPercent,
                dimPercent = s.keyboardBackgroundDimPercent,
                fit = KeyboardBackgroundFit.fromStorage(s.keyboardBackgroundFit)
            )
        }

        var wordCount = 0
        for (w in backup.words) {
            PassiveSuggestionEngine.importWord(w.word, w.frequency, w.lastUsed)
            wordCount++
        }
        var shortcutCount = 0
        for (sc in backup.shortcuts) {
            PassiveSuggestionEngine.addOrUpdateShortcut(sc.shortcut, sc.expansion)
            shortcutCount++
        }
        // Impor dari yang terlama supaya urutan akhir sama seperti di cadangan
        // (addClip menaruh klip baru paling atas).
        var clipCount = 0
        for (c in backup.clips.sortedBy { it.timestamp }) {
            clipboardManager.addClip(c.text, isPinned = c.isPinned, timestamp = c.timestamp)
            clipCount++
        }
        BackupImportResult(
            words = wordCount,
            shortcuts = shortcutCount,
            clips = clipCount,
            settingsApplied = true
        )
    }
}
