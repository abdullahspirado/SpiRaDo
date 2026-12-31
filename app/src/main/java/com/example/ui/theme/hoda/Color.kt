package com.example.ui.theme.hoda

import androidx.compose.ui.graphics.Color

/**
 * Unified Hoda design-system color tokens.
 * Screens and components must read colors from [HodaColors] or [MaterialTheme.colorScheme]
 * rather than embedding raw hex color literals.
 */
object HodaColors {
    // Core Emerald Brand
    val PrimaryEmerald = Color(0xFF013B2C)
    val EmeraldGradientLight = Color(0xFF0B5A44)
    val EmeraldSoftLight = Color(0xFFE3EFEA)
    val EmeraldSoftDark = Color(0xFF1D332B)
    val EmeraldAccentDark = Color(0xFF6BC4A3)

    // Calm Gold — accents only (icons, thin hairline divider, highlighted element; never thick card borders)
    val MutedGold = Color(0xFFC5A45D)
    val HeroCountdownGold = Color(0xFFE2C788)
    val MutedGoldSoft = Color(0xFFE4D1A5)
    val MutedGoldDeep = Color(0xFF8E7234)
    val MutedGoldContainerLight = Color(0xFFF3EEE1)

    // Light Mode Surfaces & Ink
    val CreamBackground = Color(0xFFF6F4ED)
    val WhiteCard = Color(0xFFFFFFFF)
    val ShortcutCreamTile = Color(0xFFFBF9F2)
    val LightSurfaceVariant = Color(0xFFECE9DF)
    val LightOutline = Color(0xFFDAD6CA)
    val LightOutlineSubtle = Color(0xFFE8E4DA)
    val PrimaryText = Color(0xFF293A35)
    val SecondaryText = Color(0xFF6B7A74)

    // Dark Mode Surfaces & Ink
    val DarkBackground = Color(0xFF0E1512)
    val DarkCard = Color(0xFF16211D)
    val DarkShortcutTile = Color(0xFF1A2722)
    val DarkSurfaceVariant = Color(0xFF1E2D27)
    val DarkOutline = Color(0xFF2B3E36)
    val DarkOutlineSubtle = Color(0xFF22312B)
    val DarkPrimaryText = Color(0xFFEDF2EF)
    val DarkSecondaryText = Color(0xFF9EB0A8)

    // Navy Theme (كحلي غامق وذهبي)
    val NavyBackground = Color(0xFF0A1120)
    val NavyCard = Color(0xFF121C30)
    val NavyShortcutTile = Color(0xFF16233B)
    val NavySurfaceVariant = Color(0xFF1C2B47)
    val NavyPrimaryContainer = Color(0xFF1B2E4D)
    val NavyOutline = Color(0xFF2A3E63)
    val NavyOutlineSubtle = Color(0xFF1E2E4A)
    val NavyPrimaryText = Color(0xFFEDF1F8)
    val NavySecondaryText = Color(0xFF9AA9C2)
    val NavyAccent = Color(0xFF7CA4E8)

    // Black Theme (أسود وذهبي - OLED)
    val BlackBackground = Color(0xFF000000)
    val BlackCard = Color(0xFF111111)
    val BlackShortcutTile = Color(0xFF171717)
    val BlackSurfaceVariant = Color(0xFF1E1E1E)
    val BlackPrimaryContainer = Color(0xFF211C12)
    val BlackOutline = Color(0xFF303030)
    val BlackOutlineSubtle = Color(0xFF212121)
    val BlackPrimaryText = Color(0xFFF2F0EB)
    val BlackSecondaryText = Color(0xFFA3A099)
    val BlackAccent = Color(0xFFD9BE7B)

    // Purple Theme (بنفسجي غامق وذهبي)
    val PurpleBackground = Color(0xFF120B1F)
    val PurpleCard = Color(0xFF1C122E)
    val PurpleShortcutTile = Color(0xFF23173A)
    val PurpleSurfaceVariant = Color(0xFF2A1C46)
    val PurplePrimaryContainer = Color(0xFF301F52)
    val PurpleOutline = Color(0xFF422E6B)
    val PurpleOutlineSubtle = Color(0xFF2E204D)
    val PurplePrimaryText = Color(0xFFF3EFFA)
    val PurpleSecondaryText = Color(0xFFB3A3CF)
    val PurpleAccent = Color(0xFFB995F0)

    // Teal Theme (أخضر مزرق غامق وذهبي)
    val TealBackground = Color(0xFF071819)
    val TealCard = Color(0xFF0E2527)
    val TealShortcutTile = Color(0xFF122F32)
    val TealSurfaceVariant = Color(0xFF163A3E)
    val TealPrimaryContainer = Color(0xFF134045)
    val TealOutline = Color(0xFF22545A)
    val TealOutlineSubtle = Color(0xFF183D42)
    val TealPrimaryText = Color(0xFFEBF4F4)
    val TealSecondaryText = Color(0xFF94B5B7)
    val TealAccent = Color(0xFF5DC4C9)

    // On-Brand & Semantic Tokens
    val OnEmerald = Color(0xFFFFFFFF)
    val OnEmeraldMuted = Color(0xFFD7E5DF)
    val ErrorLight = Color(0xFFB3261E)
    val ErrorDark = Color(0xFFF2B8B5)
    val WarningAmber = Color(0xFFB45309)
    val WarningAmberDark = Color(0xFFF5B041)
    val CompassNorthAccent = Color(0xFFD94A4A)

    // Printed Mushaf Tokens
    val MushafOuterBgLight = Color(0xFFF2ECE0)
    val MushafPaper = Color(0xFFFBF7EA)
    val MushafPaperDark = Color(0xFF0F1915)
    val MushafBannerLight = Color(0xFFF3ECD6)
    val MushafBannerDark = Color(0xFF152922)
    val MushafInkLight = Color(0xFF1D170F)
    val MushafInkDark = Color(0xFFF3EEE1)
    val MushafRosetteTextLight = Color(0xFF4A330B)
    val MushafTopBarLight = Color(0xFFFAF3E3)
    val MushafMetaLight = Color(0xFF6B5326)
}
