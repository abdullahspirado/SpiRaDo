package com.example.smarttasbeeh

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Custom Canvas view rendering an elevated, tactile emerald rosary inspired by `tasbeeh_3d`:
 * - Glossy emerald spherical beads with radial shading (no flat dots)
 * - Gold progress ring accent lighting completed beads softly
 * - Metallic gold Imam bead and sculpted cap at the bottom with a hanging emerald silk tassel
 * - Clean deep-emerald center medallion displaying the current dhikr snippet, count, and target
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

    var dhikrLabel: String = "سبحان الله"
        set(value) {
            field = value
            invalidate()
        }

    var isGoalPulse: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val density = context.resources.displayMetrics.density

    private val emeraldDeep = Color.parseColor("#013B2C")
    private val emeraldMid = Color.parseColor("#0B5A44")
    private val emeraldLight = Color.parseColor("#1D7A5E")
    private val emeraldShadow = Color.parseColor("#04231B")
    private val goldPrimary = Color.parseColor("#C5A45D")
    private val goldLight = Color.parseColor("#F0DC9E")
    private val goldDark = Color.parseColor("#8C6F30")
    private val creamText = Color.parseColor("#F6F4ED")
    private val mutedCream = Color.argb(215, 246, 244, 237)

    private val cordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
        color = goldDark
    }

    private val hubFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val hubBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        color = goldPrimary
    }

    private val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beadRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * density
        color = emeraldShadow
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.0f * density
        color = goldLight
    }

    private val tasselPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = emeraldMid
    }

    private val tasselStrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = emeraldDeep
    }

    private val phraseTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldLight
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val countTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = creamText
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val targetTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedCream
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }

    private val tasselPath = Path()
    private val capRect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val defaultSize = (132f * density).toInt()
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

        // Shift ring slightly upward so the hanging tassel at the bottom sits cleanly inside bounds
        val cx = w / 2f
        val cy = h * 0.43f
        val ringRadius = minDim * 0.34f
        val beadRadius = minDim * 0.052f
        val imamRadius = minDim * 0.066f
        val hubRadius = minDim * 0.255f

        val visualBeadCount = 17
        val ratio = (count.toFloat() / target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val litBeads = if (isGoalPulse) {
            visualBeadCount
        } else {
            (ratio * visualBeadCount).toInt().coerceIn(0, visualBeadCount)
        }

        // Outer soft glow on round completion
        if (isGoalPulse) {
            glowPaint.alpha = 195
            canvas.drawCircle(cx, cy, ringRadius + beadRadius * 1.1f, glowPaint)
        }

        // Gold connecting cord
        canvas.drawCircle(cx, cy, ringRadius, cordPaint)

        // Hanging emerald tassel beneath the Imam bead (inspired by tasbeeh_3d.png)
        val imamX = cx
        val imamY = cy + ringRadius
        val tasselTopY = imamY + imamRadius * 0.92f
        val tasselHeight = minDim * 0.16f
        val tasselHalfTop = imamRadius * 0.56f
        val tasselHalfBottom = imamRadius * 1.05f

        tasselPath.reset()
        tasselPath.moveTo(imamX - tasselHalfTop, tasselTopY)
        tasselPath.lineTo(imamX + tasselHalfTop, tasselTopY)
        tasselPath.quadTo(
            imamX + tasselHalfBottom * 1.1f,
            tasselTopY + tasselHeight * 0.72f,
            imamX + tasselHalfBottom * 0.78f,
            tasselTopY + tasselHeight,
        )
        tasselPath.quadTo(
            imamX,
            tasselTopY + tasselHeight * 1.08f,
            imamX - tasselHalfBottom * 0.78f,
            tasselTopY + tasselHeight,
        )
        tasselPath.quadTo(
            imamX - tasselHalfBottom * 1.1f,
            tasselTopY + tasselHeight * 0.72f,
            imamX - tasselHalfTop,
            tasselTopY,
        )
        tasselPath.close()
        tasselPaint.color = emeraldMid
        canvas.drawPath(tasselPath, tasselPaint)

        // Subtle silk tassel strand lines
        tasselStrandPaint.strokeWidth = (minDim * 0.011f).coerceAtLeast(1f)
        for (s in -2..2) {
            val t = s / 2.5f
            val sx = imamX + tasselHalfTop * 0.72f * t
            val ex = imamX + tasselHalfBottom * 0.78f * t
            canvas.drawLine(sx, tasselTopY + tasselHeight * 0.12f, ex, tasselTopY + tasselHeight * 0.96f, tasselStrandPaint)
        }

        // Gold bead cap joining Imam bead to tassel
        capRect.set(
            imamX - imamRadius * 0.62f,
            imamY + imamRadius * 0.58f,
            imamX + imamRadius * 0.62f,
            imamY + imamRadius * 1.12f,
        )
        beadPaint.shader = RadialGradient(
            imamX - imamRadius * 0.18f,
            capRect.top + capRect.height() * 0.3f,
            imamRadius * 0.9f,
            intArrayOf(goldLight, goldPrimary, goldDark),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(capRect, imamRadius * 0.3f, imamRadius * 0.3f, beadPaint)
        beadPaint.shader = null

        // Inner glossy deep-emerald center medallion
        hubFillPaint.shader = RadialGradient(
            cx - hubRadius * 0.25f,
            cy - hubRadius * 0.25f,
            hubRadius * 1.25f,
            intArrayOf(emeraldMid, emeraldDeep, emeraldShadow),
            floatArrayOf(0f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, hubRadius, hubFillPaint)
        hubFillPaint.shader = null
        hubBorderPaint.color = if (isGoalPulse) goldLight else goldPrimary
        canvas.drawCircle(cx, cy, hubRadius, hubBorderPaint)

        // Spherical emerald beads around the ring (starting just past the Imam bead at 90°)
        val startAngleDeg = 90.0
        val stepDeg = 360.0 / (visualBeadCount + 2)
        for (i in 1..visualBeadCount) {
            val angleDeg = startAngleDeg + stepDeg * (i + 0.5)
            val rad = angleDeg * (PI / 180.0)
            val bx = cx + (ringRadius * cos(rad)).toFloat()
            val by = cy + (ringRadius * sin(rad)).toFloat()
            val isLit = i <= litBeads

            val colors = if (isLit) {
                intArrayOf(goldLight, goldPrimary, goldDark)
            } else {
                intArrayOf(emeraldLight, emeraldMid, emeraldDeep)
            }
            beadPaint.shader = RadialGradient(
                bx - beadRadius * 0.3f,
                by - beadRadius * 0.32f,
                beadRadius * 1.35f,
                colors,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(bx, by, beadRadius, beadPaint)
            beadPaint.shader = null
            canvas.drawCircle(bx, by, beadRadius, beadRimPaint)
        }

        // Metallic gold Imam bead at the bottom (+90°)
        beadPaint.shader = RadialGradient(
            imamX - imamRadius * 0.3f,
            imamY - imamRadius * 0.3f,
            imamRadius * 1.35f,
            intArrayOf(goldLight, goldPrimary, goldDark),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(imamX, imamY, imamRadius, beadPaint)
        beadPaint.shader = null
        canvas.drawCircle(imamX, imamY, imamRadius, beadRimPaint)

        // Short dhikr label inside upper medallion
        val shortLabel = if (dhikrLabel.length > 14) dhikrLabel.take(13) + "…" else dhikrLabel
        phraseTextPaint.textSize = (minDim * 0.068f).coerceAtLeast(8f)
        canvas.drawText(shortLabel, cx, cy - hubRadius * 0.42f, phraseTextPaint)

        // Prominent live count
        countTextPaint.textSize = (minDim * 0.195f).coerceAtLeast(14f)
        val countY = cy - (countTextPaint.descent() + countTextPaint.ascent()) / 2f + hubRadius * 0.05f
        canvas.drawText(count.toString(), cx, countY, countTextPaint)

        // Target denominator
        targetTextPaint.textSize = (minDim * 0.088f).coerceAtLeast(9f)
        canvas.drawText("/ $target", cx, cy + hubRadius * 0.56f, targetTextPaint)
    }
}
