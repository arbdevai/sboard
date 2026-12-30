package com.sahalos.sboard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LongPressDigitTest {

    @Test
    fun enabled_mapsEveryDigitToSuperscript() {
        val expected = listOf("¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹", "⁰")
        val actual = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            .map { LongPressDigit.resolve(it, smallDigitsEnabled = true) }
        assertEquals(expected, actual)
    }

    @Test
    fun disabled_keepsNormalDigits() {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { digit ->
            assertEquals(digit, LongPressDigit.resolve(digit, smallDigitsEnabled = false))
        }
    }

    @Test
    fun symbolsAndOtherLabels_areUnchanged() {
        listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "-", "+", "/", "12", "")
            .forEach { label ->
                assertEquals(label, LongPressDigit.resolve(label, smallDigitsEnabled = true))
                assertEquals(label, LongPressDigit.resolve(label, smallDigitsEnabled = false))
            }
        assertNull(LongPressDigit.resolve(null, smallDigitsEnabled = true))
        assertNull(LongPressDigit.resolve(null, smallDigitsEnabled = false))
    }

    @Test
    fun numberRowSecondary_enabledIsSuperscript_disabledIsNull() {
        assertEquals("²", LongPressDigit.numberRowSecondary("2", smallDigitsEnabled = true))
        assertEquals("⁰", LongPressDigit.numberRowSecondary("0", smallDigitsEnabled = true))
        assertNull(LongPressDigit.numberRowSecondary("2", smallDigitsEnabled = false))
        assertNull(LongPressDigit.numberRowSecondary("q", smallDigitsEnabled = true))
    }

    @Test
    fun originalDigit_reversesSuperscriptOnly() {
        assertEquals("2", LongPressDigit.originalDigit("²"))
        assertEquals("0", LongPressDigit.originalDigit("⁰"))
        assertNull(LongPressDigit.originalDigit("2"))
        assertNull(LongPressDigit.originalDigit("!"))
        assertNull(LongPressDigit.originalDigit(null))
    }
}
