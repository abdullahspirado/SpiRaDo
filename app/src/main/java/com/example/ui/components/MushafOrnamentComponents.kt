package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.MushafSurah
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.hoda.HodaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class PaperGrainDot(
    val xFraction: Float,
    val yFraction: Float,
    val radiusPx: Float,
    val alpha: Float,
    val isDarkTone: Boolean,
)

/**
 * Authentic printed Mushaf page container:
 * - Total frame thickness is strictly **6.dp**:
 *   1.dp outer calm gold (#C5A45D) + 4.dp emerald band (#013B2C) with repeating cream (#FBF7EA)
 *   Islamic diamond-and-dot pattern + 1.dp inner calm gold (#C5A45D).
 * - Four delicate 8-point corner rosette ornaments anchored cleanly at the frame corners.
 * - Warm paper background (#FBF7EA in light mode) with ultra-subtle parchment grain texture
 *   so it evokes a printed Mushaf without reducing verse readability.
 */
@Composable
fun MushafPrintedPageFrame(
    pageNumber: Int,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val paperBg = if (isNightMode) HodaColors.MushafPaperDark else HodaColors.MushafPaper
    val goldColor = HodaColors.MutedGold
    val emeraldBand = HodaColors.PrimaryEmerald
    val creamMotif = if (isNightMode) HodaColors.MutedGoldSoft.copy(alpha = 0.65f) else HodaColors.MushafPaper

    val grainDots = remember(pageNumber, isNightMode) {
        val rng = Random(pageNumber * 7919 + 42)
        val count = if (isNightMode) 120 else 180
        List(count) {
            PaperGrainDot(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                radiusPx = 0.8f + rng.nextFloat() * 1.4f,
                alpha = if (isNightMode) {
                    0.015f + rng.nextFloat() * 0.02f
                } else {
                    0.022f + rng.nextFloat() * 0.028f
                },
                isDarkTone = rng.nextBoolean(),
            )
        }
    }

    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .shadow(elevation = if (isNightMode) 2.dp else 3.dp, shape = shape, clip = false)
            .clip(shape)
            .background(paperBg, shape)
            .drawWithContent {
                // 1. Subtle warm parchment fiber wash + faint grain specks underneath text
                val edgeTint = if (isNightMode) {
                    Color.Black.copy(alpha = 0.22f)
                } else {
                    HodaColors.MutedGold.copy(alpha = 0.055f)
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, edgeTint),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = maxOf(size.width, size.height) * 0.72f,
                    ),
                )
                val warmSpeckColor = if (isNightMode) HodaColors.MutedGoldSoft else Color(0xFF9E8759)
                val lightSpeckColor = if (isNightMode) Color.White else Color(0xFFFFFDF6)
                grainDots.forEach { dot ->
                    drawCircle(
                        color = (if (dot.isDarkTone) warmSpeckColor else lightSpeckColor)
                            .copy(alpha = dot.alpha),
                        radius = dot.radiusPx,
                        center = Offset(dot.xFraction * size.width, dot.yFraction * size.height),
                    )
                }

                // 2. Render page content strictly inside frame padding
                drawContent()

                // 3. Draw exact 6.dp printed Mushaf border ON TOP of the outer 6.dp perimeter
                drawMushafBorder6dp(
                    outerGold = goldColor,
                    emeraldBand = emeraldBand,
                    innerGold = goldColor,
                    creamMotif = creamMotif,
                    cornerRadiusPx = cornerRadius.toPx(),
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            content = content,
        )
    }
}

