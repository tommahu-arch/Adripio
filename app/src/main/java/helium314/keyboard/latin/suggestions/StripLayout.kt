// SPDX-License-Identifier: GPL-3.0-only
// Adripio
package helium314.keyboard.latin.suggestions

import helium314.keyboard.latin.utils.ToolbarMode

/** the bars above the keys, in their default order from top to bottom */
enum class StripRow { SUGGESTIONS, TOOLBAR, SHORTCUT }

/** what [SuggestionStripView] is built from: the view needs to be re-created if any of this changes */
data class StripLayout(val toolbarMode: ToolbarMode, val separateBar: Boolean, val rows: List<StripRow>) {
    /** whether touches in the top padding of the keys may go to the bottom bar, which must not be a row of buttons added below */
    val forwardsKeyboardTopPadding get() = rows.lastOrNull().let {
        it != StripRow.SHORTCUT && !(separateBar && it == StripRow.TOOLBAR)
    }

    companion object {
        /** [order] may be incomplete or contain unknown names, missing bars are appended in default order */
        fun readOrder(order: String): List<StripRow> =
            (order.split(",").mapNotNull { name -> StripRow.entries.firstOrNull { it.name == name } } + StripRow.entries)
                .distinct()

        /**
         *  Without [separateBar] suggestions and toolbar share a single bar, which is placed like the suggestion bar,
         *  or like the toolbar if there are no suggestions.
         */
        fun create(toolbarMode: ToolbarMode, separateBar: Boolean, shortcutBar: Boolean, order: String): StripLayout {
            val present = when {
                toolbarMode == ToolbarMode.HIDDEN -> emptySet()
                separateBar -> setOf(StripRow.SUGGESTIONS, StripRow.TOOLBAR)
                toolbarMode == ToolbarMode.TOOLBAR_KEYS -> setOf(StripRow.TOOLBAR)
                else -> setOf(StripRow.SUGGESTIONS)
            } + if (shortcutBar && toolbarMode != ToolbarMode.HIDDEN) setOf(StripRow.SHORTCUT) else emptySet()
            return StripLayout(toolbarMode, separateBar, readOrder(order).filter { it in present })
        }
    }
}
