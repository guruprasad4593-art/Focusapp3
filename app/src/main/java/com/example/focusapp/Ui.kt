package com.example.focusapp

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal val BG = Color.parseColor("#0B1220")
internal val CARD = Color.parseColor("#131C2E")
internal val TEAL = Color.parseColor("#2DD4BF")
internal val DARK_TEXT = Color.parseColor("#06241F")
internal val MUTED = Color.parseColor("#94A3B8")
internal val TRACK = Color.parseColor("#1E293B")
internal val DANGER = Color.parseColor("#F87171")

class CircleTimerView(ctx: Context) : View(ctx) {
    private var progress = 0f
    private var centerText = "25:00"
    private var subText = ""
    private val d = resources.displayMetrics.density

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 14 * d; color = TRACK
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 14 * d; color = TEAL; strokeCap = Paint.Cap.ROUND
    }
    private val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 56 * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MUTED; textAlign = Paint.Align.CENTER; textSize = 16 * d
    }

    fun update(p: Float, big: String, small: String) {
        progress = p; centerText = big; subText = small
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val pad = 14 * d
        val rect = RectF(pad, pad, width - pad, height - pad)
        c.drawArc(rect, 0f, 360f, false, trackPaint)
        if (progress > 0f) c.drawArc(rect, -90f, 360f * progress, false, arcPaint)
        c.drawText(centerText, width / 2f, height / 2f + 18 * d, bigPaint)
        c.drawText(subText, width / 2f, height / 2f + 50 * d, smallPaint)
    }
}

class BarChartView(ctx: Context) : View(ctx) {
    private var values = IntArray(7)
    private var labels = Array(7) { "" }
    private val d = resources.displayMetrics.density

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL }
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TRACK }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MUTED; textAlign = Paint.Align.CENTER; textSize = 11 * d
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 11 * d
    }

    fun setData(v: IntArray, l: Array<String>) {
        values = v; labels = l
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val n = values.size
        val maxV = maxOf(values.maxOrNull() ?: 0, 30)
        val topPad = 18 * d
        val botPad = 22 * d
        val chartH = height - topPad - botPad
        val slot = width.toFloat() / n
        val barW = slot * 0.5f
        for (i in 0 until n) {
            val cx = slot * i + slot / 2f
            val h = chartH * values[i] / maxV.toFloat()
            val top = topPad + chartH - h
            c.drawRoundRect(cx - barW / 2, topPad, cx + barW / 2, topPad + chartH, 6 * d, 6 * d, dimPaint)
            if (values[i] > 0) {
                c.drawRoundRect(cx - barW / 2, top, cx + barW / 2, topPad + chartH, 6 * d, 6 * d, barPaint)
                c.drawText("${values[i]}", cx, top - 4 * d, valuePaint)
            }
            c.drawText(labels[i], cx, height - 6 * d, labelPaint)
        }
    }
}

object Stats {
    private fun key(cal: Calendar): String =
        "day_" + SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)

    fun addMinutes(p: SharedPreferences, min: Int) {
        val k = key(Calendar.getInstance())
        p.edit().putInt(k, p.getInt(k, 0) + min).apply()
    }

    fun lastDays(p: SharedPreferences, n: Int = 7): Pair<IntArray, Array<String>> {
        val vals = IntArray(n)
        val labs = Array(n) { "" }
        val f = SimpleDateFormat("EEE", Locale.getDefault())
        for (i in 0 until n) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -(n - 1 - i))
            vals[i] = p.getInt(key(cal), 0)
            labs[i] = f.format(cal.time)
        }
        return Pair(vals, labs)
    }

    fun streak(p: SharedPreferences): Int {
        var s = 0
        var offset = if (p.getInt(key(Calendar.getInstance()), 0) == 0) 1 else 0
        while (offset < 3650) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            if (p.getInt(key(cal), 0) > 0) {
                s++
                offset++
            } else break
        }
        return s
    }
}

open class BaseActivity : Activity() {
    protected val dp: Float by lazy { resources.displayMetrics.density }

    protected fun px(v: Int): Int = (v * dp).toInt()

    protected fun rounded(color: Int, r: Int = 16): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = r * dp
    }

    protected fun lp(top: Int = 0): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = px(top) }

    protected fun label(s: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

    protected fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD, 20)
        setPadding(px(18), px(16), px(18), px(16))
    }

    protected fun styledButton(s: String, bg: Int, fg: Int, onClick: () -> Unit): Button =
        Button(this).apply {
            text = s; isAllCaps = false; textSize = 16f; setTextColor(fg)
            background = rounded(bg); stateListAnimator = null
            minimumHeight = px(52)
            setOnClickListener { onClick() }
        }

    protected fun toggle(b: Button, on: Boolean) {
        b.isEnabled = on
        b.alpha = if (on) 1f else 0.4f
    }
}