private fun DrawScope.drawMushafBorder6dp(
    outerGold: Color,
    emeraldBand: Color,
    innerGold: Color,
    creamMotif: Color,
    cornerRadiusPx: Float,
) {
    val outerStroke = 1.dp.toPx()
    val bandWidth = 4.dp.toPx()
    val innerStroke = 1.dp.toPx()
    val totalFrame = outerStroke + bandWidth + innerStroke // exactly 6.dp

    if (size.width <= totalFrame * 4f || size.height <= totalFrame * 4f) return

    // Middle emerald band (4.dp wide centered at 3.dp inset)
    val bandInset = outerStroke + bandWidth / 2f
    drawRoundRect(
        color = emeraldBand,
        topLeft = Offset(bandInset, bandInset),
        size = Size(size.width - bandInset * 2f, size.height - bandInset * 2f),
        cornerRadius = CornerRadius(
            (cornerRadiusPx - bandInset).coerceAtLeast(1f),
            (cornerRadiusPx - bandInset).coerceAtLeast(1f),
        ),
        style = Stroke(width = bandWidth),
    )

    // Repeating cream Islamic diamond-and-dot pattern along all 4 emerald strips
    val stepPx = 10.dp.toPx()
    val diamondHalf = 1.35.dp.toPx()
    val dotRadius = 0.55.dp.toPx()
    val cornerClearance = totalFrame + 7.dp.toPx()
    val motifPath = Path()

    fun drawDiamondMotif(cx: Float, cy: Float) {
        motifPath.reset()
        motifPath.moveTo(cx, cy - diamondHalf)
        motifPath.lineTo(cx + diamondHalf, cy)
        motifPath.lineTo(cx, cy + diamondHalf)
        motifPath.lineTo(cx - diamondHalf, cy)
        motifPath.close()
        drawPath(path = motifPath, color = creamMotif.copy(alpha = 0.90f))
    }

    // Top & bottom edges
    val topY = bandInset
    val bottomY = size.height - bandInset
    var x = cornerClearance
    val endX = size.width - cornerClearance
    var toggle = false
    while (x <= endX) {
        if (!toggle) {
            drawDiamondMotif(x, topY)
            drawDiamondMotif(x, bottomY)
        } else {
            drawCircle(creamMotif.copy(alpha = 0.72f), dotRadius, Offset(x, topY))
            drawCircle(creamMotif.copy(alpha = 0.72f), dotRadius, Offset(x, bottomY))
        }
        x += stepPx / 2f
        toggle = !toggle
    }

    // Left & right edges
    val leftX = bandInset
    val rightX = size.width - bandInset
    var y = cornerClearance
    val endY = size.height - cornerClearance
    toggle = false
    while (y <= endY) {
        if (!toggle) {
            drawDiamondMotif(leftX, y)
            drawDiamondMotif(rightX, y)
        } else {
            drawCircle(creamMotif.copy(alpha = 0.72f), dotRadius, Offset(leftX, y))
            drawCircle(creamMotif.copy(alpha = 0.72f), dotRadius, Offset(rightX, y))
        }
        y += stepPx / 2f
        toggle = !toggle
    }

    // Outer 1.dp calm gold line
    val outerInset = outerStroke / 2f
    drawRoundRect(
        color = outerGold,
        topLeft = Offset(outerInset, outerInset),
        size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
        cornerRadius = CornerRadius(
            (cornerRadiusPx - outerInset).coerceAtLeast(1f),
            (cornerRadiusPx - outerInset).coerceAtLeast(1f),
        ),
        style = Stroke(width = outerStroke),
    )

    // Inner 1.dp calm gold line
    val innerInset = outerStroke + bandWidth + innerStroke / 2f
    drawRoundRect(
        color = innerGold,
        topLeft = Offset(innerInset, innerInset),
        size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
        cornerRadius = CornerRadius(
            (cornerRadiusPx - innerInset).coerceAtLeast(1f),
            (cornerRadiusPx - innerInset).coerceAtLeast(1f),
        ),
        style = Stroke(width = innerStroke),
    )

    // Four delicate corner 8-point Islamic rosettes right inside the 6.dp frame corners
    val cornerCenterInset = 4.dp.toPx()
    val rosetteRadius = 3.2.dp.toPx()
    val corners = listOf(
        Offset(cornerCenterInset, cornerCenterInset),
        Offset(size.width - cornerCenterInset, cornerCenterInset),
        Offset(cornerCenterInset, size.height - cornerCenterInset),
        Offset(size.width - cornerCenterInset, size.height - cornerCenterInset),
    )
    corners.forEach { center ->
        drawCircle(color = emeraldBand, radius = rosetteRadius + 0.6.dp.toPx(), center = center)
        drawEightPointStar(
            center = center,
            outerRadius = rosetteRadius,
            innerRadius = rosetteRadius * 0.56f,
            color = outerGold,
        )
        drawCircle(
            color = creamMotif,
            radius = rosetteRadius * 0.28f,
            center = center,
        )
    }
}

