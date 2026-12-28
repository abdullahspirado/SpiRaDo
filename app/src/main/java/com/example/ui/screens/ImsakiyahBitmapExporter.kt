package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.prayer.ImsakiyahMonthSheet
import java.io.File
import java.io.FileOutputStream

/**
 * Renders an entire monthly [ImsakiyahMonthSheet] to a high-resolution emerald/cream/gold PNG
 * and shares it via [FileProvider] + [Intent.ACTION_SEND] with zero storage permissions.
 */
object ImsakiyahBitmapExporter {

    private const val IMAGE_WIDTH = 1600
    private const val OUTER_MARGIN = 36f
    private const val HEADER_HEIGHT = 210f
    private const val TABLE_HEADER_HEIGHT = 78f
    private const val ROW_HEIGHT = 54f
    private const val FOOTER_HEIGHT = 76f

    // Column fractions from RIGHT (RTL start) to LEFT (RTL end), summing to 1.0f
    private val COL_FRACTIONS = floatArrayOf(
        0.135f, // اليوم
        0.135f, // الهجري
        0.105f, // الإمساك
        0.100f, // الفجر
        0.100f, // الشروق
        0.100f, // الظهر
        0.100f, // العصر
        0.125f, // المغرب (الإفطار)
        0.100f, // العشاء
    )

    private val COL_HEADERS = arrayOf(
        "اليوم",
        "الهجري",
        "الإمساك",
        "الفجر",
        "الشروق",
        "الظهر",
        "العصر",
        "المغرب (الإفطار)",
        "العشاء",
    )

    fun renderToBitmap(
        context: Context,
        sheet: ImsakiyahMonthSheet,
    ): Bitmap {
        val totalHeight = (
            OUTER_MARGIN +
                HEADER_HEIGHT +
                TABLE_HEADER_HEIGHT +
                (sheet.rows.size * ROW_HEIGHT) +
                FOOTER_HEIGHT +
                OUTER_MARGIN
            ).toInt()

        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val emerald = Color.parseColor("#013B2C")
        val emeraldDeep = Color.parseColor("#012E22")
        val gold = Color.parseColor("#C5A45D")
        val goldSoft = Color.parseColor("#66C5A45D")
        val creamBg = Color.parseColor("#FBF7EA")
        val white = Color.parseColor("#FFFFFF")
        val altRowBg = Color.parseColor("#F5F1E6")
        val ramadanBg = Color.parseColor("#FDF1D0")
        val todayBg = Color.parseColor("#D8EFE7")
        val inkPrimary = Color.parseColor("#1E2E29")
        val inkSecondary = Color.parseColor("#556660")
        val maghribAccent = Color.parseColor("#8A6218")

        // Background parchment canvas
        canvas.drawColor(creamBg)

        val cardLeft = OUTER_MARGIN
        val cardTop = OUTER_MARGIN
        val cardRight = IMAGE_WIDTH - OUTER_MARGIN
        val cardBottom = totalHeight - OUTER_MARGIN
        val tableWidth = cardRight - cardLeft

        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        fillPaint.color = white
        canvas.drawRoundRect(cardRect, 28f, 28f, fillPaint)

        // Header emerald block
        val headerRect = RectF(cardLeft, cardTop, cardRight, cardTop + HEADER_HEIGHT)
        fillPaint.color = emeraldDeep
        canvas.drawRoundRect(headerRect, 28f, 28f, fillPaint)
        // Square off header bottom corners cleanly
        canvas.drawRect(
            cardLeft,
            cardTop + HEADER_HEIGHT - 28f,
            cardRight,
            cardTop + HEADER_HEIGHT,
            fillPaint,
        )

        // Double gold rules inside header
        strokePaint.color = gold
        strokePaint.strokeWidth = 3f
        canvas.drawLine(cardLeft + 28f, cardTop + 20f, cardRight - 28f, cardTop + 20f, strokePaint)
        canvas.drawLine(cardLeft + 28f, cardTop + HEADER_HEIGHT - 16f, cardRight - 28f, cardTop + HEADER_HEIGHT - 16f, strokePaint)
        strokePaint.strokeWidth = 1.4f
        strokePaint.color = Color.parseColor("#B3C5A45D")
        canvas.drawLine(cardLeft + 28f, cardTop + 28f, cardRight - 28f, cardTop + 28f, strokePaint)
        canvas.drawLine(cardLeft + 28f, cardTop + HEADER_HEIGHT - 24f, cardRight - 28f, cardTop + HEADER_HEIGHT - 24f, strokePaint)

        val boldTypeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val normalTypeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            textSize = 46f
            textAlign = Paint.Align.CENTER
            typeface = boldTypeface
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = creamBg
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = boldTypeface
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8E6DF")
            textSize = 23f
            textAlign = Paint.Align.CENTER
            typeface = normalTypeface
        }

