package com.example.ui.theme.hoda

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.domain.model.AppThemeMode

/**
 * Extended visual tokens per theme (shortcut tiles, hero-card tint overlay, status bar).
 */
data class HodaThemePalette(
    val mode: AppThemeMode,
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val shortcutTile: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val gold: Color,
    val heroOverlayTop: Color,
    val heroOverlayBottom: Color,
    val colorScheme: ColorScheme,
)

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

private val HodaNavyColorScheme = darkColorScheme(
    primary = HodaColors.NavyAccent,
    onPrimary = HodaColors.NavyBackground,
    primaryContainer = HodaColors.NavyPrimaryContainer,
    onPrimaryContainer = HodaColors.NavyPrimaryText,
    secondary = HodaColors.MutedGold,
    onSecondary = HodaColors.NavyBackground,
    secondaryContainer = HodaColors.NavySurfaceVariant,
    onSecondaryContainer = HodaColors.MutedGoldSoft,
    tertiary = HodaColors.NavyAccent,
    onTertiary = HodaColors.NavyBackground,
    background = HodaColors.NavyBackground,
    onBackground = HodaColors.NavyPrimaryText,
    surface = HodaColors.NavyCard,
    onSurface = HodaColors.NavyPrimaryText,
    surfaceVariant = HodaColors.NavySurfaceVariant,
    onSurfaceVariant = HodaColors.NavySecondaryText,
    outline = HodaColors.NavyOutline,
    outlineVariant = HodaColors.NavyOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.NavyBackground,
)

private val HodaBlackColorScheme = darkColorScheme(
    primary = HodaColors.BlackAccent,
    onPrimary = HodaColors.BlackBackground,
    primaryContainer = HodaColors.BlackPrimaryContainer,
    onPrimaryContainer = HodaColors.BlackPrimaryText,
    secondary = HodaColors.MutedGold,
    onSecondary = HodaColors.BlackBackground,
    secondaryContainer = HodaColors.BlackSurfaceVariant,
    onSecondaryContainer = HodaColors.MutedGoldSoft,
    tertiary = HodaColors.MutedGold,
    onTertiary = HodaColors.BlackBackground,
    background = HodaColors.BlackBackground,
    onBackground = HodaColors.BlackPrimaryText,
    surface = HodaColors.BlackCard,
    onSurface = HodaColors.BlackPrimaryText,
    surfaceVariant = HodaColors.BlackSurfaceVariant,
    onSurfaceVariant = HodaColors.BlackSecondaryText,
    outline = HodaColors.BlackOutline,
    outlineVariant = HodaColors.BlackOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.BlackBackground,
)

private val HodaPurpleColorScheme = darkColorScheme(
    primary = HodaColors.PurpleAccent,
    onPrimary = HodaColors.PurpleBackground,
    primaryContainer = HodaColors.PurplePrimaryContainer,
    onPrimaryContainer = HodaColors.PurplePrimaryText,
    secondary = HodaColors.MutedGold,
    onSecondary = HodaColors.PurpleBackground,
    secondaryContainer = HodaColors.PurpleSurfaceVariant,
    onSecondaryContainer = HodaColors.MutedGoldSoft,
    tertiary = HodaColors.PurpleAccent,
    onTertiary = HodaColors.PurpleBackground,
    background = HodaColors.PurpleBackground,
    onBackground = HodaColors.PurplePrimaryText,
    surface = HodaColors.PurpleCard,
    onSurface = HodaColors.PurplePrimaryText,
    surfaceVariant = HodaColors.PurpleSurfaceVariant,
    onSurfaceVariant = HodaColors.PurpleSecondaryText,
    outline = HodaColors.PurpleOutline,
    outlineVariant = HodaColors.PurpleOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.PurpleBackground,
)

private val HodaTealColorScheme = darkColorScheme(
    primary = HodaColors.TealAccent,
    onPrimary = HodaColors.TealBackground,
    primaryContainer = HodaColors.TealPrimaryContainer,
    onPrimaryContainer = HodaColors.TealPrimaryText,
    secondary = HodaColors.MutedGold,
    onSecondary = HodaColors.TealBackground,
    secondaryContainer = HodaColors.TealSurfaceVariant,
    onSecondaryContainer = HodaColors.MutedGoldSoft,
    tertiary = HodaColors.TealAccent,
    onTertiary = HodaColors.TealBackground,
    background = HodaColors.TealBackground,
    onBackground = HodaColors.TealPrimaryText,
    surface = HodaColors.TealCard,
    onSurface = HodaColors.TealPrimaryText,
    surfaceVariant = HodaColors.TealSurfaceVariant,
    onSurfaceVariant = HodaColors.TealSecondaryText,
    outline = HodaColors.TealOutline,
    outlineVariant = HodaColors.TealOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.TealBackground,
)

