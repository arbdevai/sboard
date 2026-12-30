package com.sahalos.sboard.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class SuggestionsBarTest {

    @Test
    fun stripContent_suggestionsAlwaysWinOverDecorativeStrip() {
        // Saran kata tidak boleh hilang/berkurang karena strip dekoratif.
        assertEquals(
            SuggestionStripContent.SUGGESTIONS,
            suggestionStripContent(
                hasSelection = false,
                suggestionCount = 3,
                stripIconCount = 12
            )
        )
        assertEquals(
            SuggestionStripContent.SUGGESTIONS,
            suggestionStripContent(
                hasSelection = false,
                suggestionCount = 1,
                stripIconCount = 1
            )
        )
    }

    @Test
    fun stripContent_decorativeOnlyWhenNoSuggestions() {
        assertEquals(
            SuggestionStripContent.DECORATIVE,
            suggestionStripContent(
                hasSelection = false,
                suggestionCount = 0,
                stripIconCount = 5
            )
        )
    }

    @Test
    fun stripContent_emptyStripKeepsOldPlainBehavior() {
        assertEquals(
            SuggestionStripContent.PLAIN,
            suggestionStripContent(
                hasSelection = false,
                suggestionCount = 0,
                stripIconCount = 0
            )
        )
        assertEquals(
            SuggestionStripContent.SUGGESTIONS,
            suggestionStripContent(
                hasSelection = false,
                suggestionCount = 2,
                stripIconCount = 0
            )
        )
    }

    @Test
    fun stripContent_selectionSwitcherWinsOverEverything() {
        assertEquals(
            SuggestionStripContent.SELECTION,
            suggestionStripContent(
                hasSelection = true,
                suggestionCount = 3,
                stripIconCount = 12
            )
        )
        assertEquals(
            SuggestionStripContent.SELECTION,
            suggestionStripContent(
                hasSelection = true,
                suggestionCount = 0,
                stripIconCount = 12
            )
        )
    }
}