        val cx = IMAGE_WIDTH / 2f
        val appTitle = context.getString(R.string.app_name)
        val imsakiyahLabel = context.getString(R.string.imsakiyah_title)
        canvas.drawText("◆  $appTitle — $imsakiyahLabel  ◆", cx, cardTop + 82f, titlePaint)
        canvas.drawText("${sheet.monthNameAr} ${sheet.year} م", cx, cardTop + 128f, subtitlePaint)
        val cityLine = if (sheet.countryNameAr.isNotBlank()) {
            "${sheet.cityNameAr}، ${sheet.countryNameAr}"
        } else {
            sheet.cityNameAr
        }
        val metaLine = listOf(cityLine, sheet.hijriSpanLabel).filter { it.isNotBlank() }.joinToString("  •  ")
        canvas.drawText(metaLine, cx, cardTop + 168f, metaPaint)

        // Compute RTL column right/left bounds
        val colRight = FloatArray(COL_FRACTIONS.size)
        val colLeft = FloatArray(COL_FRACTIONS.size)
        var cursorX = cardRight
        for (i in COL_FRACTIONS.indices) {
            val w = tableWidth * COL_FRACTIONS[i]
            colRight[i] = cursorX
            colLeft[i] = cursorX - w
            cursorX -= w
        }

        // Table Header Row
        val thTop = cardTop + HEADER_HEIGHT
        val thBottom = thTop + TABLE_HEADER_HEIGHT
        fillPaint.color = emerald
        canvas.drawRect(cardLeft, thTop, cardRight, thBottom, fillPaint)

        val thTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = creamBg
            textSize = 21f
            textAlign = Paint.Align.CENTER
            typeface = boldTypeface
        }
        for (i in COL_HEADERS.indices) {
            val midX = (colLeft[i] + colRight[i]) / 2f
            val baseY = (thTop + thBottom) / 2f + 8f
            canvas.drawText(COL_HEADERS[i], midX, baseY, thTextPaint)
            if (i < COL_HEADERS.lastIndex) {
                strokePaint.color = goldSoft
                strokePaint.strokeWidth = 1f
                canvas.drawLine(colLeft[i], thTop + 10f, colLeft[i], thBottom - 10f, strokePaint)
            }
        }

        // Table Data Rows
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = normalTypeface
        }
        val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = boldTypeface
        }

        var rowTop = thBottom
        sheet.rows.forEachIndexed { index, row ->
            val rowBottom = rowTop + ROW_HEIGHT
            fillPaint.color = when {
                row.isToday -> todayBg
                row.isRamadan -> ramadanBg
                index % 2 == 1 -> altRowBg
                else -> white
            }
            canvas.drawRect(cardLeft, rowTop, cardRight, rowBottom, fillPaint)

            if (row.isToday) {
                fillPaint.color = emerald
                canvas.drawRect(cardRight - 6f, rowTop, cardRight, rowBottom, fillPaint)
                canvas.drawRect(cardLeft, rowTop, cardLeft + 6f, rowBottom, fillPaint)
            }

            val values = arrayOf(
                row.dayLabelAr,
                row.hijriShortText,
                row.imsakText,
                row.fajrText,
                row.sunriseText,
                row.dhuhrText,
                row.asrText,
                row.maghribText,
                row.ishaText,
            )

            val baseY = (rowTop + rowBottom) / 2f + 7f
            for (i in values.indices) {
                val midX = (colLeft[i] + colRight[i]) / 2f
                val paint = when {
                    row.isToday || i == 0 || i == 2 || i == 7 -> cellBoldPaint
                    else -> cellPaint
                }
                paint.color = when {
                    i == 7 -> maghribAccent
                    i == 1 -> inkSecondary
                    else -> inkPrimary
                }
                canvas.drawText(values[i], midX, baseY, paint)
                if (i < values.lastIndex) {
                    strokePaint.color = Color.parseColor("#26C5A45D")
                    strokePaint.strokeWidth = 1f
                    canvas.drawLine(colLeft[i], rowTop, colLeft[i], rowBottom, strokePaint)
                }
            }

            strokePaint.color = Color.parseColor("#44C5A45D")
            strokePaint.strokeWidth = 1f
            canvas.drawLine(cardLeft, rowBottom, cardRight, rowBottom, strokePaint)
            rowTop = rowBottom
        }

        // Footer Note
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSecondary
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = normalTypeface
        }
        val footerNote = "${context.getString(R.string.imsakiyah_imsak_note)}  •  ${context.getString(R.string.imsakiyah_ramadan_legend)}"
        canvas.drawText(footerNote, cx, rowTop + 44f, footerPaint)

        // Outer gold frame around entire card
        strokePaint.color = gold
        strokePaint.strokeWidth = 2.5f
        canvas.drawRoundRect(cardRect, 28f, 28f, strokePaint)

        return bitmap
    }

    fun exportAndShare(
        context: Context,
        sheet: ImsakiyahMonthSheet,
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "imsakiyah").apply { mkdirs() }
        val file = File(dir, "imsakiyah_${sheet.year}_${sheet.month}.png")
        val bitmap = renderToBitmap(context, sheet)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } finally {
            bitmap.recycle()
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "${context.getString(R.string.app_name)} - ${context.getString(R.string.imsakiyah_title)} ${sheet.monthNameAr} ${sheet.year}",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.imsakiyah_share_chooser_title),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