private val HodaDeepEmeraldColorScheme = darkColorScheme(
    primary = HodaColors.DeepEmeraldAccent,
    onPrimary = HodaColors.DeepEmeraldBackground,
    primaryContainer = HodaColors.DeepEmeraldPrimaryContainer,
    onPrimaryContainer = HodaColors.DeepEmeraldPrimaryText,
    secondary = HodaColors.DeepEmeraldGold,
    onSecondary = HodaColors.DeepEmeraldBackground,
    secondaryContainer = HodaColors.DeepEmeraldSurfaceVariant,
    onSecondaryContainer = HodaColors.DeepEmeraldGold,
    tertiary = HodaColors.DeepEmeraldAccent,
    onTertiary = HodaColors.DeepEmeraldBackground,
    background = HodaColors.DeepEmeraldBackground,
    onBackground = HodaColors.DeepEmeraldPrimaryText,
    surface = HodaColors.DeepEmeraldCard,
    onSurface = HodaColors.DeepEmeraldPrimaryText,
    surfaceVariant = HodaColors.DeepEmeraldSurfaceVariant,
    onSurfaceVariant = HodaColors.DeepEmeraldSecondaryText,
    outline = HodaColors.DeepEmeraldOutline,
    outlineVariant = HodaColors.DeepEmeraldOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.DeepEmeraldBackground,
)

private val HodaBurgundyColorScheme = darkColorScheme(
    primary = HodaColors.BurgundyGold,
    onPrimary = HodaColors.BurgundyBackground,
    primaryContainer = HodaColors.BurgundyPrimaryContainer,
    onPrimaryContainer = HodaColors.BurgundyPrimaryText,
    secondary = HodaColors.BurgundyAccent,
    onSecondary = HodaColors.BurgundyBackground,
    secondaryContainer = HodaColors.BurgundySurfaceVariant,
    onSecondaryContainer = HodaColors.BurgundyGold,
    tertiary = HodaColors.BurgundyAccent,
    onTertiary = HodaColors.BurgundyBackground,
    background = HodaColors.BurgundyBackground,
    onBackground = HodaColors.BurgundyPrimaryText,
    surface = HodaColors.BurgundyCard,
    onSurface = HodaColors.BurgundyPrimaryText,
    surfaceVariant = HodaColors.BurgundySurfaceVariant,
    onSurfaceVariant = HodaColors.BurgundySecondaryText,
    outline = HodaColors.BurgundyOutline,
    outlineVariant = HodaColors.BurgundyOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.BurgundyBackground,
)

private val HodaCharcoalColorScheme = darkColorScheme(
    primary = HodaColors.CharcoalAccent,
    onPrimary = HodaColors.CharcoalBackground,
    primaryContainer = HodaColors.CharcoalPrimaryContainer,
    onPrimaryContainer = HodaColors.CharcoalPrimaryText,
    secondary = HodaColors.CharcoalGold,
    onSecondary = HodaColors.CharcoalBackground,
    secondaryContainer = HodaColors.CharcoalSurfaceVariant,
    onSecondaryContainer = HodaColors.CharcoalGold,
    tertiary = HodaColors.CharcoalGold,
    onTertiary = HodaColors.CharcoalBackground,
    background = HodaColors.CharcoalBackground,
    onBackground = HodaColors.CharcoalPrimaryText,
    surface = HodaColors.CharcoalCard,
    onSurface = HodaColors.CharcoalPrimaryText,
    surfaceVariant = HodaColors.CharcoalSurfaceVariant,
    onSurfaceVariant = HodaColors.CharcoalSecondaryText,
    outline = HodaColors.CharcoalOutline,
    outlineVariant = HodaColors.CharcoalOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.CharcoalBackground,
)

