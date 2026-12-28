package com.example.ui.theme.hoda

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.domain.model.AppThemeMode

private val HodaLightColorScheme = lightColorScheme(
    primary = HodaColors.PrimaryEmerald,
    onPrimary = HodaColors.OnEmerald,
    primaryContainer = HodaColors.EmeraldSoftLight,
    onPrimaryContainer = HodaColors.PrimaryEmerald,
    secondary = HodaColors.MutedGoldDeep,
    onSecondary = HodaColors.OnEmerald,
    secondaryContainer = HodaColors.MutedGoldContainerLight,
    onSecondaryContainer = HodaColors.PrimaryText,
    tertiary = HodaColors.EmeraldGradientLight,
    onTertiary = HodaColors.OnEmerald,
    background = HodaColors.CreamBackground,
    onBackground = HodaColors.PrimaryText,
    surface = HodaColors.WhiteCard,
    onSurface = HodaColors.PrimaryText,
    surfaceVariant = HodaColors.LightSurfaceVariant,
    onSurfaceVariant = HodaColors.SecondaryText,
    outline = HodaColors.LightOutline,
    outlineVariant = HodaColors.LightOutlineSubtle,
    error = HodaColors.ErrorLight,
    onError = HodaColors.OnEmerald,
)

private val HodaDarkColorScheme = darkColorScheme(
    primary = HodaColors.EmeraldAccentDark,
    onPrimary = HodaColors.DarkBackground,
    primaryContainer = HodaColors.EmeraldSoftDark,
    onPrimaryContainer = HodaColors.DarkPrimaryText,
    secondary = HodaColors.MutedGold,
    onSecondary = HodaColors.DarkBackground,
    secondaryContainer = HodaColors.DarkSurfaceVariant,
    onSecondaryContainer = HodaColors.MutedGoldSoft,
    tertiary = HodaColors.EmeraldGradientLight,
    onTertiary = HodaColors.OnEmerald,
    background = HodaColors.DarkBackground,
    onBackground = HodaColors.DarkPrimaryText,
    surface = HodaColors.DarkCard,
    onSurface = HodaColors.DarkPrimaryText,
    surfaceVariant = HodaColors.DarkSurfaceVariant,
    onSurfaceVariant = HodaColors.DarkSecondaryText,
    outline = HodaColors.DarkOutline,
    outlineVariant = HodaColors.DarkOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.DarkBackground,
)

val LocalHodaSpacing = staticCompositionLocalOf { HodaSpacing }
val LocalHodaIsDark = staticCompositionLocalOf { false }

object HodaTheme {
    val colors: HodaColors = HodaColors
    val spacing: HodaSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalHodaSpacing.current
    val shapes: HodaShapeTokens = HodaShapeTokens
    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHodaIsDark.current
}

@Composable
fun HodaTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val colorScheme = if (isDark) HodaDarkColorScheme else HodaLightColorScheme
    val context = LocalContext.current
    val safeTypography = remember(context) {
        runCatching { resolveHodaTypography(context) }
            .getOrDefault(buildHodaTypography(androidx.compose.ui.text.font.FontFamily.Default))
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalHodaSpacing provides HodaSpacing,
        LocalHodaIsDark provides isDark,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = safeTypography,
            shapes = HodaShapes,
            content = content,
        )
    }
}
