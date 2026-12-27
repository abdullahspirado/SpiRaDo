package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.hoda.HodaColors

// Unified aliases pointing directly to HodaColors so every existing screen
// shares the single Hoda emerald, cream, and calm gold palette.
val NoorNavyDeep: Color = HodaColors.DarkBackground
val NoorNavySurface: Color = HodaColors.PrimaryEmerald
val NoorNavyContainer: Color = HodaColors.EmeraldGradientLight
val NoorNavyBorder: Color = HodaColors.DarkOutline

val NoorGold: Color = HodaColors.MutedGold
val NoorGoldLight: Color = HodaColors.MutedGoldSoft
val NoorGoldDeep: Color = HodaColors.MutedGoldDeep
val NoorGoldSoftBg: Color = HodaColors.MutedGoldContainerLight

// Light Mode Surfaces
val NoorIvoryBackground: Color = HodaColors.CreamBackground
val NoorCardLight: Color = HodaColors.WhiteCard
val NoorSurfaceVariantLight: Color = HodaColors.LightSurfaceVariant
val NoorOutlineLight: Color = HodaColors.LightOutline

// Ink & Text Tokens
val NoorInkDark: Color = HodaColors.PrimaryText
val NoorInkMutedLight: Color = HodaColors.SecondaryText
val NoorInkLight: Color = HodaColors.DarkPrimaryText
val NoorInkMutedDark: Color = HodaColors.DarkSecondaryText

// Semantic Accents
val NoorEmeraldLight: Color = HodaColors.PrimaryEmerald
val NoorEmeraldDark: Color = HodaColors.EmeraldAccentDark
val NoorAmberLight: Color = HodaColors.WarningAmber
val NoorAmberDark: Color = HodaColors.WarningAmberDark
val NoorErrorLight: Color = HodaColors.ErrorLight
val NoorErrorDark: Color = HodaColors.ErrorDark
