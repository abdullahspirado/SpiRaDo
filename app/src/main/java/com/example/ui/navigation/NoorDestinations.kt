package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AccessTimeFilled
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

object NoorRoutes {
    const val HOME = "home"
    const val PRAYER = "prayer"
    const val QURAN = "quran"
    const val ADHKAR = "adhkar"
    const val TASBEEH = "tasbeeh"
    const val SMART_TASBEEH = "smart_tasbeeh"
    const val MORE = "more"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val SELF_REFLECTION = "self_reflection"
    const val GOOD_DEEDS_ARCHIVE = "good_deeds_archive"
    const val ZAKAT_CALCULATOR = "zakat_calculator"
    const val SALAWAT_SETTINGS = "salawat_settings"
    const val APP_HEALTH = "app_health"
    const val APP_ERROR_LOGS = "app_error_logs"
    const val RUQYAH = "ruqyah"
    const val STORIES = "stories"
    const val RECITATIONS = "recitations"
    const val APPEARANCE = "appearance"
    const val AUDIO_DOWNLOADS = "audio_downloads"
    const val ADHAN_RELIABILITY = "adhan_reliability"
}

enum class NoorTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(
        route = NoorRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home",
    ),
    PRAYER(
        route = NoorRoutes.PRAYER,
        labelRes = R.string.nav_prayer,
        selectedIcon = Icons.Filled.AccessTimeFilled,
        unselectedIcon = Icons.Outlined.AccessTime,
        testTag = "nav_tab_prayer",
    ),
    QURAN(
        route = NoorRoutes.QURAN,
        labelRes = R.string.nav_quran,
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_tab_quran",
    ),
    ADHKAR(
        route = NoorRoutes.ADHKAR,
        labelRes = R.string.nav_adhkar,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_adhkar",
    ),
    MORE(
        route = NoorRoutes.MORE,
        labelRes = R.string.nav_more,
        selectedIcon = Icons.Filled.GridView,
        unselectedIcon = Icons.Outlined.GridView,
        testTag = "nav_tab_more",
    ),
}