private fun DrawScope.drawEightPointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color,
) {
    val path = Path()
    val totalPoints = 16
    for (i in 0 until totalPoints) {
        val angle = (i * 2.0 * PI / totalPoints) - PI / 2.0
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val px = center.x + (r * cos(angle)).toFloat()
        val py = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}

/**
 * Printed Mushaf style margin header inside the page frame showing the Juz badge
 * (and a subtle indicator when a new Juz starts on this page), alternating sides
 * between odd/even pages like a traditional printed Mushaf spread.
 */
@Composable
fun MushafPageMarginHeader(
    pageNumber: Int,
    juzNumber: Int,
    surahSummaryAr: String,
    isOddPage: Boolean,
    isJuzStartPage: Boolean,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val goldColor = HodaColors.MutedGold
    val metaTextColor = if (isNightMode) HodaColors.MutedGoldSoft else HodaColors.MushafMetaLight
    val juzPillBg = if (isNightMode) HodaColors.PrimaryEmerald.copy(alpha = 0.72f) else HodaColors.PrimaryEmerald
    val juzTextColor = HodaColors.MushafPaper
    val juzLabel = "الجزء ${MushafFormatting.toArabicIndicDigits(juzNumber)}"

    val juzBadge: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isJuzStartPage) juzPillBg else Color.Transparent)
                .padding(horizontal = if (isJuzStartPage) 7.dp else 2.dp, vertical = 2.dp)
                .testTag("mushaf_page_juz_margin_$pageNumber"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(modifier = Modifier.size(6.dp)) {
                drawEightPointStar(
                    center = Offset(size.width / 2f, size.height / 2f),
                    outerRadius = size.minDimension / 2f,
                    innerRadius = size.minDimension * 0.28f,
                    color = goldColor,
                )
            }
            Text(
                text = juzLabel,
                fontFamily = AmiriFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (isJuzStartPage) juzTextColor else metaTextColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }

    val surahMarginLabel: @Composable () -> Unit = {
        Text(
            text = surahSummaryAr,
            fontFamily = AmiriFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = metaTextColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isOddPage) {
                juzBadge()
                surahMarginLabel()
            } else {
                surahMarginLabel()
                juzBadge()
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp),
        ) {
            drawLine(
                color = goldColor.copy(alpha = 0.35f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 0.6.dp.toPx(),
            )
        }
    }
}

/**
 * Ornate printed-Mushaf Surah header banner:
 * - Double thin calm gold lines above and below
 * - Illuminated cream-gold center band with side rosette cartouche ornaments
 * - Centered bold Surah title in Amiri font
 * - Revelation type (مكية / مدنية) and ayah count preserved clearly on the flanks
 */
