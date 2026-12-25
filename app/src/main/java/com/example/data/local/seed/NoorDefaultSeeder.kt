package com.example.data.local.seed

import com.example.data.local.AppDatabase
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.TasbeehItemEntity

object NoorDefaultSeeder {
    val defaultPrayerAlertConfigs: List<PrayerAlertConfigEntity> = listOf(
        PrayerAlertConfigEntity(
            prayerKey = "FAJR",
            displayNameAr = "الفجر",
            sortOrder = 1,
            enabled = true,
            soundType = "ADHAN_FULL",
            preAlertMinutes = 10,
        ),
        PrayerAlertConfigEntity(
            prayerKey = "SUNRISE",
            displayNameAr = "الشروق",
            sortOrder = 2,
            enabled = false,
            soundType = "CALM_TONE",
            preAlertMinutes = 0,
        ),
        PrayerAlertConfigEntity(
            prayerKey = "DHUHR",
            displayNameAr = "الظهر",
            sortOrder = 3,
            enabled = true,
            soundType = "ADHAN_FULL",
            preAlertMinutes = 10,
        ),
        PrayerAlertConfigEntity(
            prayerKey = "ASR",
            displayNameAr = "العصر",
            sortOrder = 4,
            enabled = true,
            soundType = "ADHAN_FULL",
            preAlertMinutes = 10,
        ),
        PrayerAlertConfigEntity(
            prayerKey = "MAGHRIB",
            displayNameAr = "المغرب",
            sortOrder = 5,
            enabled = true,
            soundType = "ADHAN_FULL",
            preAlertMinutes = 10,
        ),
        PrayerAlertConfigEntity(
            prayerKey = "ISHA",
            displayNameAr = "العشاء",
            sortOrder = 6,
            enabled = true,
            soundType = "ADHAN_FULL",
            preAlertMinutes = 10,
        ),
    )

    val defaultWirdItems: List<DailyWird> = listOf(
        DailyWird(
            titleAr = "لا حول ولا قوة إلا بالله",
            sourceNote = "كنز من كنوز الجنة — متفق عليه (صحيح البخاري ومسلم)",
            targetCount = 100,
            sortOrder = 1,
            isDefault = true,
        ),
        DailyWird(
            titleAr = "اللهم صل وسلم على نبينا محمد",
            sourceNote = "الصلاة على النبي ﷺ — أصلها ثابت في صحيح مسلم (من صلى عليّ واحدة صلى الله عليه بها عشرًا)",
            targetCount = 100,
            sortOrder = 2,
            isDefault = true,
        ),
        DailyWird(
            titleAr = "أستغفر الله الذي لا إله إلا هو الحي القيوم وأتوب إليه",
            sourceNote = "رواه أبو داود والترمذي وصححه الألباني",
            targetCount = 100,
            sortOrder = 3,
            isDefault = true,
        ),
        DailyWird(
            titleAr = "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير",
            sourceNote = "من قالها في يوم مائة مرة — متفق عليه (صحيح البخاري ومسلم)",
            targetCount = 100,
            sortOrder = 4,
            isDefault = true,
        ),
        DailyWird(
            titleAr = "سبحان الله وبحمده",
            sourceNote = "من قالها في يوم مائة مرة — متفق عليه (صحيح البخاري ومسلم)",
            targetCount = 100,
            sortOrder = 5,
            isDefault = true,
        ),
        DailyWird(
            titleAr = "سبحان الله العظيم",
            sourceNote = "كلمتان حبيبتان إلى الرحمن — متفق عليه (صحيح البخاري ومسلم)",
            targetCount = 100,
            sortOrder = 6,
            isDefault = true,
        ),
        DailyWird(
            titleAr = "لا إله إلا الله",
            sourceNote = "أفضل الذكر — رواه الترمذي وحسّنه",
            targetCount = 100,
            sortOrder = 7,
            isDefault = true,
        ),
    )

    val defaultTasbeehItems: List<TasbeehItemEntity> = listOf(
        TasbeehItemEntity(phraseAr = "سبحان الله", targetCount = 33, sortOrder = 1),
        TasbeehItemEntity(phraseAr = "الحمد لله", targetCount = 33, sortOrder = 2),
        TasbeehItemEntity(phraseAr = "الله أكبر", targetCount = 33, sortOrder = 3),
        TasbeehItemEntity(phraseAr = "أستغفر الله", targetCount = 100, sortOrder = 4),
    )

    suspend fun ensureSeeded(database: AppDatabase) {
        if (database.prayerTimeDao().getAlertConfigCount() == 0) {
            database.prayerTimeDao().upsertAlertConfigs(defaultPrayerAlertConfigs)
        }
        if (database.dailyWirdDao().getWirdItemCount() == 0) {
            database.dailyWirdDao().insertWirdItems(defaultWirdItems)
        }
        if (database.tasbeehDao().getTasbeehCount() == 0) {
            database.tasbeehDao().insertTasbeehItems(defaultTasbeehItems)
        }
    }
}
