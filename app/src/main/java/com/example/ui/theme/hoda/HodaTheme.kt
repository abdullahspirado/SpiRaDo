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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.domain.model.AppFontSize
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

private val HodaCrimsonBurgundyColorScheme = darkColorScheme(
    primary = HodaColors.CrimsonBurgundyAccent,
    onPrimary = HodaColors.CrimsonBurgundyBackground,
    primaryContainer = HodaColors.CrimsonBurgundyPrimaryContainer,
    onPrimaryContainer = HodaColors.CrimsonBurgundyPrimaryText,
    secondary = HodaColors.CrimsonBurgundyAccent,
    onSecondary = HodaColors.CrimsonBurgundyBackground,
    secondaryContainer = HodaColors.CrimsonBurgundySurfaceVariant,
    onSecondaryContainer = HodaColors.CrimsonBurgundyPrimaryText,
    tertiary = HodaColors.CrimsonBurgundyAccent,
    onTertiary = HodaColors.CrimsonBurgundyBackground,
    background = HodaColors.CrimsonBurgundyBackground,
    onBackground = HodaColors.CrimsonBurgundyPrimaryText,
    surface = HodaColors.CrimsonBurgundyCard,
    onSurface = HodaColors.CrimsonBurgundyPrimaryText,
    surfaceVariant = HodaColors.CrimsonBurgundySurfaceVariant,
    onSurfaceVariant = HodaColors.CrimsonBurgundySecondaryText,
    outline = HodaColors.CrimsonBurgundyOutline,
    outlineVariant = HodaColors.CrimsonBurgundyOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.CrimsonBurgundyBackground,
)

private val HodaTurquoiseTerracottaColorScheme = darkColorScheme(
    primary = HodaColors.TurquoiseTerracottaAccent,
    onPrimary = HodaColors.TurquoiseTerracottaOnAccent,
    primaryContainer = HodaColors.TurquoiseTerracottaPrimaryContainer,
    onPrimaryContainer = HodaColors.TurquoiseTerracottaPrimaryText,
    secondary = HodaColors.TurquoiseTerracottaAccent,
    onSecondary = HodaColors.TurquoiseTerracottaOnAccent,
    secondaryContainer = HodaColors.TurquoiseTerracottaSurfaceVariant,
    onSecondaryContainer = HodaColors.TurquoiseTerracottaPrimaryText,
    tertiary = HodaColors.TurquoiseTerracottaAccent,
    onTertiary = HodaColors.TurquoiseTerracottaOnAccent,
    background = HodaColors.TurquoiseTerracottaBackground,
    onBackground = HodaColors.TurquoiseTerracottaPrimaryText,
    surface = HodaColors.TurquoiseTerracottaCard,
    onSurface = HodaColors.TurquoiseTerracottaPrimaryText,
    surfaceVariant = HodaColors.TurquoiseTerracottaSurfaceVariant,
    onSurfaceVariant = HodaColors.TurquoiseTerracottaSecondaryText,
    outline = HodaColors.TurquoiseTerracottaOutline,
    outlineVariant = HodaColors.TurquoiseTerracottaOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.TurquoiseTerracottaOnAccent,
)

private val HodaNavyOrangeColorScheme = darkColorScheme(
    primary = HodaColors.NavyOrangeAccent,
    onPrimary = HodaColors.NavyOrangeBackground,
    primaryContainer = HodaColors.NavyOrangePrimaryContainer,
    onPrimaryContainer = HodaColors.NavyOrangePrimaryText,
    secondary = HodaColors.NavyOrangeAccent,
    onSecondary = HodaColors.NavyOrangeBackground,
    secondaryContainer = HodaColors.NavyOrangeSurfaceVariant,
    onSecondaryContainer = HodaColors.NavyOrangePrimaryText,
    tertiary = HodaColors.NavyOrangeAccent,
    onTertiary = HodaColors.NavyOrangeBackground,
    background = HodaColors.NavyOrangeBackground,
    onBackground = HodaColors.NavyOrangePrimaryText,
    surface = HodaColors.NavyOrangeCard,
    onSurface = HodaColors.NavyOrangePrimaryText,
    surfaceVariant = HodaColors.NavyOrangeSurfaceVariant,
    onSurfaceVariant = HodaColors.NavyOrangeSecondaryText,
    outline = HodaColors.NavyOrangeOutline,
    outlineVariant = HodaColors.NavyOrangeOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.NavyOrangeBackground,
)