private val HodaSandBeigeColorScheme = lightColorScheme(
    primary = HodaColors.SandBeigeGreen,
    onPrimary = HodaColors.OnEmerald,
    primaryContainer = HodaColors.SandBeigePrimaryContainer,
    onPrimaryContainer = HodaColors.SandBeigeGreen,
    secondary = HodaColors.SandBeigeGold,
    onSecondary = HodaColors.OnEmerald,
    secondaryContainer = HodaColors.SandBeigeSurfaceVariant,
    onSecondaryContainer = HodaColors.SandBeigePrimaryText,
    tertiary = HodaColors.SandBeigeGreen,
    onTertiary = HodaColors.OnEmerald,
    background = HodaColors.SandBeigeBackground,
    onBackground = HodaColors.SandBeigePrimaryText,
    surface = HodaColors.SandBeigeCard,
    onSurface = HodaColors.SandBeigePrimaryText,
    surfaceVariant = HodaColors.SandBeigeSurfaceVariant,
    onSurfaceVariant = HodaColors.SandBeigeSecondaryText,
    outline = HodaColors.SandBeigeOutline,
    outlineVariant = HodaColors.SandBeigeOutlineSubtle,
    error = HodaColors.ErrorLight,
    onError = HodaColors.OnEmerald,
)

