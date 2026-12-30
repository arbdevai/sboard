package com.sahalos.sboard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyLayoutProviderTest {

    @Test
    fun numberRowOn_qwertyRowCarriesSpecialCharacters() {
        val rows = KeyLayoutProvider.getQwertyRows(hasDedicatedNumberRow = true)
        val row1 = rows[0]
        assertEquals(
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            row1.map { it.primaryLabel }
        )
        assertEquals(
            listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")"),
            row1.map { it.secondaryLabel }
        )
    }

    @Test
    fun numberRowOff_qwertyRowCarriesDigits() {
        val rows = KeyLayoutProvider.getQwertyRows(hasDedicatedNumberRow = false)
        assertEquals(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            rows[0].map { it.secondaryLabel }
        )
    }

    @Test
    fun numberRow_tapIsNormalDigits_longPressIsSuperscriptWhenEnabled() {
        val row = KeyLayoutProvider.getNumberRow(smallLongPressDigitsEnabled = true)
        assertEquals(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            row.map { it.primaryLabel }
        )
        assertEquals(
            listOf("¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹", "⁰"),
            row.map { it.secondaryLabel }
        )
    }

    @Test
    fun numberRow_switchOff_longPressDoesNothing() {
        val row = KeyLayoutProvider.getNumberRow(smallLongPressDigitsEnabled = false)
        assertEquals(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            row.map { it.primaryLabel }
        )
        assertTrue(row.all { it.secondaryLabel == null })
    }

    @Test
    fun symbolsPage_containsEqualsBetweenMinusAndPlus() {
        val rows = KeyLayoutProvider.getSymbolsRows()
        val labels = rows[1].map { it.primaryLabel }
        val minus = labels.indexOf("-")
        val equals = labels.indexOf("=")
        val plus = labels.indexOf("+")
        assertTrue(minus >= 0 && equals > minus && plus > equals)
    }
}
