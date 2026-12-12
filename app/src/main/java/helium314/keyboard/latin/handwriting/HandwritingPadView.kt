// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.handwriting

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.keyboard.KeyboardActionListener
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import kotlin.math.abs

/**
 * Handwriting pad that replaces the keys: write with the pen, the text is recognized (by the companion app) after a
 * short pause and typed into the text field. Fingers and palms are ignored.
 * The pad is made of up to three sections, which can be switched on and off and reordered in the settings:
 * the quality of life toolbar (keyboard, delete, space, backspace, enter), the language bar and the recognition pad
 * (alternatives and writing area). The keyboard key adds or removes the keys below the pad.
 */
@SuppressLint("ViewConstructor")
class HandwritingPadView(context: Context, private val listener: KeyboardActionListener, private val onToggleKeys: () -> Unit) :
    LinearLayout(context) {
    private val handler = Handler(Looper.getMainLooper())
    private val colors = Settings.getValues().mColors
    private val density = resources.displayMetrics.density
    private val languageBar = LinearLayout(context)
    private val canvas = InkCanvas(context)
    private val padSection = LinearLayout(context).apply { orientation = VERTICAL }
    private val toolbarSection by lazy { createBottomRow() }
    private val punctuationSection by lazy { createPunctuationRow() }
    /** the last character the pad typed (or null if unknown), to decide whether the next recognized text needs a space before it */
    private var lastChar: Char? = null

    /** height in pixels to use instead of the height of the keys below, 0 for the height of the keys */
    var fixedHeight = 0
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }
    private var language = ""

    /** one piece of recognized text we typed, newest last; used to offer alternatives and to erase it again */
    private class Chunk(val candidates: List<String>, var index: Int, val spaceBefore: Boolean) {
        val text get() = (if (spaceBefore) " " else "") + candidates[index]
    }
    private val chunks = ArrayList<Chunk>()
    private var lastOwnAction = 0L
    /** phones are too cramped for several rows of alternatives: they get one row to swipe, tablets wrap them */
    private val oneRow = resources.configuration.smallestScreenWidthDp < 600
    /** holds the alternatives, wrapping into several rows on tablets if they do not fit in one */
    private val chipRow: ViewGroup = if (oneRow) LinearLayout(context)
        else FlowLayout(context, MAX_CANDIDATE_ROWS, (40 * density).toInt(), (2 * density).toInt())
    private val chipScroller = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isHorizontalFadingEdgeEnabled = true // shows that there is more to swipe to
        setFadingEdgeLength((24 * density).toInt())
    }
    /** the erase key and the alternatives; in one row the erase key stays in place while the alternatives scroll */
    private val candidateRow: ViewGroup = if (oneRow) LinearLayout(context) else chipRow

    /** time since the pad itself last changed the text, to tell its own cursor moves from the user's */
    fun millisSinceOwnAction() = SystemClock.uptimeMillis() - lastOwnAction

    init {
        orientation = VERTICAL
        colors.setBackground(this, ColorType.MAIN_BACKGROUND)
        // handwriting should not leak touches to the keyboard below
        isClickable = true
        if (oneRow) chipScroller.addView(chipRow)
        candidateRow.visibility = GONE
        padSection.addView(candidateRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        padSection.addView(canvas, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        rebuild()
        updateLanguages()
    }

    /** puts the enabled sections in the order chosen in the settings */
    fun rebuild() {
        removeAllViews()
        val sections = readHandwritingSections(context.prefs()).filter { it.second }.map { it.first }
        for (section in sections) when (section) {
            "handwriting_toolbar" -> addView(toolbarSection, LayoutParams(LayoutParams.MATCH_PARENT, (48 * density).toInt()))
            "handwriting_punctuation" -> addView(punctuationSection, LayoutParams(LayoutParams.MATCH_PARENT, (44 * density).toInt()))
            "handwriting_language" -> addView(languageBar, LayoutParams(LayoutParams.MATCH_PARENT, (40 * density).toInt()))
            "handwriting_pad" -> addView(padSection, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }

    /**
     * The pad covers the keys, so it must be exactly as high as they are. With a plain "match parent" the stretchy canvas
     * makes the pad (and thus the whole keyboard, which is a floating window) as high as the screen allows.
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val keys = (parent as? ViewGroup)?.findViewById<View>(helium314.keyboard.latin.R.id.keyboard_view)
        val keysHeight = if (fixedHeight > 0) fixedHeight else keys?.measuredHeight ?: 0
        if (keysHeight > 0)
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(keysHeight, MeasureSpec.EXACTLY))
        else
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private val languagesListener = { updateLanguages() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        HandwritingClient.addListener(languagesListener)
        HandwritingClient.refresh(context)
    }

    override fun onDetachedFromWindow() {
        HandwritingClient.removeListener(languagesListener)
        super.onDetachedFromWindow()
    }

    fun updateLanguages() {
        val languages = HandwritingClient.languages
        val saved = context.prefs().getString(PREF_LANGUAGE, null)
        if (language !in languages) language = if (saved in languages) saved!! else languages.firstOrNull() ?: ""
        languageBar.removeAllViews()
        languages.forEach { tag ->
            val selected = tag == language
            val button = key(tag.substringBefore('-').uppercase(), 1f, functional = !selected).apply {
                setOnClickListener {
                    language = tag
                    context.prefs().edit().putString(PREF_LANGUAGE, tag).apply()
                    updateLanguages()
                }
            }
            languageBar.addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
    }

    private fun key(label: String, weight: Float, functional: Boolean = true): TextView = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = 16f
        setTextColor(colors.get(ColorType.KEY_TEXT))
        colors.setBackground(this, if (functional) ColorType.FUNCTIONAL_KEY_BACKGROUND else ColorType.KEY_BACKGROUND)
        val m = (2 * density).toInt()
        layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, weight).apply { setMargins(m, m, m, m) }
    }

    /** a key of the pad: whatever it does, the position of what we typed is not reliable any more */
    private fun send(code: Int) {
        lastOwnAction = SystemClock.uptimeMillis()
        chunks.clear()
        lastChar = if (code == Constants.CODE_SPACE) ' ' else null // cursor keys, delete and enter: we do not know what is before the cursor
        updateCandidates()
        listener.onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
    }

    private fun deleteChars(count: Int) {
        lastOwnAction = SystemClock.uptimeMillis()
        repeat(count) {
            listener.onCodeInput(KeyCode.DELETE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        }
    }

    /** show the erase key and the alternatives of the newest chunk, hide the whole row if there is nothing to correct */
    private fun updateCandidates() {
        val chunk = chunks.lastOrNull()
        candidateRow.removeAllViews()
        chipRow.removeAllViews()
        candidateRow.visibility = if (chunk == null) GONE else VISIBLE
        if (chunk == null) return
        val rowHeight = (40 * density).toInt()
        fun chip(label: String, functional: Boolean, onClick: () -> Unit) = key(label, 0f, functional).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, rowHeight).apply { marginStart = (2 * density).toInt() }
            setOnClickListener { onClick() }
        }
        candidateRow.addView(chip("\u2715 erase", true) { eraseLast() })
        if (oneRow) candidateRow.addView(chipScroller, LayoutParams(0, rowHeight, 1f))
        chunk.candidates.take(MAX_CANDIDATES).forEachIndexed { i, candidate ->
            chipRow.addView(chip(candidate, i != chunk.index) { chooseCandidate(i) })
        }
    }

    private fun chooseCandidate(index: Int) {
        val chunk = chunks.lastOrNull() ?: return
        if (index == chunk.index) return
        deleteChars(chunk.text.codePointCount(0, chunk.text.length))
        chunk.index = index
        lastOwnAction = SystemClock.uptimeMillis()
        lastChar = chunk.text.lastOrNull()
        listener.onTextInput(chunk.text)
        updateCandidates()
    }

    /** deletes the newest recognized text, pressing again steps back to the one before */
    private fun eraseLast() {
        val chunk = chunks.removeLastOrNull() ?: return
        chipScroller.scrollTo(0, 0)
        deleteChars(chunk.text.codePointCount(0, chunk.text.length))
        lastChar = chunks.lastOrNull()?.text?.lastOrNull()
        updateCandidates()
    }

    private fun createBottomRow() = LinearLayout(context).apply {
        orientation = HORIZONTAL
        addView(key("\u2328", 1f).apply { setOnClickListener { onToggleKeys() } })
        addView(repeatKey("Del", KeyCode.FORWARD_DELETE))
        addView(spaceKey())
        addView(repeatKey("\u232B", KeyCode.DELETE))
        addView(key("\u21B5", 1f).apply { setOnClickListener { send(Constants.CODE_ENTER) } })
    }

    private fun createPunctuationRow() = LinearLayout(context).apply {
        orientation = HORIZONTAL
        PUNCTUATION.forEach { symbol -> addView(key(symbol, 1f).apply { setOnClickListener { typeSymbol(symbol) } }) }
    }

    /** types a punctuation key; the text we typed before is not tracked any more (so no alternatives), but we remember what is before the cursor */
    private fun typeSymbol(symbol: String) {
        lastOwnAction = SystemClock.uptimeMillis()
        chunks.clear()
        updateCandidates()
        val last = lastChar
        val afterText = last != null && !last.isWhitespace()
        val text = when {
            symbol == "&" -> if (afterText) " & " else "& "
            symbol[0] in OPENING && afterText && last !in OPENING -> " $symbol"
            else -> symbol
        }
        lastChar = text.last()
        listener.onTextInput(text)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun repeatKey(label: String, code: Int) = key(label, 1f).apply {
        val repeat = object : Runnable {
            override fun run() {
                send(code)
                handler.postDelayed(this, 50)
            }
        }
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { send(code); handler.postDelayed(repeat, 400) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(repeat)
            }
            true
        }
    }

    /** tap: space, horizontal swipe: move the cursor */
    @SuppressLint("ClickableViewAccessibility")
    private fun spaceKey() = key("space", 4f, functional = false).apply {
        var startX = 0f
        var swiped = false
        val step = 20 * density
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = e.x; swiped = false }
                MotionEvent.ACTION_MOVE -> {
                    while (abs(e.x - startX) >= step) {
                        swiped = true
                        val right = e.x > startX
                        send(if (right) KeyCode.ARROW_RIGHT else KeyCode.ARROW_LEFT)
                        startX += if (right) step else -step
                    }
                }
                MotionEvent.ACTION_UP -> if (!swiped) send(Constants.CODE_SPACE)
            }
            true
        }
    }

    private fun commit(strokes: List<InkStroke>) {
        if (strokes.isEmpty() || language.isEmpty()) return
        HandwritingClient.recognize(context, language, strokes) { candidates ->
            val text = candidates.firstOrNull() ?: return@recognize
            if (text.isEmpty()) return@recognize
            // a space after the previous text, unless the new one starts with closing punctuation or the previous is an opening one
            val last = lastChar
            val glue = last != null && !last.isWhitespace() && last !in OPENING && text[0] !in CLOSING
            val chunk = Chunk(candidates.filter { it.isNotEmpty() }, 0, glue)
            Log.i("HandwritingPad", "typing \"${chunk.text}\" (space before: $glue)")
            chunks.add(chunk)
            chipScroller.scrollTo(0, 0)
            lastChar = chunk.text.lastOrNull()
            lastOwnAction = SystemClock.uptimeMillis()
            listener.onTextInput(chunk.text)
            updateCandidates()
        }
    }

    /** the writing area: pen only, palm and finger touches are ignored */
    private inner class InkCanvas(context: Context) : View(context) {
        private val strokes = ArrayList<InkStroke>()
        private var current: InkStroke? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.get(ColorType.KEY_TEXT)
            style = Paint.Style.STROKE
            strokeWidth = 3 * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val commitRunnable = Runnable {
            val toRecognize = ArrayList(strokes)
            strokes.clear()
            invalidate()
            commit(toRecognize)
        }

        init { colors.setBackground(this, ColorType.KEY_BACKGROUND) }

        fun clear() {
            handler.removeCallbacks(commitRunnable)
            strokes.clear()
            current = null
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            for (s in strokes + listOfNotNull(current)) {
                if (s.size < 2) continue
                val path = Path()
                path.moveTo(s.xs[0], s.ys[0])
                for (i in 1 until s.size) path.lineTo(s.xs[i], s.ys[i])
                canvas.drawPath(path, paint)
            }
        }

        private fun isCanceled(e: MotionEvent) = Build.VERSION.SDK_INT >= 33 && (e.flags and MotionEvent.FLAG_CANCELED) != 0

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val tool = e.getToolType(0)
            if (tool != MotionEvent.TOOL_TYPE_STYLUS && tool != MotionEvent.TOOL_TYPE_ERASER) {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) Log.i("HandwritingPad", "ignored touch, tool type $tool")
                return true // finger or palm: swallow it, so it does not reach anything else
            }
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    handler.removeCallbacks(commitRunnable)
                    if (tool == MotionEvent.TOOL_TYPE_ERASER) {
                        if (strokes.isNotEmpty()) strokes.removeAt(strokes.size - 1)
                        invalidate()
                    } else {
                        current = InkStroke().also { it.add(e.x, e.y, e.eventTime) }
                    }
                }
                MotionEvent.ACTION_MOVE -> current?.let { c ->
                    for (h in 0 until e.historySize) c.add(e.getHistoricalX(h), e.getHistoricalY(h), e.getHistoricalEventTime(h))
                    c.add(e.x, e.y, e.eventTime)
                    invalidate()
                }
                MotionEvent.ACTION_UP -> {
                    current?.let { if (it.size > 1 && !isCanceled(e)) strokes.add(it) }
                    current = null
                    invalidate()
                    if (strokes.isNotEmpty()) handler.postDelayed(commitRunnable, COMMIT_DELAY_MS)
                }
                MotionEvent.ACTION_CANCEL -> { // android decided this was a palm
                    current = null
                    invalidate()
                    if (strokes.isNotEmpty()) handler.postDelayed(commitRunnable, COMMIT_DELAY_MS)
                }
            }
            return true
        }
    }

    companion object {
        private const val PREF_LANGUAGE = "handwriting_language"
        private const val COMMIT_DELAY_MS = 700L
        private const val MAX_CANDIDATES = 8
        private val PUNCTUATION = listOf(".", ",", ";", "(", ")", "'", "\"", "«", "»", "“", "”", "&")
        // no space after these ... and none before these
        private const val OPENING = "(«“'\""
        private const val CLOSING = ".,;:!?)]}%»”'\""
        private const val MAX_CANDIDATE_ROWS = 3
    }
}

/** Lays out its children left to right and starts a new row when one does not fit; shows at most [maxRows] rows. */
private class FlowLayout(context: Context, private val maxRows: Int, private val rowHeight: Int, private val gap: Int) :
    ViewGroup(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        var x = 0
        var row = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            c.measure(MeasureSpec.makeMeasureSpec(width - gap, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY))
            if (x > 0 && x + c.measuredWidth + gap > width) { row++; x = 0 }
            x += c.measuredWidth + gap
        }
        val rows = if (childCount == 0) 0 else (row + 1).coerceAtMost(maxRows)
        setMeasuredDimension(width, rows * rowHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        var x = 0
        var row = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (x > 0 && x + c.measuredWidth + gap > width) { row++; x = 0 }
            if (row >= maxRows) { c.layout(0, 0, 0, 0); continue } // does not fit
            c.layout(x + gap / 2, row * rowHeight, x + gap / 2 + c.measuredWidth, (row + 1) * rowHeight)
            x += c.measuredWidth + gap
        }
    }
}