private val HodaWarmEmeraldColorScheme = darkColorScheme(
    primary = HodaColors.WarmEmeraldAccent,
    onPrimary = HodaColors.WarmEmeraldBackground,
    primaryContainer = HodaColors.WarmEmeraldPrimaryContainer,
    onPrimaryContainer = HodaColors.WarmEmeraldPrimaryText,
    secondary = HodaColors.WarmEmeraldAccent,
    onSecondary = HodaColors.WarmEmeraldBackground,
    secondaryContainer = HodaColors.WarmEmeraldSurfaceVariant,
    onSecondaryContainer = HodaColors.WarmEmeraldPrimaryText,
    tertiary = HodaColors.WarmEmeraldAccent,
    onTertiary = HodaColors.WarmEmeraldBackground,
    background = HodaColors.WarmEmeraldBackground,
    onBackground = HodaColors.WarmEmeraldPrimaryText,
    surface = HodaColors.WarmEmeraldCard,
    onSurface = HodaColors.WarmEmeraldPrimaryText,
    surfaceVariant = HodaColors.WarmEmeraldSurfaceVariant,
    onSurfaceVariant = HodaColors.WarmEmeraldSecondaryText,
    outline = HodaColors.WarmEmeraldOutline,
    outlineVariant = HodaColors.WarmEmeraldOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.WarmEmeraldBackground,
)

private val HodaWarmCreamColorScheme = lightColorScheme(
    primary = HodaColors.WarmCreamAccent,
    onPrimary = HodaColors.OnEmerald,
    primaryContainer = HodaColors.WarmCreamPrimaryContainer,
    onPrimaryContainer = HodaColors.WarmCreamPrimaryText,
    secondary = HodaColors.WarmCreamAccent,
    onSecondary = HodaColors.OnEmerald,
    secondaryContainer = HodaColors.WarmCreamSurfaceVariant,
    onSecondaryContainer = HodaColors.WarmCreamPrimaryText,
    tertiary = HodaColors.WarmCreamAccent,
    onTertiary = HodaColors.OnEmerald,
    background = HodaColors.WarmCreamBackground,
    onBackground = HodaColors.WarmCreamPrimaryText,
    surface = HodaColors.WarmCreamCard,
    onSurface = HodaColors.WarmCreamPrimaryText,
    surfaceVariant = HodaColors.WarmCreamSurfaceVariant,
    onSurfaceVariant = HodaColors.WarmCreamSecondaryText,
    outline = HodaColors.WarmCreamOutline,
    outlineVariant = HodaColors.WarmCreamOutlineSubtle,
    error = HodaColors.ErrorLight,
    onError = HodaColors.OnEmerald,
)

