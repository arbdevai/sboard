package com.sahalos.sboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeKeyLabelsTest {

    @Test
    fun functionLabel_stablePerRoleNotDisplayLabel() {
        assertEquals("shift", ThemeKeyLabels.functionLabel(KeyType.SHIFT))
        assertEquals("backspace", ThemeKeyLabels.functionLabel(KeyType.BACKSPACE))
        // "?123", "ABC", "123", dan halaman simbol kedua peran yang sama.
        assertEquals("sym", ThemeKeyLabels.functionLabel(KeyType.SYM))
        assertEquals("sym", ThemeKeyLabels.functionLabel(KeyType.SYM_PAGE_2))
        assertEquals("emoji", ThemeKeyLabels.functionLabel(KeyType.EMOJI))
        assertEquals("enter", ThemeKeyLabels.functionLabel(KeyType.ACTION))
        // Spasi lewat spaceIconAsset, bukan label peta.
        assertNull(ThemeKeyLabels.functionLabel(KeyType.SPACE))
        assertNull(ThemeKeyLabels.functionLabel(KeyType.CHARACTER))
        assertNull(ThemeKeyLabels.functionLabel(KeyType.SPACER))
    }

    @Test
    fun mapValue_characterUsesDisplayLabelFunctionUsesRoleLabel() {
        val colors = mapOf(
            "q" to 1L,
            "shift" to 2L,
            "backspace" to 3L,
            "sym" to 4L,
            "emoji" to 5L,
            "enter" to 6L
        )
        assertEquals(1L, ThemeKeyLabels.mapValue(colors, KeyType.CHARACTER, "Q"))
        // Label tampil fungsi berubah antar mode; label peran tetap cocok.
        assertEquals(2L, ThemeKeyLabels.mapValue(colors, KeyType.SHIFT, "SHIFT"))
        assertEquals(3L, ThemeKeyLabels.mapValue(colors, KeyType.BACKSPACE, "DEL"))
        assertEquals(4L, ThemeKeyLabels.mapValue(colors, KeyType.SYM, "?123"))
        assertEquals(4L, ThemeKeyLabels.mapValue(colors, KeyType.SYM, "ABC"))
        assertEquals(4L, ThemeKeyLabels.mapValue(colors, KeyType.SYM_PAGE_2, "=\\<"))
        assertEquals(5L, ThemeKeyLabels.mapValue(colors, KeyType.EMOJI, "EMOJI"))
        assertEquals(6L, ThemeKeyLabels.mapValue(colors, KeyType.ACTION, "ENTER"))
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.SPACE, "SPACE"))
    }

    @Test
    fun mapValue_enterFallsBackToActionAliasAndEnterWins() {
        val aliasOnly = mapOf("action" to 7L)
        assertEquals(7L, ThemeKeyLabels.mapValue(aliasOnly, KeyType.ACTION, "ENTER"))
        val both = mapOf("enter" to 6L, "action" to 7L)
        assertEquals(6L, ThemeKeyLabels.mapValue(both, KeyType.ACTION, "ENTER"))
    }

    @Test
    fun mapValue_unknownFunctionLabelIsSafelyIgnored() {
        // Label asing tidak ditolak saat import (pola label bebas lama);
        // label itu tidak pernah cocok dengan tombol mana pun.
        val colors = mapOf("tombol_asing" to 9L, "spasi" to 10L)
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.SHIFT, "SHIFT"))
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.BACKSPACE, "DEL"))
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.SYM, "?123"))
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.EMOJI, "EMOJI"))
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.ACTION, "ENTER"))
        assertNull(ThemeKeyLabels.mapValue(colors, KeyType.SPACE, "SPACE"))
        assertFalse(
            ThemeKeyLabels.usesFunctionLabels(
                SboardTheme.OledBlack.copy(keyColorMap = colors)
            )
        )
    }

    @Test
    fun usesFunctionLabels_detectsEveryMapCaseInsensitively() {
        val base = SboardTheme.OledBlack
        assertFalse(ThemeKeyLabels.usesFunctionLabels(base))
        assertFalse(
            ThemeKeyLabels.usesFunctionLabels(base.copy(keyColorMap = mapOf("q" to 1L)))
        )
        assertTrue(
            ThemeKeyLabels.usesFunctionLabels(
                base.copy(keyIconMap = mapOf("backspace" to "ikon_hapus"))
            )
        )
        assertTrue(
            ThemeKeyLabels.usesFunctionLabels(
                base.copy(keyColorMap = mapOf("Shift" to 1L))
            )
        )
        assertTrue(
            ThemeKeyLabels.usesFunctionLabels(
                base.copy(keyTextColorMap = mapOf("emoji" to 1L))
            )
        )
        assertTrue(
            ThemeKeyLabels.usesFunctionLabels(
                base.copy(keyGradientMap = mapOf("action" to listOf(1L, 2L)))
            )
        )
    }
}
