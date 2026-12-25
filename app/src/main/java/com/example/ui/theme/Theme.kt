package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode

private val NoorDarkColorScheme = darkColorScheme(
    primary = NoorGold,
    onPrimary = NoorNavyDeep,
    primaryContainer = NoorNavyContainer,
    onPrimaryContainer = NoorGoldLight,
    secondary = NoorGoldLight,
    onSecondary = NoorNavyDeep,
    secondaryContainer = Color(0xFF23385E),
    onSecondaryContainer = NoorInkLight,
    tertiary = NoorEmeraldDark,
    onTertiary = NoorNavyDeep,
    background = NoorNavyDeep,
    onBackground = NoorInkLight,
    surface = NoorNavySurface,
    onSurface = NoorInkLight,
    surfaceVariant = NoorNavyContainer,
    onSurfaceVariant = NoorInkMutedDark,
    outline = NoorNavyBorder,
    outlineVariant = Color(0xFF1F3559),
    error = NoorErrorDark,
    onError = NoorNavyDeep,
)

private val NoorLightColorScheme = lightColorScheme(
    primary = NoorNavySurface,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EAF6),
    onPrimaryContainer = NoorNavyDeep,
    secondary = NoorGoldDeep,
    onSecondary = Color.White,
    secondaryContainer = NoorGoldSoftBg,
    onSecondaryContainer = Color(0xFF4A3710),
    tertiary = NoorEmeraldLight,
    onTertiary = Color.White,
    background = NoorIvoryBackground,
    onBackground = NoorInkDark,
    surface = NoorCardLight,
    onSurface = NoorInkDark,
    surfaceVariant = NoorSurfaceVariantLight,
    onSurfaceVariant = NoorInkMutedLight,
    outline = NoorOutlineLight,
    outlineVariant = Color(0xFFE5DFD2),
    error = NoorErrorLight,
    onError = Color.White,
)

val NoorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NoorTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val colorScheme = if (isDark) NoorDarkColorScheme else NoorLightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NoorTypography,
            shapes = NoorShapes,
            content = content,
        )
    }
}
