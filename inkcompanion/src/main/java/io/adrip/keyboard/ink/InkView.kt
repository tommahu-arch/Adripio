// SPDX-License-Identifier: GPL-3.0-only
package io.adrip.keyboard.ink

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import android.view.MotionEvent
import android.view.View
import com.google.mlkit.vision.digitalink.recognition.Ink

/** Pen-only drawing canvas. Spike: also logs what the stylus / palm events look like. */
class InkView(context: Context, private val log: (String) -> Unit) : View(context) {
    var acceptFinger = false

    private val strokes = mutableListOf<MutableList<Triple<Float, Float, Long>>>()
    private var current: MutableList<Triple<Float, Float, Long>>? = null
    private var moveCount = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    init { setBackgroundColor(Color.WHITE) }

    fun clear() {
        strokes.clear()
        current = null
        invalidate()
    }

    fun toInk(): Ink {
        val ink = Ink.builder()
        for (s in strokes) {
            val sb = Ink.Stroke.builder()
            s.forEach { (x, y, t) -> sb.addPoint(Ink.Point.create(x, y, t)) }
            ink.addStroke(sb.build())
        }
        return ink.build()
    }

    val strokeCount get() = strokes.size

    override fun onDraw(canvas: Canvas) {
        for (s in strokes + listOfNotNull(current)) {
            if (s.size < 2) continue
            val path = Path()
            path.moveTo(s[0].first, s[0].second)
            for (i in 1 until s.size) path.lineTo(s[i].first, s[i].second)
            canvas.drawPath(path, paint)
        }
    }

    private fun toolName(t: Int) = when (t) {
        MotionEvent.TOOL_TYPE_STYLUS -> "STYLUS"
        MotionEvent.TOOL_TYPE_ERASER -> "ERASER"
        MotionEvent.TOOL_TYPE_FINGER -> "FINGER"
        MotionEvent.TOOL_TYPE_MOUSE -> "MOUSE"
        else -> "UNKNOWN($t)"
    }

    private fun isCanceledFlag(e: MotionEvent) =
        Build.VERSION.SDK_INT >= 33 && (e.flags and MotionEvent.FLAG_CANCELED) != 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val tool = e.getToolType(0)
        val isPen = tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
        val usable = isPen || acceptFinger
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                moveCount = 0
                log("DOWN ${toolName(tool)} pressure=${"%.2f".format(e.pressure)} buttons=${e.buttonState} " +
                    "size=${"%.2f".format(e.size)}${if (usable) "" else " -> ignored"}")
                if (usable && tool != MotionEvent.TOOL_TYPE_ERASER) {
                    current = mutableListOf(Triple(e.x, e.y, e.eventTime))
                }
            }
            MotionEvent.ACTION_MOVE -> {
                moveCount++
                val c = current
                if (c != null && usable) {
                    for (h in 0 until e.historySize) c.add(Triple(e.getHistoricalX(h), e.getHistoricalY(h), e.getHistoricalEventTime(h)))
                    c.add(Triple(e.x, e.y, e.eventTime))
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                log("UP ${toolName(tool)} moves=$moveCount${if (isCanceledFlag(e)) " (FLAG_CANCELED)" else ""}")
                // a touch that android flags as canceled (palm) is not a stroke
                val c = current
                if (c != null && !isCanceledFlag(e)) {
                    if (c.size > 1) strokes.add(c)
                }
                current = null
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                log("CANCEL ${toolName(tool)} moves=$moveCount -> stroke dropped")
                current = null
                invalidate()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                log("POINTER_DOWN ${toolName(e.getToolType(i))} (second pointer while ${toolName(tool)})")
            }
        }
        return true
    }

    private var hoverLogged = false
    override fun onHoverEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER -> { log("HOVER_ENTER ${toolName(e.getToolType(0))}"); hoverLogged = true }
            MotionEvent.ACTION_HOVER_EXIT -> { if (hoverLogged) log("HOVER_EXIT"); hoverLogged = false }
        }
        return super.onHoverEvent(e)
    }
}
