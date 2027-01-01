// SPDX-License-Identifier: GPL-3.0-only
// Adripio
package helium314.keyboard.latin.utils

/** a rectangle in screen coordinates */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height get() = bottom - top
    fun covers(other: Box) = left <= other.right && right >= other.left && top < other.bottom && bottom > other.top
    override fun toString() = "[$left,$top $right,$bottom]"
}

/** where the floating keyboard goes to uncover [target]: to the side of it with more space, which may not be enough ([fits]) */
data class StepAsideMove(val y: Int, val above: Boolean, val fits: Boolean, val target: String)

/**
 *  Returns null if the keyboard covers neither the input box [editor] nor the [caret] line.
 *  The whole input box is kept free if there is room for that, otherwise only the line of the caret.
 *  Without an input box, one line around the caret is kept free too, as the box extends beyond its text.
 */
fun stepAside(keyboard: Box, screen: Box, editor: Box?, caret: Box?): StepAsideMove? {
    var move: StepAsideMove? = null
    val line = if (editor != null || caret == null) caret
        else caret.copy(top = caret.top - caret.height, bottom = caret.bottom + caret.height)
    for ((name, target) in listOf("field" to editor, "caret" to line)) {
        if (target == null) continue
        // a covered caret always counts, an uncovered field means there is nothing to do
        if (!keyboard.covers(target)) return move
        val spaceAbove = target.top - screen.top
        val spaceBelow = screen.bottom - target.bottom
        val above = spaceAbove >= spaceBelow
        val y = (if (above) target.top - keyboard.height else target.bottom)
            .coerceIn(screen.top, maxOf(screen.top, screen.bottom - keyboard.height))
        move = StepAsideMove(y, above, maxOf(spaceAbove, spaceBelow) >= keyboard.height, name)
        if (move.fits) return move
    }
    return move
}
