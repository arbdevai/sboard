package com.sahalos.sboard.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ThemeCardActionsTest {

    @Test
    fun builtInTheme_canExportButNeverDelete() {
        val actions = themeCardActions(isBuiltIn = true)
        assertEquals(listOf(ThemeCardAction.EXPORT), actions)
        assertFalse(ThemeCardAction.DELETE in actions)
    }

    @Test
    fun importedTheme_canExportAndDelete() {
        val actions = themeCardActions(isBuiltIn = false)
        assertEquals(
            listOf(ThemeCardAction.EXPORT, ThemeCardAction.DELETE),
            actions
        )
    }
}
