package com.example.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import com.example.domain.model.AppThemeMode
import com.example.ui.theme.hoda.HodaShapes
import com.example.ui.theme.hoda.HodaTheme

val NoorShapes: Shapes = HodaShapes

@Composable
fun NoorTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    HodaTheme(
        themeMode = themeMode,
        content = content,
    )
}