private val HodaCharcoalTerracottaColorScheme = darkColorScheme(
    primary = HodaColors.CharcoalTerracottaAccent,
    onPrimary = HodaColors.CharcoalTerracottaBackground,
    primaryContainer = HodaColors.CharcoalTerracottaPrimaryContainer,
    onPrimaryContainer = HodaColors.CharcoalTerracottaPrimaryText,
    secondary = HodaColors.CharcoalTerracottaAccent,
    onSecondary = HodaColors.CharcoalTerracottaBackground,
    secondaryContainer = HodaColors.CharcoalTerracottaSurfaceVariant,
    onSecondaryContainer = HodaColors.CharcoalTerracottaPrimaryText,
    tertiary = HodaColors.CharcoalTerracottaAccent,
    onTertiary = HodaColors.CharcoalTerracottaBackground,
    background = HodaColors.CharcoalTerracottaBackground,
    onBackground = HodaColors.CharcoalTerracottaPrimaryText,
    surface = HodaColors.CharcoalTerracottaCard,
    onSurface = HodaColors.CharcoalTerracottaPrimaryText,
    surfaceVariant = HodaColors.CharcoalTerracottaSurfaceVariant,
    onSurfaceVariant = HodaColors.CharcoalTerracottaSecondaryText,
    outline = HodaColors.CharcoalTerracottaOutline,
    outlineVariant = HodaColors.CharcoalTerracottaOutlineSubtle,
    error = HodaColors.ErrorDark,
    onError = HodaColors.CharcoalTerracottaBackground,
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

    AppThemeMode.CRIMSON_BURGUNDY -> HodaThemePalette(
        mode = AppThemeMode.CRIMSON_BURGUNDY,
        isDark = true,
        background = HodaColors.CrimsonBurgundyBackground,
        card = HodaColors.CrimsonBurgundyCard,
        shortcutTile = HodaColors.CrimsonBurgundyShortcutTile,
        primaryText = HodaColors.CrimsonBurgundyPrimaryText,
        secondaryText = HodaColors.CrimsonBurgundySecondaryText,
        gold = HodaColors.CrimsonBurgundyAccent,
        heroOverlayTop = Color(0x9945111F),
        heroOverlayBottom = Color(0xD9300B15),
        colorScheme = HodaCrimsonBurgundyColorScheme,
    )

    AppThemeMode.TURQUOISE_TERRACOTTA -> HodaThemePalette(
        mode = AppThemeMode.TURQUOISE_TERRACOTTA,
        isDark = true,
        background = HodaColors.TurquoiseTerracottaBackground,
        card = HodaColors.TurquoiseTerracottaCard,
        shortcutTile = HodaColors.TurquoiseTerracottaShortcutTile,
        primaryText = HodaColors.TurquoiseTerracottaPrimaryText,
        secondaryText = HodaColors.TurquoiseTerracottaSecondaryText,
        gold = HodaColors.TurquoiseTerracottaAccent,
        heroOverlayTop = Color(0x8C1E5A63),
        heroOverlayBottom = Color(0xCC123A40),
        colorScheme = HodaTurquoiseTerracottaColorScheme,
    )

    AppThemeMode.NAVY_ORANGE -> HodaThemePalette(
        mode = AppThemeMode.NAVY_ORANGE,
        isDark = true,
        background = HodaColors.NavyOrangeBackground,
        card = HodaColors.NavyOrangeCard,
        shortcutTile = HodaColors.NavyOrangeShortcutTile,
        primaryText = HodaColors.NavyOrangePrimaryText,
        secondaryText = HodaColors.NavyOrangeSecondaryText,
        gold = HodaColors.NavyOrangeAccent,
        heroOverlayTop = Color(0x99101B3B),
        heroOverlayBottom = Color(0xD90A1228),
        colorScheme = HodaNavyOrangeColorScheme,
    )

    AppThemeMode.WARM_EMERALD -> HodaThemePalette(
        mode = AppThemeMode.WARM_EMERALD,
        isDark = true,
        background = HodaColors.WarmEmeraldBackground,
        card = HodaColors.WarmEmeraldCard,
        shortcutTile = HodaColors.WarmEmeraldShortcutTile,
        primaryText = HodaColors.WarmEmeraldPrimaryText,
        secondaryText = HodaColors.WarmEmeraldSecondaryText,
        gold = HodaColors.WarmEmeraldAccent,
        heroOverlayTop = Color(0x8C0E3B2E),
        heroOverlayBottom = Color(0xD908261D),
        colorScheme = HodaWarmEmeraldColorScheme,
    )

    AppThemeMode.WARM_CREAM -> HodaThemePalette(
        mode = AppThemeMode.WARM_CREAM,
        isDark = false,
        background = HodaColors.WarmCreamBackground,
        card = HodaColors.WarmCreamCard,
        shortcutTile = HodaColors.WarmCreamShortcutTile,
        primaryText = HodaColors.WarmCreamPrimaryText,
        secondaryText = HodaColors.WarmCreamSecondaryText,
        gold = HodaColors.WarmCreamAccent,
        heroOverlayTop = Color(0x33C2410C),
        heroOverlayBottom = Color(0x669A3412),
        colorScheme = HodaWarmCreamColorScheme,
    )

    AppThemeMode.CHARCOAL_TERRACOTTA -> HodaThemePalette(
        mode = AppThemeMode.CHARCOAL_TERRACOTTA,
        isDark = true,
        background = HodaColors.CharcoalTerracottaBackground,
        card = HodaColors.CharcoalTerracottaCard,
        shortcutTile = HodaColors.CharcoalTerracottaShortcutTile,
        primaryText = HodaColors.CharcoalTerracottaPrimaryText,
        secondaryText = HodaColors.CharcoalTerracottaSecondaryText,
        gold = HodaColors.CharcoalTerracottaAccent,
        heroOverlayTop = Color(0x991C1917),
        heroOverlayBottom = Color(0xD912100F),
        colorScheme = HodaCharcoalTerracottaColorScheme,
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

const val HODA_MAX_CONSTRAINED_FONT_SCALE = 1.3f

val LocalHodaSpacing = staticCompositionLocalOf { HodaSpacing }
val LocalHodaIsDark = staticCompositionLocalOf { false }
val LocalHodaPalette = staticCompositionLocalOf { resolveHodaPalette(AppThemeMode.LIGHT, false) }
val LocalHodaAppFontSize = staticCompositionLocalOf { AppFontSize.NORMAL }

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
    val appFontSize: AppFontSize
        @Composable
        @ReadOnlyComposable
        get() = LocalHodaAppFontSize.current
}

/**
 * Caps effective font scaling above [maxFontScale] (130% by default).
 * Used strictly inside the Mushaf reading page and Prayer Times screen so
 * extreme system font scales (>130%) do not break page geometry or time grids,
 * while preserving full proportional scaling up to 130%.
 */
@Composable
fun HodaCappedFontScale(
    maxFontScale: Float = HODA_MAX_CONSTRAINED_FONT_SCALE,
    content: @Composable () -> Unit,
) {
    val currentDensity = LocalDensity.current
    val cappedDensity = remember(currentDensity.density, currentDensity.fontScale, maxFontScale) {
        if (currentDensity.fontScale > maxFontScale) {
            Density(density = currentDensity.density, fontScale = maxFontScale)
        } else {
            currentDensity
        }
    }
    CompositionLocalProvider(
        LocalDensity provides cappedDensity,
        content = content,
    )
}

@Composable
fun HodaTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    appFontSize: AppFontSize = AppFontSize.NORMAL,
    content: @Composable () -> Unit,
) {
    val systemIsDark = isSystemInDarkTheme()
    val palette = remember(themeMode, systemIsDark) {
        resolveHodaPalette(themeMode, systemIsDark)
    }
    val context = LocalContext.current
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, appFontSize) {
        Density(
            density = baseDensity.density,
            fontScale = (baseDensity.fontScale * appFontSize.scaleFactor).coerceAtLeast(0.5f),
        )
    }
    val safeTypography = remember(context) {
        runCatching { resolveHodaTypography(context) }
            .getOrDefault(buildHodaTypography(androidx.compose.ui.text.font.FontFamily.Default))
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides scaledDensity,
        LocalHodaSpacing provides HodaSpacing,
        LocalHodaIsDark provides palette.isDark,
        LocalHodaPalette provides palette,
        LocalHodaAppFontSize provides appFontSize,
    ) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            typography = safeTypography,
            shapes = HodaShapes,
            content = content,
        )
    }
}
