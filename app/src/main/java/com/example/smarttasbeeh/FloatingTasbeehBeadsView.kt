package com.example.smarttasbeeh

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight custom Canvas view rendering an authentic beaded rosary ring ("مسبحة حقيقية بالحبات")
 * instead of a plain flat circle:
 * - Deep green hub matching Hoda identity (`#013B2C`)
 * - Ring of small individual beads connected by a delicate gold cord
 * - Larger sculpted "حبة الإمام" (Imam bead) + short tassel crown at the top
 * - Beads illuminate in gold (`#C9A24B` / `#E5CFA0`) as counting advances toward the target
 * - Live count and target displayed cleanly in the center
 */
class FloatingTasbeehBeadsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var count: Int = 0
        set(value) {
            field = value.coerceAtLeast(0)
            invalidate()
        }

    var target: Int = 33
        set(value) {
            field = value.coerceAtLeast(1)
            invalidate()
        }

    private val density = context.resources.displayMetrics.density
    private val emeraldDeep = Color.parseColor("#013B2C")
    private val emeraldSurface = Color.parseColor("#07523E")
    private val goldColor = Color.parseColor("#C9A24B")
    private val goldLightColor = Color.parseColor("#E5CFA0")
    private val beadUnlitColor = Color.parseColor("#2A5E4E")
    private val beadUnlitHighlight = Color.parseColor("#427D6B")
    private val cordColor = Color.parseColor("#9A7B34")

    private val cordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        color = cordColor
    }

    private val hubFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = emeraldDeep
        alpha = 235
    }

    private val hubBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = goldColor
    }

    private val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
        alpha = 90
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f * density
        color = goldLightColor
    }

    private val countTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldLightColor
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val targetTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(200, 229, 207, 160)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }

    private val tasselRect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val defaultSize = (86f * density).toInt()
        val width = resolveSize(defaultSize, widthMeasureSpec)
        val height = resolveSize(defaultSize, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val minDim = min(w, h)
        if (minDim <= 0f) return

        val cx = w / 2f
        val cy = h / 2f + 2.5f * density
        val ringRadius = minDim * 0.37f
        val beadRadius = minDim * 0.044f
        val imamRadius = minDim * 0.072f
        val hubRadius = minDim * 0.255f

        val cyclePos = count % target
        val isGoalComplete = count > 0 && cyclePos == 0
        val visualBeadCount = 18
        val litBeads = if (isGoalComplete) {
            visualBeadCount
        } else {
            ((cyclePos.toFloat() / target.toFloat()) * visualBeadCount).toInt().coerceIn(0, visualBeadCount)
        }

        // Subtle outer glow when a target round completes
        if (isGoalComplete) {
            glowPaint.alpha = 185
            canvas.drawCircle(cx, cy, ringRadius + beadRadius * 1.15f, glowPaint)
        }

        // Delicate connecting cord loop
        canvas.drawCircle(cx, cy, ringRadius, cordPaint)

        // Inner deep emerald hub for the counter
        canvas.drawCircle(cx, cy, hubRadius, hubFillPaint)
        hubBorderPaint.color = if (isGoalComplete) goldLightColor else goldColor
        canvas.drawCircle(cx, cy, hubRadius, hubBorderPaint)

        // Small beads arranged symmetrically along the ring (starting just after the Imam bead at -90°)
        val startAngleDeg = -90.0
        val stepDeg = 360.0 / (visualBeadCount + 2)
        for (i in 1..visualBeadCount) {
            val angleDeg = startAngleDeg + stepDeg * (i + 0.5)
            val rad = angleDeg * (PI / 180.0)
            val bx = cx + (ringRadius * cos(rad)).toFloat()
            val by = cy + (ringRadius * sin(rad)).toFloat()
            val isLit = i <= litBeads

            beadPaint.color = if (isLit) {
                if (isGoalComplete) goldLightColor else goldColor
            } else {
                beadUnlitColor
            }
            canvas.drawCircle(bx, by, beadRadius, beadPaint)

            // Specular highlight dot on each bead for tactile rounded depth
            highlightPaint.color = if (isLit) Color.WHITE else beadUnlitHighlight
            highlightPaint.alpha = if (isLit) 130 else 120
            canvas.drawCircle(bx - beadRadius * 0.28f, by - beadRadius * 0.28f, beadRadius * 0.32f, highlightPaint)
        }

        // Larger "حبة الإمام" bead at the top (-90°) with tiny crown tassel
        val imamX = cx
        val imamY = cy - ringRadius
        tasselRect.set(
            imamX - imamRadius * 0.34f,
            imamY - imamRadius * 1.48f,
            imamX + imamRadius * 0.34f,
            imamY - imamRadius * 0.6f,
        )
        beadPaint.color = emeraldSurface
        canvas.drawRoundRect(tasselRect, imamRadius * 0.22f, imamRadius * 0.22f, beadPaint)
        canvas.drawRoundRect(tasselRect, imamRadius * 0.22f, imamRadius * 0.22f, hubBorderPaint)

        beadPaint.color = if (isGoalComplete) goldLightColor else goldColor
        canvas.drawCircle(imamX, imamY, imamRadius, beadPaint)
        hubBorderPaint.color = emeraldDeep
        canvas.drawCircle(imamX, imamY, imamRadius, hubBorderPaint)
        highlightPaint.color = Color.WHITE
        highlightPaint.alpha = 140
        canvas.drawCircle(imamX - imamRadius * 0.28f, imamY - imamRadius * 0.28f, imamRadius * 0.3f, highlightPaint)

        // Centered count & target text
        countTextPaint.textSize = minDim * 0.205f
        val countY = cy - (countTextPaint.descent() + countTextPaint.ascent()) / 2f - minDim * 0.045f
        canvas.drawText(count.toString(), cx, countY, countTextPaint)

        targetTextPaint.textSize = minDim * 0.105f
        val targetY = cy + minDim * 0.145f
        canvas.drawText("/$target", cx, targetY, targetTextPaint)
    }
}