fun resolveHodaPalette(mode: AppThemeMode, systemIsDark: Boolean): HodaThemePalette = when (mode) {
    AppThemeMode.SYSTEM -> if (systemIsDark) {
        resolveHodaPalette(AppThemeMode.DARK, true)
    } else {
        resolveHodaPalette(AppThemeMode.LIGHT, false)
    }

    AppThemeMode.LIGHT -> HodaThemePalette(
        mode = AppThemeMode.LIGHT,
        isDark = false,
        background = HodaColors.CreamBackground,
        card = HodaColors.WhiteCard,
        shortcutTile = HodaColors.ShortcutCreamTile,
        primaryText = HodaColors.PrimaryText,
        secondaryText = HodaColors.SecondaryText,
        gold = HodaColors.MutedGold,
        heroOverlayTop = Color.Transparent,
        heroOverlayBottom = Color.Transparent,
        colorScheme = HodaLightColorScheme,
    )

    AppThemeMode.NAVY -> HodaThemePalette(
        mode = AppThemeMode.NAVY,
        isDark = true,
        background = HodaColors.NavyBackground,
        card = HodaColors.NavyCard,
        shortcutTile = HodaColors.NavyShortcutTile,
        primaryText = HodaColors.NavyPrimaryText,
        secondaryText = HodaColors.NavySecondaryText,
        gold = HodaColors.MutedGold,
        heroOverlayTop = Color(0x990A1529),
        heroOverlayBottom = Color(0xD90A1120),
        colorScheme = HodaNavyColorScheme,
    )

    AppThemeMode.BLACK -> HodaThemePalette(
        mode = AppThemeMode.BLACK,
        isDark = true,
        background = HodaColors.BlackBackground,
        card = HodaColors.BlackCard,
        shortcutTile = HodaColors.BlackShortcutTile,
        primaryText = HodaColors.BlackPrimaryText,
        secondaryText = HodaColors.BlackSecondaryText,
        gold = HodaColors.MutedGold,
        heroOverlayTop = Color(0xA6000000),
        heroOverlayBottom = Color(0xE0000000),
        colorScheme = HodaBlackColorScheme,
    )

    AppThemeMode.PURPLE -> HodaThemePalette(
        mode = AppThemeMode.PURPLE,
        isDark = true,
        background = HodaColors.PurpleBackground,
        card = HodaColors.PurpleCard,
        shortcutTile = HodaColors.PurpleShortcutTile,
        primaryText = HodaColors.PurplePrimaryText,
        secondaryText = HodaColors.PurpleSecondaryText,
        gold = HodaColors.MutedGold,
        heroOverlayTop = Color(0x991A0F30),
        heroOverlayBottom = Color(0xD9120B1F),
        colorScheme = HodaPurpleColorScheme,
    )

    AppThemeMode.TEAL -> HodaThemePalette(
        mode = AppThemeMode.TEAL,
        isDark = true,
        background = HodaColors.TealBackground,
        card = HodaColors.TealCard,
        shortcutTile = HodaColors.TealShortcutTile,
        primaryText = HodaColors.TealPrimaryText,
        secondaryText = HodaColors.TealSecondaryText,
        gold = HodaColors.MutedGold,
        heroOverlayTop = Color(0x8C072426),
        heroOverlayBottom = Color(0xCC071819),
        colorScheme = HodaTealColorScheme,
    )

    AppThemeMode.DEEP_EMERALD -> HodaThemePalette(
        mode = AppThemeMode.DEEP_EMERALD,
        isDark = true,
        background = HodaColors.DeepEmeraldBackground,
        card = HodaColors.DeepEmeraldCard,
        shortcutTile = HodaColors.DeepEmeraldShortcutTile,
        primaryText = HodaColors.DeepEmeraldPrimaryText,
        secondaryText = HodaColors.DeepEmeraldSecondaryText,
        gold = HodaColors.DeepEmeraldGold,
        heroOverlayTop = Color(0x8C07231B),
        heroOverlayBottom = Color(0xD9051812),
        colorScheme = HodaDeepEmeraldColorScheme,
    )

    AppThemeMode.BURGUNDY -> HodaThemePalette(
        mode = AppThemeMode.BURGUNDY,
        isDark = true,
        background = HodaColors.BurgundyBackground,
        card = HodaColors.BurgundyCard,
        shortcutTile = HodaColors.BurgundyShortcutTile,
        primaryText = HodaColors.BurgundyPrimaryText,
        secondaryText = HodaColors.BurgundySecondaryText,
        gold = HodaColors.BurgundyGold,
        heroOverlayTop = Color(0x992A0E14),
        heroOverlayBottom = Color(0xD91E090D),
        colorScheme = HodaBurgundyColorScheme,
    )

    AppThemeMode.CHARCOAL -> HodaThemePalette(
        mode = AppThemeMode.CHARCOAL,
        isDark = true,
        background = HodaColors.CharcoalBackground,
        card = HodaColors.CharcoalCard,
        shortcutTile = HodaColors.CharcoalShortcutTile,
        primaryText = HodaColors.CharcoalPrimaryText,
        secondaryText = HodaColors.CharcoalSecondaryText,
        gold = HodaColors.CharcoalGold,
        heroOverlayTop = Color(0x9917181A),
        heroOverlayBottom = Color(0xD9101112),
        colorScheme = HodaCharcoalColorScheme,
    )

    AppThemeMode.SAND_BEIGE -> HodaThemePalette(
        mode = AppThemeMode.SAND_BEIGE,
        isDark = false,
        background = HodaColors.SandBeigeBackground,
        card = HodaColors.SandBeigeCard,
        shortcutTile = HodaColors.SandBeigeShortcutTile,
        primaryText = HodaColors.SandBeigePrimaryText,
        secondaryText = HodaColors.SandBeigeSecondaryText,
        gold = HodaColors.SandBeigeGold,
        heroOverlayTop = Color(0x380B4A38),
        heroOverlayBottom = Color(0x6E0B4A38),
        colorScheme = HodaSandBeigeColorScheme,
    )

    AppThemeMode.DARK -> HodaThemePalette(
        mode = AppThemeMode.DARK,
        isDark = true,
        background = HodaColors.DarkBackground,
        card = HodaColors.DarkCard,
        shortcutTile = HodaColors.DarkShortcutTile,
        primaryText = HodaColors.DarkPrimaryText,
        secondaryText = HodaColors.DarkSecondaryText,
        gold = HodaColors.MutedGold,
        heroOverlayTop = Color(0x660E1512),
        heroOverlayBottom = Color(0xB30E1512),
        colorScheme = HodaDarkColorScheme,
    )
}

val LocalHodaSpacing = staticCompositionLocalOf { HodaSpacing }
val LocalHodaIsDark = staticCompositionLocalOf { false }
val LocalHodaPalette = staticCompositionLocalOf { resolveHodaPalette(AppThemeMode.LIGHT, false) }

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
    val palette: HodaThemePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalHodaPalette.current
}

@Composable
fun HodaTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val systemIsDark = isSystemInDarkTheme()
    val palette = remember(themeMode, systemIsDark) {
        resolveHodaPalette(themeMode, systemIsDark)
    }
    val context = LocalContext.current
    val safeTypography = remember(context) {
        runCatching { resolveHodaTypography(context) }
            .getOrDefault(buildHodaTypography(androidx.compose.ui.text.font.FontFamily.Default))
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalHodaSpacing provides HodaSpacing,
        LocalHodaIsDark provides palette.isDark,
        LocalHodaPalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            typography = safeTypography,
            shapes = HodaShapes,
            content = content,
        )
    }
}
