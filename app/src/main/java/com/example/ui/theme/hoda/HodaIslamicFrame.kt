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
 * Unified Hoda elevated 3D card container (Rule 1):
 * - Soft outer shadow: 6..10.dp (default 8.dp, darker in dark themes)
 * - Subtle vertical gradient: +6% lighter at top -> -4% darker at bottom
 * - Soft inner top depth shadow/highlight
 * - Single 1.dp #C5A45D border at 25% alpha (no extra inner borders or diamonds)
 * - Uniform 20.dp rounded corners
 */
@Composable
fun HodaIslamicCardFrame(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    backgroundBrush: Brush? = null,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = HodaTheme.spacing.cardElevation,
    outerBorderColor: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.25f),
    innerBorderColor: Color? = null,
    diamondColor: Color = HodaTheme.colors.MutedGold.copy(alpha = 0.25f),
    isOnDarkSurface: Boolean = HodaTheme.isDark,
    diamondSize: Dp = 0.dp,
    borderGap: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = HodaTheme.shapes.card.takeIf { cornerRadius == 20.dp }
        ?: androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)

    val resolvedElevation = elevation.coerceIn(6.dp, 10.dp)
    val ambientShadow = if (isOnDarkSurface) {
        Color.Black.copy(alpha = 0.58f)
    } else {
        Color(0xFF013B2C).copy(alpha = 0.14f)
    }
    val spotShadow = if (isOnDarkSurface) {
        Color.Black.copy(alpha = 0.72f)
    } else {
        Color(0xFF013B2C).copy(alpha = 0.20f)
    }

    val topTint = if (isOnDarkSurface) {
        Color(0xFFEFECE6).copy(alpha = 0.06f)
    } else {
        Color(0xFFFFFDF8).copy(alpha = 0.06f)
    }
    val bottomShade = if (isOnDarkSurface) {
        Color(0xFF080A09).copy(alpha = 0.04f)
    } else {
        Color(0xFF013B2C).copy(alpha = 0.04f)
    }

    val cardBrush = backgroundBrush ?: Brush.verticalGradient(
        colors = listOf(
            blendOver(containerColor, topTint),
            blendOver(containerColor, bottomShade),
        ),
    )

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = resolvedElevation,
                shape = shape,
                clip = false,
                ambientColor = ambientShadow,
                spotColor = spotShadow,
            )
            .clip(shape)
            .background(cardBrush, shape)
            .then(clickableModifier)
            .drawWithContent {
                drawContent()

                // Very subtle top inner shadow/bevel for soft 3D lift
                val innerDepthHeight = 6.dp.toPx().coerceAtMost(size.height * 0.20f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (isOnDarkSurface) Color(0xFFFFFFFF).copy(alpha = 0.05f)
                            else Color(0xFFFFFFFF).copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = innerDepthHeight,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, innerDepthHeight),
                )

                // Single 1.dp #C5A45D border at 25% alpha
                val borderWidthPx = 1.dp.toPx()
                val inset = borderWidthPx / 2f
                val radiusPx = (cornerRadius.toPx() - inset).coerceAtLeast(2f)
                val borderW = (size.width - inset * 2f).coerceAtLeast(0f)
                val borderH = (size.height - inset * 2f).coerceAtLeast(0f)
                drawRoundRect(
                    color = outerBorderColor,
                    topLeft = Offset(inset, inset),
                    size = Size(borderW, borderH),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = borderWidthPx),
                )
            },
        content = content,
    )
}

private fun blendOver(base: Color, overlay: Color): Color {
    val a = overlay.alpha
    val inv = 1f - a
    return Color(
        red = (base.red * inv + overlay.red * a).coerceIn(0f, 1f),
        green = (base.green * inv + overlay.green * a).coerceIn(0f, 1f),
        blue = (base.blue * inv + overlay.blue * a).coerceIn(0f, 1f),
        alpha = base.alpha,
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
