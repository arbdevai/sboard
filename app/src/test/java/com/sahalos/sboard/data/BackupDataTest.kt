package com.sahalos.sboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupDataTest {

    @Test
    fun roundTrip_preservesEverything() {
        val backup = SboardBackup(
            formatVersion = SboardBackup.CURRENT_FORMAT_VERSION,
            appVersion = "1.0.35",
            settings = BackupSettings(
                keyboardHeightRatio = 0.9f,
                keyboardHeightRatioLandscape = 0.8f,
                bottomPaddingDp = 4,
                bottomPaddingDpLandscape = 2,
                themeId = "oled_black",
                smallLongPressDigits = false,
                keyboardBackgroundOpacityPercent = 80,
                keyboardBackgroundKeyTransparencyPercent = 35,
                keyboardBackgroundDimPercent = 25,
                keyboardBackgroundFit = "fit"
            ),
            words = listOf(BackupWord("halo", 5, 123L)),
            shortcuts = listOf(BackupShortcut("akunpro", "Akun Pro")),
            clips = listOf(BackupClip("teks", 456L, isPinned = true))
        )
        val restored = BackupManager.parseBackup(BackupManager.encodeBackup(backup))
        assertEquals(backup, restored)
    }

    @Test
    fun unknownKeys_areIgnoredForForwardCompatibility() {
        val json = """{"formatVersion":1,"settings":{},"futureField":"x","words":[]}"""
        val restored = BackupManager.parseBackup(json)
        assertEquals(1, restored.formatVersion)
    }

    @Test
    fun unknownFormatVersion_isRejected() {
        val json = """{"formatVersion":99,"settings":{}}"""
        assertThrows(IllegalArgumentException::class.java) {
            BackupManager.parseBackup(json)
        }
    }
}
