package com.example.ui.theme.hoda

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Unified Hoda Islamic geometric card frame:
 * - Outer border: 1.dp calm gold (#C5A45D) at 40% alpha
 * - Gap: 3.dp between outer and inner lines
 * - Inner border: 0.5.dp primary emerald (#013B2C) at 15% alpha (adapted subtly on dark surfaces
 *   so the double-line rhythm stays legible without distracting from text)
 * - Four corner ornaments: delicate 6.dp rotated gold diamonds
 */
@Composable
fun HodaIslamicCardFrame(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    backgroundBrush: Brush? = null,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = HodaTheme.spacing.cardElevation,
    outerBorderColor: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.40f),
    innerBorderColor: Color? = null,
    diamondColor: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.85f),
    isOnDarkSurface: Boolean = HodaTheme.isDark,
    diamondSize: Dp = 6.dp,
    borderGap: Dp = 3.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = HodaTheme.shapes.card.takeIf { cornerRadius == 20.dp }
        ?: androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)
    val resolvedInnerBorderColor = innerBorderColor ?: if (isOnDarkSurface) {
        HodaTheme.colors.MutedGoldSoft.copy(alpha = 0.18f)
    } else {
        HodaTheme.colors.PrimaryEmerald.copy(alpha = 0.15f)
    }

    val backgroundModifier = if (backgroundBrush != null) {
        Modifier.background(backgroundBrush, shape)
    } else {
        Modifier.background(containerColor, shape)
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .shadow(elevation = elevation, shape = shape, clip = false)
            .clip(shape)
            .then(backgroundModifier)
            .then(clickableModifier)
            .drawWithContent {
                drawContent()

                val outerStrokePx = 1.dp.toPx()
                val innerStrokePx = 0.5.dp.toPx()
                val gapPx = borderGap.toPx()
                val outerInset = outerStrokePx / 2f
                val innerInset = outerStrokePx + gapPx + innerStrokePx / 2f
                val outerRadiusPx = (cornerRadius.toPx() - outerInset).coerceAtLeast(2f)
                val innerRadiusPx = (cornerRadius.toPx() - innerInset).coerceAtLeast(1f)

                // Outer 1dp calm gold hairline (40% alpha)
                val outerW = (size.width - outerInset * 2f).coerceAtLeast(0f)
                val outerH = (size.height - outerInset * 2f).coerceAtLeast(0f)
                drawRoundRect(
                    color = outerBorderColor,
                    topLeft = Offset(outerInset, outerInset),
                    size = Size(outerW, outerH),
                    cornerRadius = CornerRadius(outerRadiusPx, outerRadiusPx),
                    style = Stroke(width = outerStrokePx),
                )

                // Inner 0.5dp emerald hairline (15% alpha) separated by 3dp gap
                val innerW = (size.width - innerInset * 2f).coerceAtLeast(0f)
                val innerH = (size.height - innerInset * 2f).coerceAtLeast(0f)
                if (innerW > 4f && innerH > 4f) {
                    drawRoundRect(
                        color = resolvedInnerBorderColor,
                        topLeft = Offset(innerInset, innerInset),
                        size = Size(innerW, innerH),
                        cornerRadius = CornerRadius(innerRadiusPx, innerRadiusPx),
                        style = Stroke(width = innerStrokePx),
                    )
                }

                // Four delicate corner diamonds (6dp tip-to-tip) placed neatly inside the corners
                val halfD = (diamondSize.toPx() / 2f)
                val cornerOffset = (outerStrokePx + gapPx + innerStrokePx + halfD).coerceAtMost(
                    minOf(size.width, size.height) * 0.22f,
                )
                val centers = listOf(
                    Offset(cornerOffset, cornerOffset),
                    Offset(size.width - cornerOffset, cornerOffset),
                    Offset(cornerOffset, size.height - cornerOffset),
                    Offset(size.width - cornerOffset, size.height - cornerOffset),
                )
                val path = Path()
                centers.forEach { c ->
                    path.reset()
                    path.moveTo(c.x, c.y - halfD)
                    path.lineTo(c.x + halfD, c.y)
                    path.lineTo(c.x, c.y + halfD)
                    path.lineTo(c.x - halfD, c.y)
                    path.close()
                    drawPath(path = path, color = diamondColor)
                }
            },
        content = content,
    )
}

/**
 * Thin calm gold hairline rule used directly under headers and above the bottom navigation bar.
 */
@Composable
fun HodaGoldHairline(
    modifier: Modifier = Modifier,
    color: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.48f),
    thickness: Dp = 1.dp,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness),
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = thickness.toPx(),
        )
    }
}

/**
 * Ornamental row/section divider replacing plain horizontal lines:
 * subtle gold hairlines tapering into a small centered diamond flanked by two fine dots.
 */
@Composable
fun HodaOrnamentDivider(
    modifier: Modifier = Modifier,
    color: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.45f),
    diamondColor: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.80f),
    horizontalPadding: Dp = 0.dp,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(10.dp),
    ) {
        val midY = size.height / 2f
        val midX = size.width / 2f
        val centerGap = 16.dp.toPx()
        val lineStroke = 0.75.dp.toPx()

        if (size.width > centerGap * 2.5f) {
            drawLine(
                color = color,
                start = Offset(0f, midY),
                end = Offset(midX - centerGap, midY),
                strokeWidth = lineStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(midX + centerGap, midY),
                end = Offset(size.width, midY),
                strokeWidth = lineStroke,
                cap = StrokeCap.Round,
            )
        }

        // Flanking fine dots
        val dotOffset = 9.dp.toPx()
        val dotRadius = 1.5.dp.toPx()
        drawCircle(color = color, radius = dotRadius, center = Offset(midX - dotOffset, midY))
        drawCircle(color = color, radius = dotRadius, center = Offset(midX + dotOffset, midY))

        // Center delicate diamond (6dp height)
        val halfD = 3.dp.toPx()
        val diamond = Path().apply {
            moveTo(midX, midY - halfD)
            lineTo(midX + halfD, midY)
            lineTo(midX, midY + halfD)
            lineTo(midX - halfD, midY)
            close()
        }
        drawPath(path = diamond, color = diamondColor)
    }
}
