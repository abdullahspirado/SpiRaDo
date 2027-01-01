package com.example.domain.model

import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.prayer.IqamahDurations
import com.example.domain.salawat.SalawatReminderPreferences

enum class AppThemeMode(
    val labelAr: String,
    val descriptionAr: String = "",
    val isDarkPalette: Boolean = false,
) {
    SYSTEM("حسب النظام", "يتبع وضع الجهاز", isDarkPalette = false),
    LIGHT("فاتح", "كريمي وأخضر زمردي وذهبي", isDarkPalette = false),
    NAVY("كحلي", "كحلي غامق هادئ مع ذهبي", isDarkPalette = true),
    BLACK("أسود", "أسود OLED مع ذهبي", isDarkPalette = true),
    PURPLE("بنفسجي", "بنفسجي ملكي غامق مع ذهبي", isDarkPalette = true),
    TEAL("تركواز", "أخضر مزرق غامق مع ذهبي", isDarkPalette = true),
    DEEP_EMERALD("زمردي غامق", "أخضر زمردي عميق مع ذهبي", isDarkPalette = true),
    BURGUNDY("عنابي غامق", "عنابي دافئ غامق مع ذهبي", isDarkPalette = true),
    CHARCOAL("فحمي", "رمادي فحمي أنيق مع ذهبي", isDarkPalette = true),
    SAND_BEIGE("بيج رملي فاتح", "بيج رملي دافئ مع أخضر وذهبي", isDarkPalette = false),
    CRIMSON_BURGUNDY("عنابي وقرمزي", "عنابي غني مع تمييز ذهبي دافئ", isDarkPalette = true),
    TURQUOISE_TERRACOTTA("تركواز وطوبي", "تركواز هادئ مع تمييز طوبي دافئ", isDarkPalette = true),
    NAVY_ORANGE("كحلي وبرتقالي", "كحلي ليلي عميق مع تمييز برتقالي", isDarkPalette = true),
    WARM_EMERALD("زمردي دافي", "زمردي عميق مع تمييز عنبري دافئ", isDarkPalette = true),
    WARM_CREAM("كريمي دافي", "خلفية كريمية فاتحة مع تمييز طوبي", isDarkPalette = false),
    CHARCOAL_TERRACOTTA("فحمي وطوبي", "فحمي داكن مع تمييز طوبي دافئ", isDarkPalette = true),
    DARK("داكن", "كحلي وأخضر داكن", isDarkPalette = true);

    companion object {
        val SELECTABLE_THEMES: List<AppThemeMode> = listOf(
            LIGHT,
            NAVY,
            BLACK,
            PURPLE,
            TEAL,
            DEEP_EMERALD,
            BURGUNDY,
            CHARCOAL,
            SAND_BEIGE,
            CRIMSON_BURGUNDY,
            TURQUOISE_TERRACOTTA,
            NAVY_ORANGE,
            WARM_EMERALD,
            WARM_CREAM,
            CHARCOAL_TERRACOTTA,
        )
    }
}

enum class AppFontSize(
    val labelAr: String,
    val scaleFactor: Float,
) {
    SMALL("صغير", 0.88f),
    NORMAL("عادي", 1.0f),
    LARGE("كبير", 1.15f),
}

enum class LocationMode(val labelAr: String) {
    MANUAL_CITY("اختيار المدينة يدويًا"),
    AUTO_GPS("تحديد الموقع تلقائيًا"),
}

