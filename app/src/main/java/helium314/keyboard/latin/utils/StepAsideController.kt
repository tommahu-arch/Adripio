// SPDX-License-Identifier: GPL-3.0-only
// Adripio
package helium314.keyboard.latin.utils

import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import kotlin.math.roundToInt

/**
 *  "Step aside from text fields": when the floating keyboard at its saved position covers the focused text field, it
 *  is moved above or below, without saving that position. It is decided when the field gets focus, not while typing.
 */
object StepAsideController {
    private var start = 0L
    private var decided = false
    private var answered = false
    private var userMoved = false
    private var field = 0
    /** after focus the layout may still change, later reports are caused by typing and scrolling */
    private const val SETTLE_MILLIS = 1500L
    private const val FIELD_MARGIN_DP = 8

    // not floating while the device is locked, even if floating is enabled
    private fun isEnabled(view: View) = Settings.getValues().mIsFloatingKeyboard
            && view.context.prefs().getBoolean(Settings.PREF_FLOATING_STEP_ASIDE, Defaults.PREF_FLOATING_STEP_ASIDE)

    /** to be called when input starts, [root] is the floating frame */
    fun onStartInput(root: View, editorInfo: EditorInfo, restarting: Boolean, connection: () -> InputConnection?) {
        // the user's choice holds while the same field stays focused
        val newField = editorInfo.fieldId * 31 + editorInfo.inputType
        if (!restarting || newField != field) userMoved = false
        field = newField
        start = SystemClock.uptimeMillis()
        decided = false
        answered = false
        val thisStart = start
        // later, so the keyboard has its size and position when the app answers
        root.postDelayed({
            if (thisStart != start || !isEnabled(root)) return@postDelayed
            connection()?.requestCursorUpdates(
                InputConnection.CURSOR_UPDATE_IMMEDIATE or InputConnection.CURSOR_UPDATE_MONITOR)
        }, 500)
        // go back to the saved position if the app does not tell where this field is
        root.postDelayed({
            if (thisStart == start && !answered) FloatingKeyboardUtils.stepAside(root, null)
        }, SETTLE_MILLIS)
    }

    /** the keyboard is hidden: it comes back at the saved position */
    fun reset() {
        FloatingKeyboardUtils.forgetStepAside()
        userMoved = false
    }

    fun onUserMoved() {
        userMoved = true
    }

    fun onCursorAnchorInfo(root: View, info: CursorAnchorInfo) {
        if (!isEnabled(root) || !root.isShown || root.height == 0) return
        val matrix = info.matrix
        val caret = caretBox(info, matrix)
        // with a margin, as apps may leave the border of the field out of its bounds
        val gap = (FIELD_MARGIN_DP * root.resources.displayMetrics.density).toInt()
        val editor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                info.editorBoundsInfo?.editorBounds?.let { toScreen(it, matrix) }
                    ?.let { it.copy(top = it.top - gap, bottom = it.bottom + gap) }
            else null
        val location = IntArray(2)
        root.getLocationOnScreen(location)
        // screen coordinates of top margin 0. From the laid out position, not from the margin: a report may arrive
        // between a move and its layout, when the two do not agree.
        val offset = location[1] - root.top + ((root.parent as? View)?.paddingTop ?: return)
        // decide for the keyboard at its saved position, so the result does not depend on where it is now
        val home = offset + FloatingKeyboardUtils.readPosition(root.context, Int.MAX_VALUE, Int.MAX_VALUE).second
        val keyboard = Box(location[0], home, location[0] + root.width, home + root.height)
        val frame = Rect()
        root.getWindowVisibleDisplayFrame(frame)
        val screen = Box(frame.left, frame.top, frame.right, frame.bottom)
        // The line of the caret spans the width of the field. If that is not known, it may be anywhere across the screen.
        val line = caret?.let { Box((editor ?: screen).left, it.top, (editor ?: screen).right, it.bottom) }
        val move = stepAside(keyboard, screen, editor, line)
        if (editor == null && line == null) return
        answered = true
        if (userMoved || (decided && SystemClock.uptimeMillis() > start + SETTLE_MILLIS)) return
        decided = true
        FloatingKeyboardUtils.stepAside(root, move?.let { it.y - offset })
    }

    private fun caretBox(info: CursorAnchorInfo, matrix: Matrix): Box? {
        val x = info.insertionMarkerHorizontal
        val top = info.insertionMarkerTop
        val bottom = info.insertionMarkerBottom
        if (x.isNaN() || top.isNaN() || bottom.isNaN()) return null
        return toScreen(RectF(x, top, x, bottom), matrix)
    }

    private fun toScreen(rect: RectF, matrix: Matrix): Box {
        val mapped = RectF(rect)
        matrix.mapRect(mapped)
        return Box(mapped.left.roundToInt(), mapped.top.roundToInt(), mapped.right.roundToInt(), mapped.bottom.roundToInt())
    }
}
