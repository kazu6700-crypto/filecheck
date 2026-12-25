package com.brinworks.filecheck.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.brinworks.filecheck.engine.ScanTrend
import kotlin.math.max
import kotlin.math.min

/**
 * 최근 7일 검사 횟수를 그리는 작은 막대그래프(Avast 스타일 미니 차트).
 * 기록이 없으면 0 기준선만 담백하게 그리고, 감지 건수는 실제 기록이 있을 때만 점으로 표시합니다.
 */
class ScanTrendView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var trend: ScanTrend? = null
    private var colors: ThemeColors? = null

    private val density = resources.displayMetrics.density
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val detectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11f * density
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10f * density
        isFakeBoldText = true
    }
    private val barRect = RectF()

    private var emptyHint = "검사 기록이 쌓이면 막대로 보여 드립니다."

    fun setTrend(trend: ScanTrend, colors: ThemeColors) {
        this.trend = trend
        this.colors = colors
        invalidate()
    }

    fun setEmptyHint(text: String) {
        emptyHint = text
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else {
            (132 * density).toInt()
        }
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = trend ?: return
        val c = colors ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val labelH = 20f * density
        val topPad = 16f * density
        val chartBottom = h - labelH
        val chartTop = topPad
        val chartH = (chartBottom - chartTop).coerceAtLeast(1f)
        val slot = w / 7f
        val barW = min(slot * 0.44f, 18f * density)
        val maxScans = max(1, t.maxScans)
        val radius = 4f * density

        baselinePaint.color = c.divider
        canvas.drawLine(0f, chartBottom, w, chartBottom, baselinePaint)

        for ((i, b) in t.buckets.withIndex()) {
            val cx = slot * (i + 0.5f)
            val barH = if (b.scans > 0) max(4f * density, chartH * (b.scans.toFloat() / maxScans)) else 0f
            if (barH > 0f) {
                barPaint.color = c.accent
                val left = cx - barW / 2f
                val top = chartBottom - barH
                barRect.set(left, top, left + barW, chartBottom)
                canvas.drawRoundRect(barRect, radius, radius, barPaint)
                valuePaint.color = c.muted
                val valueY = (top - 5f * density).coerceAtLeast(topPad - 2f * density)
                canvas.drawText(b.scans.toString(), cx, valueY, valuePaint)
            }
            if (b.detections > 0) {
                // 감지 점: 막대 위(막대가 없으면 기준선 위)에 작게 표시합니다.
                detectPaint.color = c.danger
                val r = 3.5f * density
                val y = if (barH > 0f) {
                    (chartBottom - barH - 16f * density).coerceAtLeast(r + 2f * density)
                } else {
                    chartBottom - r - 3f * density
                }
                canvas.drawCircle(cx, y, r, detectPaint)
            }
            labelPaint.color = if (b.isToday) c.accentDeep else c.muted
            labelPaint.isFakeBoldText = b.isToday
            val label = if (b.isToday) "오늘" else b.dayLabel
            canvas.drawText(label, cx, h - 4f * density, labelPaint)
        }

        if (!t.hasData) {
            labelPaint.color = c.muted
            labelPaint.isFakeBoldText = false
            labelPaint.textSize = 11f * density
            canvas.drawText(emptyHint, w / 2f, chartTop + chartH / 2f, labelPaint)
            labelPaint.textSize = 11f * density
        }
    }
}