enum class CalculationMethod(
    val displayNameAr: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int? = null,
) {
    EGYPTIAN(
        displayNameAr = "الهيئة المصرية العامة للمساحة",
        fajrAngle = 19.5,
        ishaAngle = 17.5,
    ),
    UMM_AL_QURA(
        displayNameAr = "تقويم أم القرى (مكة المكرمة)",
        fajrAngle = 18.5,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90,
    ),
    MUSLIM_WORLD_LEAGUE(
        displayNameAr = "رابطة العالم الإسلامي",
        fajrAngle = 18.0,
        ishaAngle = 17.0,
    ),
    KARACHI(
        displayNameAr = "جامعة العلوم الإسلامية بكراتشي",
        fajrAngle = 18.0,
        ishaAngle = 18.0,
    ),
    ISNA(
        displayNameAr = "الجمعية الإسلامية لأمريكا الشمالية (ISNA)",
        fajrAngle = 15.0,
        ishaAngle = 15.0,
    ),
    DUBAI(
        displayNameAr = "دبي والإمارات",
        fajrAngle = 18.2,
        ishaAngle = 18.2,
    ),
    KUWAIT(
        displayNameAr = "الكويت",
        fajrAngle = 18.0,
        ishaAngle = 17.5,
    ),
    QATAR(
        displayNameAr = "قطر",
        fajrAngle = 18.0,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90,
    ),
    TURKEY(
        displayNameAr = "رئاسة الشؤون الدينية التركية",
        fajrAngle = 18.0,
        ishaAngle = 17.0,
    ),
    SINGAPORE(
        displayNameAr = "سنغافورة وجنوب شرق آسيا",
        fajrAngle = 20.0,
        ishaAngle = 18.0,
    ),
}

enum class AsrMadhab(val displayNameAr: String, val shadowFactor: Int) {
    SHAFI("الجمهور (الشافعي، المالكي، الحنبلي)", 1),
    HANAFI("المذهب الحنفي", 2),
}

enum class MeetingModeBehavior(val displayNameAr: String) {
    SILENT("إيقاف صوت التنبيهات بالكامل"),
    LOWER_VOLUME("خفض الصوت والاهتزاز الهادئ"),
}

data class CityInfo(
    val id: String,
    val nameAr: String,
    val countryAr: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val timeZoneId: String,
    val recommendedMethod: CalculationMethod,
    val governorateAr: String? = null,
) {
    val formattedPlaceNameAr: String
        get() = if (!governorateAr.isNullOrBlank()) "$nameAr، $governorateAr" else nameAr
}

data class PrayerMinuteAdjustments(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0,
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val locationMode: LocationMode = LocationMode.MANUAL_CITY,
    val cityId: String = "makkah",
    val cityNameAr: String = "مكة المكرمة",
    val countryNameAr: String = "السعودية",
    val latitude: Double = 21.4225,
    val longitude: Double = 39.8262,
    val altitudeMeters: Double = 277.0,
    val timeZoneId: String = "Asia/Riyadh",
    val calculationMethod: CalculationMethod = CalculationMethod.UMM_AL_QURA,
    val asrMadhab: AsrMadhab = AsrMadhab.SHAFI,
    val adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val appFontSize: AppFontSize = AppFontSize.NORMAL,
    val quranFontSizeSp: Float = 22f,
    val lastQuranPage: Int = 1,
    val hapticEnabled: Boolean = true,
    val meetingModeEnabled: Boolean = false,
    val meetingModeBehavior: MeetingModeBehavior = MeetingModeBehavior.SILENT,
    val hijriOffsetDays: Int = 0,
    val ramadanModeHidden: Boolean = false,
    val preIftarAlertMinutes: Int = 15,
    val prePrayerAlertMinutes: Int = 10,
    val selectedAdhanSoundId: String = AdhanSoundPreferences.DEFAULT_MUEZZIN_ID,
    val adhanSoundPreferences: AdhanSoundPreferences = AdhanSoundPreferences(),
    val showWeeklyReflectionSummary: Boolean = true,
    val applyElevationDip: Boolean = false,
    val mushafNightMode: Boolean? = null,
    val fastingReminderEnabled: Boolean = false,
    val fastingReminderHour: Int = 20,
    val fastingReminderMinute: Int = 0,
    val salawatPreferences: SalawatReminderPreferences = SalawatReminderPreferences(),
    val nextPrayerNotificationEnabled: Boolean = true,
    val goodDeedsReminderEnabled: Boolean = true,
    val sunriseAlertEnabled: Boolean = true,
    val iqamahDurations: IqamahDurations = IqamahDurations(),
)
