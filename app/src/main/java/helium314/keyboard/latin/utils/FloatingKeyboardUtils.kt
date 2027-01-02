package helium314.keyboard.latin.utils

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.Rect
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isGone
import androidx.core.view.isVisible
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.define.DebugFlags
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.isHandwritingPadActive
import helium314.keyboard.latin.settings.isHandwritingPadWithKeys
import helium314.keyboard.latin.settings.readFloatingExtraPadHeight
import helium314.keyboard.latin.settings.readFloatingFrameWidth
import helium314.keyboard.latin.settings.readHandwritingPadHeight
import helium314.keyboard.latin.settings.readHandwritingPadWidth
import helium314.keyboard.latin.settings.setFloatingSize

object FloatingKeyboardUtils {
    private val TAG = this::class.java.simpleName
    private val windowFrame = Rect()
    private var extraHeight = 0f

    /** Adripio: temporary top margin while the keyboard has stepped aside from a text field, never saved */
    var stepAsideY: Int? = null
        private set

    @JvmStatic
    fun setFloating(view: View?) {
        val lp = view?.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        view.getWindowVisibleDisplayFrame(windowFrame)
        // On Android 15+ (edge-to-edge) getWindowVisibleDisplayFrame includes the area behind the navbar, so we remove it here
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val navBarBottom = ViewCompat.getRootWindowInsets(view)
                ?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
            windowFrame.bottom -= navBarBottom
        }
        val bar = barPosition(view.context)
        // a bar at the left/right edge takes width from the keyboard, not additional height
        extraHeight = getSuggestionStripHeight(view.resources) +
            if (bar == "top" || bar == "bottom") getFloatingHandleHeight(view.resources) else 0f
        val maxY = windowFrame.bottom - windowFrame.top - extraHeight.toInt() - contentHeight(view.context)
        val (x, savedY) = readPosition(
            view.context,
            windowFrame.right - windowFrame.left - readFloatingFrameWidth(view.context),
            maxY
        )
        stepAsideY = stepAsideY?.coerceIn(0, maxY.coerceAtLeast(0))
        val y = stepAsideY ?: savedY
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "place floating view at $x, $y, width ${readFloatingFrameWidth(view.context)}, height ${contentHeight(view.context)}")
        ViewLayoutUtils.placeViewAt(view, x, y, readFloatingFrameWidth(view.context), ViewGroup.LayoutParams.WRAP_CONTENT)
        val container = view.findViewById<LinearLayout>(R.id.float_handle_container) ?: return
        val config = bar + "/" + resizeCorner(view.context)
        if (container.tag != config) {
            applyHandleBarLayout(view, container)
            container.tag = config
        }
        container.isVisible = true
        // listeners must not be replaced while a touch is ongoing, so set them only once
        // (flag is stored in the view itself, as the view may be recreated)
        val drag = view.findViewById<ImageView>(R.id.drag_handle)
        if (drag != null && drag.getTag(R.id.drag_handle) == null) {
            drag.setDragListener(view)
            drag.setTag(R.id.drag_handle, true)
        }
        val resize = view.findViewById<ImageView>(R.id.resize_handle)
        if (resize != null && resize.getTag(R.id.resize_handle) == null) {
            resize.setResizeListener(view)
            resize.setTag(R.id.resize_handle, true)
        }
    }

    /** Adripio: moves the floating frame to top margin [y], or back to the saved position if null */
    fun stepAside(view: View, y: Int?) {
        if (y == stepAsideY) return
        stepAsideY = y
        setFloating(view)
        view.requestLayout() // setFloating only changes the margins, nothing else may redraw before the next key press
    }

    /** Adripio: the next time the keyboard is placed, it is at the saved position */
    fun forgetStepAside() {
        stepAsideY = null
    }

    /** Adripio: dragging or resizing a keyboard that stepped aside makes its current place the saved one */
    private fun keepCurrentPosition(context: Context, lp: ViewGroup.MarginLayoutParams) {
        StepAsideController.onUserMoved()
        if (stepAsideY == null) return
        stepAsideY = null
        savePosition(context, lp.leftMargin, lp.topMargin)
    }

    /** width taken by the handle bar when it is at the left or right edge, 0 otherwise */
    @JvmStatic
    fun getSideBarWidth(context: Context): Int =
        if (barPosition(context).let { it == "left" || it == "right" }) getFloatingHandleHeight(context.resources).toInt() else 0

    private fun barPosition(context: Context): String {
        val pos = context.prefs().getString(Settings.PREF_FLOATING_BAR_POSITION, Defaults.PREF_FLOATING_BAR_POSITION)
        return if (pos in listOf("top", "bottom", "left", "right")) pos!! else Defaults.PREF_FLOATING_BAR_POSITION
    }

    private fun resizeCorner(context: Context): String {
        val corner = context.prefs().getString(Settings.PREF_FLOATING_RESIZE_CORNER, Defaults.PREF_FLOATING_RESIZE_CORNER)
        return if (corner in listOf("top_left", "top_right", "bottom_left", "bottom_right")) corner!! else Defaults.PREF_FLOATING_RESIZE_CORNER
    }

    /** the corner (as horizontal, vertical side) the resize handle is in, given bar position and chosen corner */
    private fun effectiveCorner(context: Context): Pair<Boolean, Boolean> { // (isLeft, isTop)
        val bar = barPosition(context)
        val corner = resizeCorner(context)
        val left = if (bar == "left") true else if (bar == "right") false else corner.endsWith("left")
        val top = if (bar == "top") true else if (bar == "bottom") false else corner.startsWith("top")
        return left to top
    }

    private fun applyHandleBarLayout(view: View, container: LinearLayout) {
        val ctx = view.context
        val middle = view.findViewById<ViewGroup>(R.id.float_middle) ?: return
        val root = middle.parent as? ViewGroup ?: return
        val bar = barPosition(ctx)
        val horizontal = bar == "top" || bar == "bottom"
        val thickness = getFloatingHandleHeight(view.resources).toInt()
        (container.parent as? ViewGroup)?.removeView(container)
        container.orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
        val containerLp = if (horizontal) LinearLayout.LayoutParams(matchParent, thickness)
            else LinearLayout.LayoutParams(thickness, matchParent)
        when (bar) {
            "top" -> root.addView(container, 0, containerLp)
            "bottom" -> root.addView(container, containerLp)
            "left" -> middle.addView(container, 0, containerLp)
            else -> middle.addView(container, containerLp)
        }
        val resize = container.findViewById<ImageView>(R.id.resize_handle)
        val drag = container.findViewById<ImageView>(R.id.drag_handle)
        container.removeView(resize)
        container.removeView(drag)
        val (left, top) = effectiveCorner(ctx)
        val resizeFirst = if (horizontal) left else top
        resize.layoutParams = LinearLayout.LayoutParams(thickness, thickness)
        drag.layoutParams = if (horizontal) LinearLayout.LayoutParams(0, matchParent, 1f)
            else LinearLayout.LayoutParams(matchParent, 0, 1f)
        if (resizeFirst) {
            container.addView(resize)
            container.addView(drag)
        } else {
            container.addView(drag)
            container.addView(resize)
        }
        drag.setImageResource(if (horizontal) R.drawable.ic_drag_indicator_horizontal else R.drawable.ic_drag_indicator)
        // the resize icon is symmetric, no mirroring needed
    }

    @JvmStatic
    fun disableFloating(view: View?) {
        val lp = view?.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        stepAsideY = null // Adripio
        if (lp.width == ViewGroup.LayoutParams.MATCH_PARENT) return // not floating
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "disable floating view")
        lp.width = ViewGroup.LayoutParams.MATCH_PARENT
        lp.height = ViewGroup.LayoutParams.MATCH_PARENT
        lp.leftMargin = 0
        lp.topMargin = 0
        view.findViewById<View>(R.id.float_handle_container)?.isGone = true
        view.requestLayout() // Adripio
    }

    @JvmStatic
    fun getFloatingHandleHeight(resources: Resources) = resources.getDimension(R.dimen.config_floating_handle_height)

    @JvmStatic
    fun readPosition(context: Context, maxX: Int, maxY: Int): Pair<Int, Int> {
        // got a crash report where max was < 0 -> probably some crap like visibleDisplayFrame size 0
        val minX = minX(context)
        val maxX = (maxX - rightReserve(context)).coerceAtLeast(minX)
        val maxY = maxY.coerceAtLeast(0)
        val width = context.resources.displayMetrics.widthPixels
        val x = context.prefs().getInt(Settings.PREF_FLOATING_POS_X_PREFIX + width, width / 2)
        val y = context.prefs().getInt(Settings.PREF_FLOATING_POS_Y_PREFIX + width, context.resources.displayMetrics.heightPixels / 2)
        if (x > maxX || x < minX || y > maxY)
            savePosition(context, x.coerceIn(minX, maxX), y.coerceIn(0, maxY))
        return x.coerceIn(minX, maxX) to y.coerceIn(0, maxY)
    }

    // A handle bar at the left/right edge must not touch the screen edge: system back gestures would swallow the touches
    private fun edgeMargin(context: Context) =
        if (barPosition(context).let { it == "left" || it == "right" }) (EDGE_MARGIN_DP * context.resources.displayMetrics.density).toInt() else 0
    private fun minX(context: Context) = if (barPosition(context) == "left") edgeMargin(context) else 0
    private fun rightReserve(context: Context) = if (barPosition(context) == "right") edgeMargin(context) else 0
    private const val EDGE_MARGIN_DP = 32

    private fun savePosition(context: Context, x: Int, y: Int) {
        val width = context.resources.displayMetrics.widthPixels
        context.prefs().edit {
            putInt(Settings.PREF_FLOATING_POS_X_PREFIX + width, x)
            putInt(Settings.PREF_FLOATING_POS_Y_PREFIX + width, y)
        }
    }

    private fun getSuggestionStripHeight(resources: Resources) = // Adripio: one strip height per bar
        resources.getDimension(R.dimen.config_suggestions_strip_height).toInt() * Settings.getValues().mStripLayout.rows.size

    @SuppressLint("ClickableViewAccessibility")
    private fun View.setDragListener(view: View) {
        var startX = 0f
        var startY = 0f
        var positionX = 0f
        var positionY = 0f
        setOnTouchListener { _, event ->
            val lp = view.layoutParams as ViewGroup.MarginLayoutParams
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    positionX = lp.leftMargin.toFloat() // may have changed by resizing
                    positionY = lp.topMargin.toFloat()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    keepCurrentPosition(context, lp) // Adripio
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    startX = event.rawX
                    startY = event.rawY
                    val sv = Settings.getValues()
                    val availableWidth = windowFrame.right - windowFrame.left
                    val availableHeight = windowFrame.bottom - windowFrame.top
                    positionX = (positionX + dx).coerceIn(minX(context).toFloat(), (availableWidth - readFloatingFrameWidth(context) - rightReserve(context)).toFloat())
                    positionY = (positionY + dy).coerceIn(0f, availableHeight - extraHeight - contentHeight(context))
                    lp.leftMargin = positionX.toInt()
                    lp.topMargin = positionY.toInt()
                    savePosition(context, lp.leftMargin, lp.topMargin)
                    view.layoutParams = lp // to update immediately
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun View.setResizeListener(frame: View) {
        var startX = 0f
        var startY = 0f
        val scale = 3 / context.resources.displayMetrics.density
        setOnTouchListener { _, event ->
            val lp = frame.layoutParams as ViewGroup.MarginLayoutParams
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    keepCurrentPosition(context, lp) // Adripio
                    // resizer on the left/top: dragging away from the opposite (fixed) corner grows the keyboard
                    val (isLeft, isTop) = effectiveCorner(context)
                    val dx = (event.rawX - startX) * if (isLeft) -1 else 1
                    val dy = (event.rawY - startY) * if (isTop) -1 else 1
                    startX = event.rawX
                    startY = event.rawY
                    // while the pad is showing, the resizer changes the size of the pad, otherwise the size of the keys
                    val padActive = isHandwritingPadActive(context)
                    val keysHeight = keysHeight() // 0 if only the toolbar is shown
                    val oldWidth = if (padActive) readHandwritingPadWidth(context) else Settings.getValues().mFloatingWidth
                    val oldHeight = if (padActive) readHandwritingPadHeight(context) else keysHeight
                    val oldFrameWidth = readFloatingFrameWidth(context)
                    val keysBelowPad = if (isHandwritingPadWithKeys(context)) keysHeight else 0
                    val availableWidth = windowFrame.right - windowFrame.left
                    val availableHeight = windowFrame.bottom - windowFrame.top
                    val maxWidth = (availableWidth * 0.9f).toInt()
                    val maxHeight = (availableHeight * 0.9f).toInt()
                    // min size should be independent of orientation
                    val minWidth = (minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels) * 0.2)
                        .toInt().coerceAtLeast(200)
                    val minHeight = (minWidth * 0.75).toInt()
                    // avoid setting window outside windowFrame, view behaves strange otherwise
                    val newWidth = (oldWidth + dx / scale).toInt()
                        .coerceIn(minWidth, maxWidth)
                        .coerceAtMost(if (isLeft) lp.leftMargin + oldFrameWidth - minX(context) else availableWidth - rightReserve(context) - lp.leftMargin)
                    val newHeight = (oldHeight + dy / scale).toInt()
                        .coerceIn(minHeight, maxHeight)
                        .coerceAtMost(if (isTop) lp.topMargin + oldHeight else availableHeight - extraHeight.toInt() - keysBelowPad - lp.topMargin)
                    // keep the opposite corner fixed
                    val newFrameWidth = if (keysBelowPad > 0 || isHandwritingPadWithKeys(context))
                        maxOf(newWidth, Settings.getValues().mFloatingWidth) else newWidth
                    if (isLeft) lp.leftMargin += oldFrameWidth - newFrameWidth
                    if (isTop) lp.topMargin += oldHeight - newHeight
                    if (isLeft || isTop) {
                        lp.leftMargin = lp.leftMargin.coerceAtLeast(minX(context))
                        lp.topMargin = lp.topMargin.coerceAtLeast(0)
                        savePosition(context, lp.leftMargin, lp.topMargin)
                        frame.layoutParams = lp
                    }
                    setFloatingSize(context, newWidth, newHeight)
                    KeyboardSwitcher.getInstance().reloadKeyboard()
                    // updating window is done in updateFloating, called by reloadKeyboard
                    true
                }
                else -> false
            }
        }
    }

    // mFloatingHeight does not consider whether everything or only the toolbar is shown
    private fun keysHeight() = if (Settings.getInstance().readShowToolbarOnly()) 0 else Settings.getValues().mFloatingHeight

    /** height of the floating frame without strip and handle bar: the keys, and the pad area above them if it is shown with the keys */
    private fun contentHeight(context: Context) = keysHeight() + readFloatingExtraPadHeight(context)
}
