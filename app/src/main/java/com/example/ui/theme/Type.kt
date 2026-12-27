package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.hoda.HodaQuranTextStyle
import com.example.ui.theme.hoda.HodaTypography
import com.example.ui.theme.hoda.TajawalFontFamily

// Legacy aliases routed directly to unified HodaTypography (Tajawal + Amiri Quran)
val CairoFontFamily: FontFamily = TajawalFontFamily
val AmiriFontFamily: FontFamily = AmiriQuranFontFamily
val NoorTypography: Typography = HodaTypography
val QuranTextStyle: TextStyle = HodaQuranTextStyle
