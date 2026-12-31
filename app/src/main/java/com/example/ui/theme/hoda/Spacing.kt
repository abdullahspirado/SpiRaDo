package com.example.ui.theme.hoda

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Strict Hoda spacing scale (4, 8, 12, 16, 20, 24 dp only) and soft elevation tokens (1–2 dp).
 */
@Immutable
data class HodaSpacingTokens(
    val none: Dp = 0.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val hairline: Dp = 1.dp,
    val cardElevation: Dp = 8.dp,
    val heroElevation: Dp = 10.dp,
    val bottomBarHeight: Dp = 64.dp,
    val minTouchTarget: Dp = 48.dp,
    val shortcutTileSize: Dp = 64.dp,
    val shortcutIconSize: Dp = 32.dp,
    val heroDomeSize: Dp = 96.dp,
)

val HodaSpacing = HodaSpacingTokens()