@Composable
fun MushafSurahHeaderBanner(
    surah: MushafSurah,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val bannerBg = if (isNightMode) HodaColors.MushafBannerDark else HodaColors.MushafBannerLight
    val goldColor = HodaColors.MutedGold
    val emeraldAccent = if (isNightMode) HodaColors.MutedGoldSoft.copy(alpha = 0.45f) else HodaColors.PrimaryEmerald
    val titleColor = if (isNightMode) HodaColors.MutedGoldSoft else HodaColors.MushafRosetteTextLight
    val metaColor = if (isNightMode) HodaColors.DarkSecondaryText else HodaColors.MushafMetaLight

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mushaf_surah_header_${surah.number}"),
    ) {
        // Double thin gold line above
        DoubleGoldRule(goldColor = goldColor)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            emeraldAccent.copy(alpha = if (isNightMode) 0.16f else 0.08f),
                            bannerBg,
                            bannerBg,
                            emeraldAccent.copy(alpha = if (isNightMode) 0.16f else 0.08f),
                        ),
                    ),
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SurahSideOrnament(
                        goldColor = goldColor,
                        emeraldColor = emeraldAccent,
                    )
                    Text(
                        text = surah.revelationTypeAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }

                Text(
                    text = "سورة ${surah.nameAr}",
                    fontFamily = AmiriFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    color = titleColor,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${MushafFormatting.toArabicIndicDigits(surah.ayahCount)} آية",
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    SurahSideOrnament(
                        goldColor = goldColor,
                        emeraldColor = emeraldAccent,
                    )
                }
            }
        }

        // Double thin gold line below
        DoubleGoldRule(goldColor = goldColor)
    }
}

@Composable
private fun DoubleGoldRule(goldColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp),
    ) {
        drawLine(
            color = goldColor,
            start = Offset(0f, 0.75.dp.toPx()),
            end = Offset(size.width, 0.75.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = goldColor.copy(alpha = 0.70f),
            start = Offset(0f, 3.25.dp.toPx()),
            end = Offset(size.width, 3.25.dp.toPx()),
            strokeWidth = 0.75.dp.toPx(),
        )
    }
}

@Composable
private fun SurahSideOrnament(
    goldColor: Color,
    emeraldColor: Color,
) {
    Canvas(
        modifier = Modifier
            .width(12.dp)
            .height(22.dp),
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = 4.6.dp.toPx()

        // Vertical flanking hairlines
        drawLine(
            color = goldColor.copy(alpha = 0.7f),
            start = Offset(cx, 0f),
            end = Offset(cx, cy - r - 1.dp.toPx()),
            strokeWidth = 0.8.dp.toPx(),
        )
        drawLine(
            color = goldColor.copy(alpha = 0.7f),
            start = Offset(cx, cy + r + 1.dp.toPx()),
            end = Offset(cx, size.height),
            strokeWidth = 0.8.dp.toPx(),
        )

        // Centered miniature 8-point rosette
        drawEightPointStar(
            center = Offset(cx, cy),
            outerRadius = r,
            innerRadius = r * 0.56f,
            color = goldColor,
        )
        drawCircle(
            color = emeraldColor,
            radius = r * 0.34f,
            center = Offset(cx, cy),
        )
    }
}

/**
 * Small circular golden rosette enclosing an Arabic-Indic ayah number.
 * Sized strictly within the line's fontSize so it never towers over the verse text.
 */
@Composable
fun MushafAyahRosetteMarker(
    ayahNumber: Int,
    fontSizeSp: Float,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val digits = remember(ayahNumber) { MushafFormatting.toArabicIndicDigits(ayahNumber) }
    val goldColor = HodaColors.MutedGold
    val innerFill = if (isNightMode) HodaColors.MushafPaperDark else HodaColors.MushafPaper
    val textColor = if (isNightMode) HodaColors.MutedGoldSoft else HodaColors.MushafRosetteTextLight
    val digitScale = when {
        digits.length >= 3 -> 0.37f
        digits.length == 2 -> 0.44f
        else -> 0.50f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.46f
            // Crisp 8-petal golden rosette ring
            drawEightPointStar(
                center = center,
                outerRadius = maxR,
                innerRadius = maxR * 0.78f,
                color = goldColor,
            )
            // Warm paper inner medallion for clear figure-ground contrast
            drawCircle(
                color = innerFill,
                radius = maxR * 0.72f,
                center = center,
            )
            // Fine inner golden circle
            drawCircle(
                color = goldColor.copy(alpha = 0.85f),
                radius = maxR * 0.68f,
                center = center,
                style = Stroke(width = 0.75.dp.toPx()),
            )
        }
        Text(
            text = digits,
            fontFamily = AmiriFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (fontSizeSp * digitScale).sp,
            lineHeight = (fontSizeSp * digitScale).sp,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}
