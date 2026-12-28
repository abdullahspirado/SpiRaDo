package com.example.ui.theme.hoda

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Bundled Google Fonts (Tajawal for UI, Amiri Quran for Quranic text) installed locally in
 * `res/font/` for guaranteed offline rendering and build stability in this environment,
 * with runtime verification and safe fallback to [FontFamily.Default] / [FontFamily.Serif]
 * if loading fails on any device.
 */
private val TajawalWeights = listOf(
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight.Bold,
)

private val AmiriWeights = listOf(FontWeight.Normal)

val TajawalFontFamily: FontFamily = runCatching {
    FontFamily(
        Font(R.font.tajawal, FontWeight.Normal),
        Font(R.font.tajawal, FontWeight.Medium),
        Font(R.font.tajawal, FontWeight.SemiBold),
        Font(R.font.tajawal, FontWeight.Bold),
    )
}.getOrDefault(FontFamily.Default)

val AmiriQuranFontFamily: FontFamily = runCatching {
    FontFamily(
        Font(R.font.amiri_quran, FontWeight.Normal),
    )
}.getOrDefault(FontFamily.Serif)

val AmiriFontFamily: FontFamily = runCatching {
    FontFamily(
        Font(R.font.amiri, FontWeight.Normal),
        Font(R.font.amiri, FontWeight.Bold),
    )
}.getOrDefault(FontFamily.Serif)

val ArefRuqaaFontFamily: FontFamily = runCatching {
    FontFamily(
        Font(R.font.aref_ruqaa, FontWeight.Normal),
        Font(R.font.aref_ruqaa, FontWeight.Bold),
    )
}.getOrDefault(FontFamily.Serif)

fun resolveSafeTajawalFontFamily(context: Context): FontFamily =
    HodaSafeResources.resolveSafeFontFamily(
        context = context,
        resId = R.font.tajawal,
        weights = TajawalWeights,
        fallback = FontFamily.Default,
    )

fun resolveSafeAmiriQuranFontFamily(context: Context): FontFamily =
    HodaSafeResources.resolveSafeFontFamily(
        context = context,
        resId = R.font.amiri_quran,
        weights = AmiriWeights,
        fallback = FontFamily.Serif,
    )

fun resolveSafeCalligraphyFontFamily(context: Context): FontFamily =
    HodaSafeResources.resolveSafeFontFamily(
        context = context,
        resId = R.font.aref_ruqaa,
        weights = listOf(FontWeight.Normal, FontWeight.Bold),
        fallback = HodaSafeResources.resolveSafeFontFamily(
            context = context,
            resId = R.font.amiri,
            weights = listOf(FontWeight.Normal, FontWeight.Bold),
            fallback = FontFamily.Serif,
        ),
    )

fun resolveSafeAmiriBoldFontFamily(context: Context): FontFamily =
    HodaSafeResources.resolveSafeFontFamily(
        context = context,
        resId = R.font.amiri,
        weights = listOf(FontWeight.Bold, FontWeight.ExtraBold),
        fallback = FontFamily.Serif,
    )

fun resolveHodaTypography(context: Context): Typography {
    val uiFont = resolveSafeTajawalFontFamily(context)
    return buildHodaTypography(uiFont)
}

fun buildHodaTypography(uiFontFamily: FontFamily): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 46.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 42.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 32.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = uiFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
)

val HodaTypography = buildHodaTypography(TajawalFontFamily)

val HodaQuranTextStyle = TextStyle(
    fontFamily = AmiriQuranFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 22.sp,
    lineHeight = 42.sp,
)
