// SPDX-License-Identifier: GPL-3.0-only
// Adripio
package helium314.keyboard.latin

import helium314.keyboard.latin.suggestions.StripLayout
import helium314.keyboard.latin.suggestions.StripRow.SHORTCUT
import helium314.keyboard.latin.suggestions.StripRow.SUGGESTIONS
import helium314.keyboard.latin.suggestions.StripRow.TOOLBAR
import helium314.keyboard.latin.utils.ToolbarMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class StripLayoutTest {
    private val default = "SUGGESTIONS,TOOLBAR,SHORTCUT"

    private fun layout(mode: ToolbarMode = ToolbarMode.EXPANDABLE, separate: Boolean = true, shortcut: Boolean = true,
                       order: String = default) = StripLayout.create(mode, separate, shortcut, order)

    @Test fun defaultOrder() = assertEquals(listOf(SUGGESTIONS, TOOLBAR, SHORTCUT), layout().rows)

    @Test fun chosenOrder() =
        assertEquals(listOf(SHORTCUT, TOOLBAR, SUGGESTIONS), layout(order = "SHORTCUT,TOOLBAR,SUGGESTIONS").rows)

    @Test fun incompleteOrderIsCompleted() =
        assertEquals(listOf(SHORTCUT, SUGGESTIONS, TOOLBAR), StripLayout.readOrder("SHORTCUT,nonsense"))

    @Test fun sharedBarTakesThePlaceOfTheSuggestions() = assertEquals(listOf(SHORTCUT, SUGGESTIONS),
        layout(separate = false, order = "SHORTCUT,SUGGESTIONS,TOOLBAR").rows)

    @Test fun toolbarOnlyTakesThePlaceOfTheToolbar() = assertEquals(listOf(SHORTCUT, TOOLBAR),
        layout(ToolbarMode.TOOLBAR_KEYS, separate = false, order = "SUGGESTIONS,SHORTCUT,TOOLBAR").rows)

    @Test fun nothingWhenHidden() = assertEquals(emptyList(), layout(ToolbarMode.HIDDEN, separate = false).rows)

    // the toolbar mode is forced to HIDDEN while the device is locked, such a view must not survive unlocking
    @Test fun lockedLayoutDiffersFromUnlocked() = assertNotEquals(layout(ToolbarMode.HIDDEN, separate = false), layout())

    @Test fun topPaddingIsNotForwardedToAddedButtonRows() {
        assertFalse(layout().forwardsKeyboardTopPadding)
        assertFalse(layout(shortcut = false).forwardsKeyboardTopPadding)
        assertTrue(layout(order = "TOOLBAR,SHORTCUT,SUGGESTIONS").forwardsKeyboardTopPadding)
        assertTrue(layout(separate = false, shortcut = false).forwardsKeyboardTopPadding)
    }
}
