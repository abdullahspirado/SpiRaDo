package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.adhan.CustomAdhanRecording
import com.example.domain.adhan.DownloadedMuezzin
import com.example.domain.model.AppFontSize
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityInfo
import com.example.domain.model.LocationMode
import com.example.domain.model.MeetingModeBehavior
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.IqamahDurations
import com.example.domain.prayer.PrayerType
import com.example.domain.salawat.SalawatReminderPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.noorDataStore: DataStore<Preferences> by preferencesDataStore(name = "noor_user_prefs")

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.noorDataStore)

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LOCATION_MODE = stringPreferencesKey("location_mode")
        val CITY_ID = stringPreferencesKey("city_id")
        val CITY_NAME_AR = stringPreferencesKey("city_name_ar")
        val COUNTRY_NAME_AR = stringPreferencesKey("country_name_ar")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val ALTITUDE = doublePreferencesKey("altitude_meters")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val CALC_METHOD = stringPreferencesKey("calculation_method")
        val ASR_MADHAB = stringPreferencesKey("asr_madhab")
        val ADJ_FAJR = intPreferencesKey("adj_fajr")
        val ADJ_SUNRISE = intPreferencesKey("adj_sunrise")
        val ADJ_DHUHR = intPreferencesKey("adj_dhuhr")
        val ADJ_ASR = intPreferencesKey("adj_asr")
        val ADJ_MAGHRIB = intPreferencesKey("adj_maghrib")
        val ADJ_ISHA = intPreferencesKey("adj_isha")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_FONT_SIZE = stringPreferencesKey("app_font_size")
        val QURAN_FONT_SIZE = floatPreferencesKey("quran_font_size_sp")
        val LAST_QURAN_PAGE = intPreferencesKey("last_quran_page")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val MEETING_MODE_ENABLED = booleanPreferencesKey("meeting_mode_enabled")
        val MEETING_MODE_BEHAVIOR = stringPreferencesKey("meeting_mode_behavior")
        val HIJRI_OFFSET_DAYS = intPreferencesKey("hijri_offset_days")
        val RAMADAN_MODE_HIDDEN = booleanPreferencesKey("ramadan_mode_hidden")
        val PRE_IFTAR_MINUTES = intPreferencesKey("pre_iftar_alert_minutes")
        val PRE_PRAYER_MINUTES = intPreferencesKey("pre_prayer_alert_minutes")
        val SELECTED_ADHAN_SOUND = stringPreferencesKey("selected_adhan_sound_id")
        val ADHAN_FAJR_SOUND = stringPreferencesKey("adhan_fajr_sound_id")
        val ADHAN_DHUHR_SOUND = stringPreferencesKey("adhan_dhuhr_sound_id")
        val ADHAN_ASR_SOUND = stringPreferencesKey("adhan_asr_sound_id")
        val ADHAN_MAGHRIB_SOUND = stringPreferencesKey("adhan_maghrib_sound_id")
        val ADHAN_ISHA_SOUND = stringPreferencesKey("adhan_isha_sound_id")
        val ADHAN_CUSTOM_RECORDINGS = stringPreferencesKey("adhan_custom_recordings_json")
        val ADHAN_DOWNLOADED_MUEZZINS = stringPreferencesKey("adhan_downloaded_muezzins_json")
        val SHOW_WEEKLY_REFLECTION_SUMMARY = booleanPreferencesKey("show_weekly_reflection_summary")
        val APPLY_ELEVATION_DIP = booleanPreferencesKey("apply_elevation_dip")
        val MUSHAF_NIGHT_MODE = stringPreferencesKey("mushaf_night_mode")
        val FASTING_REMINDER_ENABLED = booleanPreferencesKey("fasting_reminder_enabled")
        val FASTING_REMINDER_HOUR = intPreferencesKey("fasting_reminder_hour")
        val FASTING_REMINDER_MINUTE = intPreferencesKey("fasting_reminder_minute")
        val SALAWAT_ENABLED = booleanPreferencesKey("salawat_enabled")
        val SALAWAT_SOUND_ID = stringPreferencesKey("salawat_sound_id")
        val SALAWAT_INTERVAL_SECONDS = intPreferencesKey("salawat_interval_seconds")
        val SALAWAT_START_MINUTE = intPreferencesKey("salawat_start_minute_of_day")
        val SALAWAT_END_MINUTE = intPreferencesKey("salawat_end_minute_of_day")
        val SALAWAT_END_AT_FAJR = booleanPreferencesKey("salawat_end_at_fajr")
        val NEXT_PRAYER_NOTIFICATION_ENABLED = booleanPreferencesKey("next_prayer_notification_enabled")
        val GOOD_DEEDS_REMINDER_ENABLED = booleanPreferencesKey("good_deeds_reminder_enabled")
        val SUNRISE_ALERT_ENABLED = booleanPreferencesKey("sunrise_alert_enabled")
        val LAST_SUNRISE_ALERT_DATE_ISO = stringPreferencesKey("last_sunrise_alert_date_iso")
        val IQAMAH_FAJR_MINUTES = intPreferencesKey("iqamah_fajr_minutes")
        val IQAMAH_DHUHR_MINUTES = intPreferencesKey("iqamah_dhuhr_minutes")
        val IQAMAH_ASR_MINUTES = intPreferencesKey("iqamah_asr_minutes")
        val IQAMAH_MAGHRIB_MINUTES = intPreferencesKey("iqamah_maghrib_minutes")
        val IQAMAH_ISHA_MINUTES = intPreferencesKey("iqamah_isha_minutes")
        val LAST_IQAMAH_ALERT_KEY = stringPreferencesKey("last_iqamah_alert_key")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                locationMode = prefs[Keys.LOCATION_MODE].toEnumOrDefault(LocationMode.MANUAL_CITY),
                cityId = prefs[Keys.CITY_ID] ?: "makkah",
                cityNameAr = prefs[Keys.CITY_NAME_AR] ?: "مكة المكرمة",
                countryNameAr = prefs[Keys.COUNTRY_NAME_AR] ?: "السعودية",
                latitude = prefs[Keys.LATITUDE] ?: 21.4225,
                longitude = prefs[Keys.LONGITUDE] ?: 39.8262,
                altitudeMeters = prefs[Keys.ALTITUDE] ?: 277.0,
                timeZoneId = prefs[Keys.TIMEZONE_ID] ?: "Asia/Riyadh",
                calculationMethod = prefs[Keys.CALC_METHOD].toEnumOrDefault(CalculationMethod.UMM_AL_QURA),
                asrMadhab = prefs[Keys.ASR_MADHAB].toEnumOrDefault(AsrMadhab.SHAFI),
                adjustments = PrayerMinuteAdjustments(
                    fajr = prefs[Keys.ADJ_FAJR] ?: 0,
                    sunrise = prefs[Keys.ADJ_SUNRISE] ?: 0,
                    dhuhr = prefs[Keys.ADJ_DHUHR] ?: 0,
                    asr = prefs[Keys.ADJ_ASR] ?: 0,
                    maghrib = prefs[Keys.ADJ_MAGHRIB] ?: 0,
                    isha = prefs[Keys.ADJ_ISHA] ?: 0,
                ),
                themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(AppThemeMode.LIGHT),
                appFontSize = prefs[Keys.APP_FONT_SIZE].toEnumOrDefault(AppFontSize.NORMAL),
                quranFontSizeSp = prefs[Keys.QURAN_FONT_SIZE] ?: 22f,
                lastQuranPage = (prefs[Keys.LAST_QURAN_PAGE] ?: 1).coerceIn(1, 604),
                hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
                meetingModeEnabled = prefs[Keys.MEETING_MODE_ENABLED] ?: false,
                meetingModeBehavior = prefs[Keys.MEETING_MODE_BEHAVIOR].toEnumOrDefault(MeetingModeBehavior.SILENT),
                hijriOffsetDays = (prefs[Keys.HIJRI_OFFSET_DAYS] ?: 0).coerceIn(-2, 2),
                ramadanModeHidden = prefs[Keys.RAMADAN_MODE_HIDDEN] ?: false,
                preIftarAlertMinutes = prefs[Keys.PRE_IFTAR_MINUTES] ?: 15,
                prePrayerAlertMinutes = prefs[Keys.PRE_PRAYER_MINUTES] ?: 10,
                selectedAdhanSoundId = run {
                    val customRecordings = AdhanSoundPreferences.decodeCustomRecordingsJson(
                        prefs[Keys.ADHAN_CUSTOM_RECORDINGS],
                    )
                    val downloadedMuezzins = AdhanSoundPreferences.decodeDownloadedMuezzinsJson(
                        prefs[Keys.ADHAN_DOWNLOADED_MUEZZINS],
                    )
                    AdhanSoundPreferences.normalizeSoundId(
                        rawId = prefs[Keys.SELECTED_ADHAN_SOUND],
                        customRecordings = customRecordings,
                        downloadedMuezzins = downloadedMuezzins,
                    )
                },
                adhanSoundPreferences = run {
                    val customRecordings = AdhanSoundPreferences.decodeCustomRecordingsJson(
                        prefs[Keys.ADHAN_CUSTOM_RECORDINGS],
                    )
                    val downloadedMuezzins = AdhanSoundPreferences.decodeDownloadedMuezzinsJson(
                        prefs[Keys.ADHAN_DOWNLOADED_MUEZZINS],
                    )
                    val globalSound = AdhanSoundPreferences.normalizeSoundId(
                        rawId = prefs[Keys.SELECTED_ADHAN_SOUND],
                        customRecordings = customRecordings,
                        downloadedMuezzins = downloadedMuezzins,
                    )
                    val overrides = buildMap<PrayerType, String?> {
                        prefs[Keys.ADHAN_FAJR_SOUND]?.takeIf { it.isNotBlank() }?.let {
                            if (AdhanSoundPreferences.isKnownSoundId(it, customRecordings, downloadedMuezzins)) {
                                put(
                                    PrayerType.FAJR,
                                    AdhanSoundPreferences.normalizeSoundId(it, customRecordings, downloadedMuezzins),
                                )
                            }
                        }
                        prefs[Keys.ADHAN_DHUHR_SOUND]?.takeIf { it.isNotBlank() }?.let {
                            if (AdhanSoundPreferences.isKnownSoundId(it, customRecordings, downloadedMuezzins)) {
                                put(
                                    PrayerType.DHUHR,
                                    AdhanSoundPreferences.normalizeSoundId(it, customRecordings, downloadedMuezzins),
                                )
                            }
                        }
                        prefs[Keys.ADHAN_ASR_SOUND]?.takeIf { it.isNotBlank() }?.let {
                            if (AdhanSoundPreferences.isKnownSoundId(it, customRecordings, downloadedMuezzins)) {
                                put(
                                    PrayerType.ASR,
                                    AdhanSoundPreferences.normalizeSoundId(it, customRecordings, downloadedMuezzins),
                                )
                            }
                        }
                        prefs[Keys.ADHAN_MAGHRIB_SOUND]?.takeIf { it.isNotBlank() }?.let {
                            if (AdhanSoundPreferences.isKnownSoundId(it, customRecordings, downloadedMuezzins)) {
                                put(
                                    PrayerType.MAGHRIB,
                                    AdhanSoundPreferences.normalizeSoundId(it, customRecordings, downloadedMuezzins),
                                )
                            }
                        }
                        prefs[Keys.ADHAN_ISHA_SOUND]?.takeIf { it.isNotBlank() }?.let {
                            if (AdhanSoundPreferences.isKnownSoundId(it, customRecordings, downloadedMuezzins)) {
                                put(
                                    PrayerType.ISHA,
                                    AdhanSoundPreferences.normalizeSoundId(it, customRecordings, downloadedMuezzins),
                                )
                            }
                        }
                    }
                    AdhanSoundPreferences(
                        globalSoundId = globalSound,
                        perPrayerOverrides = overrides,
                        customRecordings = customRecordings,
                        downloadedMuezzins = downloadedMuezzins,
                    )
                },
                showWeeklyReflectionSummary = prefs[Keys.SHOW_WEEKLY_REFLECTION_SUMMARY] ?: true,
                applyElevationDip = prefs[Keys.APPLY_ELEVATION_DIP] ?: false,
                mushafNightMode = when (prefs[Keys.MUSHAF_NIGHT_MODE]) {
                    "DARK" -> true
                    "LIGHT" -> false
                    else -> null
                },
                fastingReminderEnabled = prefs[Keys.FASTING_REMINDER_ENABLED] ?: false,
                fastingReminderHour = (prefs[Keys.FASTING_REMINDER_HOUR] ?: 20).coerceIn(0, 23),
                fastingReminderMinute = (prefs[Keys.FASTING_REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
                salawatPreferences = SalawatReminderPreferences(
                    enabled = prefs[Keys.SALAWAT_ENABLED] ?: false,
                    soundId = SalawatReminderPreferences.normalizeSoundId(prefs[Keys.SALAWAT_SOUND_ID]),
                    intervalSeconds = SalawatReminderPreferences.normalizeIntervalSeconds(
                        prefs[Keys.SALAWAT_INTERVAL_SECONDS]
                            ?: SalawatReminderPreferences.DEFAULT_INTERVAL_SECONDS,
                    ),
                    startMinuteOfDay = SalawatReminderPreferences.normalizeMinuteOfDay(
                        prefs[Keys.SALAWAT_START_MINUTE]
                            ?: SalawatReminderPreferences.DEFAULT_START_MINUTE_OF_DAY,
                    ),
                    endMinuteOfDay = SalawatReminderPreferences.normalizeMinuteOfDay(
                        prefs[Keys.SALAWAT_END_MINUTE]
                            ?: SalawatReminderPreferences.DEFAULT_END_MINUTE_OF_DAY,
                    ),
                    endAtFajr = prefs[Keys.SALAWAT_END_AT_FAJR] ?: false,
                ),
                nextPrayerNotificationEnabled = prefs[Keys.NEXT_PRAYER_NOTIFICATION_ENABLED] ?: true,
                goodDeedsReminderEnabled = prefs[Keys.GOOD_DEEDS_REMINDER_ENABLED] ?: true,
                sunriseAlertEnabled = prefs[Keys.SUNRISE_ALERT_ENABLED] ?: true,
                iqamahDurations = IqamahDurations(
                    fajrMinutes = (prefs[Keys.IQAMAH_FAJR_MINUTES] ?: IqamahDurations.DEFAULT_FAJR_MINUTES)
                        .coerceIn(IqamahDurations.MIN_MINUTES, IqamahDurations.MAX_MINUTES),
                    dhuhrMinutes = (prefs[Keys.IQAMAH_DHUHR_MINUTES] ?: IqamahDurations.DEFAULT_DHUHR_MINUTES)
                        .coerceIn(IqamahDurations.MIN_MINUTES, IqamahDurations.MAX_MINUTES),
                    asrMinutes = (prefs[Keys.IQAMAH_ASR_MINUTES] ?: IqamahDurations.DEFAULT_ASR_MINUTES)
                        .coerceIn(IqamahDurations.MIN_MINUTES, IqamahDurations.MAX_MINUTES),
                    maghribMinutes = (prefs[Keys.IQAMAH_MAGHRIB_MINUTES] ?: IqamahDurations.DEFAULT_MAGHRIB_MINUTES)
                        .coerceIn(IqamahDurations.MIN_MINUTES, IqamahDurations.MAX_MINUTES),
                    ishaMinutes = (prefs[Keys.IQAMAH_ISHA_MINUTES] ?: IqamahDurations.DEFAULT_ISHA_MINUTES)
                        .coerceIn(IqamahDurations.MIN_MINUTES, IqamahDurations.MAX_MINUTES),
                ),
            )
        }

    suspend fun completeOnboarding(
        city: CityInfo,
        method: CalculationMethod,
        madhab: AsrMadhab,
        locationMode: LocationMode = LocationMode.MANUAL_CITY,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.LOCATION_MODE] = locationMode.name
            prefs[Keys.CITY_ID] = city.id
            prefs[Keys.CITY_NAME_AR] = city.formattedPlaceNameAr
            prefs[Keys.COUNTRY_NAME_AR] = city.countryAr
            prefs[Keys.LATITUDE] = city.latitude
            prefs[Keys.LONGITUDE] = city.longitude
            prefs[Keys.ALTITUDE] = city.altitudeMeters
            prefs[Keys.TIMEZONE_ID] = city.timeZoneId
            prefs[Keys.CALC_METHOD] = method.name
            prefs[Keys.ASR_MADHAB] = madhab.name
        }
    }

    suspend fun completeOnboardingKeepingGps(
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.LOCATION_MODE] = LocationMode.AUTO_GPS.name
            prefs[Keys.CALC_METHOD] = method.name
            prefs[Keys.ASR_MADHAB] = madhab.name
        }
    }

    suspend fun updateCityAndMethod(
        city: CityInfo,
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LOCATION_MODE] = LocationMode.MANUAL_CITY.name
            prefs[Keys.CITY_ID] = city.id
            prefs[Keys.CITY_NAME_AR] = city.formattedPlaceNameAr
            prefs[Keys.COUNTRY_NAME_AR] = city.countryAr
            prefs[Keys.LATITUDE] = city.latitude
            prefs[Keys.LONGITUDE] = city.longitude
            prefs[Keys.ALTITUDE] = city.altitudeMeters
            prefs[Keys.TIMEZONE_ID] = city.timeZoneId
            prefs[Keys.CALC_METHOD] = method.name
            prefs[Keys.ASR_MADHAB] = madhab.name
        }
    }

    suspend fun updateCalculationPreferencesOnly(
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.CALC_METHOD] = method.name
            prefs[Keys.ASR_MADHAB] = madhab.name
        }
    }

    suspend fun updateGpsLocation(
        location: com.example.data.location.ResolvedGeographicLocation,
        updateMethodToRecommended: Boolean = true,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LOCATION_MODE] = LocationMode.AUTO_GPS.name
            prefs[Keys.CITY_ID] = location.cityId
            prefs[Keys.CITY_NAME_AR] = location.cityNameAr
            prefs[Keys.COUNTRY_NAME_AR] = location.countryNameAr
            prefs[Keys.LATITUDE] = location.latitude
            prefs[Keys.LONGITUDE] = location.longitude
            prefs[Keys.ALTITUDE] = location.altitudeMeters
            prefs[Keys.TIMEZONE_ID] = location.timeZoneId
            if (updateMethodToRecommended) {
                prefs[Keys.CALC_METHOD] = location.recommendedMethod.name
            }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppFontSize(size: AppFontSize) {
        dataStore.edit { it[Keys.APP_FONT_SIZE] = size.name }
    }

    suspend fun setMeetingModeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.MEETING_MODE_ENABLED] = enabled }
    }

    suspend fun setMeetingModeBehavior(behavior: MeetingModeBehavior) {
        dataStore.edit { it[Keys.MEETING_MODE_BEHAVIOR] = behavior.name }
    }

    suspend fun setHapticEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_ENABLED] = enabled }
    }

    suspend fun setQuranFontSizeSp(fontSizeSp: Float) {
        dataStore.edit { it[Keys.QURAN_FONT_SIZE] = fontSizeSp.coerceIn(16f, 36f) }
    }

    suspend fun setLastQuranPage(page: Int) {
        dataStore.edit { it[Keys.LAST_QURAN_PAGE] = page.coerceIn(1, 604) }
    }

    suspend fun setHijriOffsetDays(offset: Int) {
        dataStore.edit { it[Keys.HIJRI_OFFSET_DAYS] = offset.coerceIn(-2, 2) }
    }

    suspend fun setRamadanModeHidden(hidden: Boolean) {
        dataStore.edit { it[Keys.RAMADAN_MODE_HIDDEN] = hidden }
    }

    suspend fun setShowWeeklyReflectionSummary(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_WEEKLY_REFLECTION_SUMMARY] = show }
    }

    suspend fun setApplyElevationDip(enabled: Boolean) {
        dataStore.edit { it[Keys.APPLY_ELEVATION_DIP] = enabled }
    }

    suspend fun setMushafNightMode(nightMode: Boolean?) {
        dataStore.edit { prefs ->
            when (nightMode) {
                true -> prefs[Keys.MUSHAF_NIGHT_MODE] = "DARK"
                false -> prefs[Keys.MUSHAF_NIGHT_MODE] = "LIGHT"
                null -> prefs.remove(Keys.MUSHAF_NIGHT_MODE)
            }
        }
    }

    suspend fun setPrayerMinuteAdjustments(adjustments: PrayerMinuteAdjustments) {
        dataStore.edit { prefs ->
            prefs[Keys.ADJ_FAJR] = adjustments.fajr.coerceIn(-30, 30)
            prefs[Keys.ADJ_SUNRISE] = adjustments.sunrise.coerceIn(-30, 30)
            prefs[Keys.ADJ_DHUHR] = adjustments.dhuhr.coerceIn(-30, 30)
            prefs[Keys.ADJ_ASR] = adjustments.asr.coerceIn(-30, 30)
            prefs[Keys.ADJ_MAGHRIB] = adjustments.maghrib.coerceIn(-30, 30)
            prefs[Keys.ADJ_ISHA] = adjustments.isha.coerceIn(-30, 30)
        }
    }

    suspend fun setFastingReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FASTING_REMINDER_ENABLED] = enabled }
    }

    suspend fun setFastingReminderTime(hour: Int, minute: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.FASTING_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.FASTING_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setGlobalAdhanSound(soundId: String) {
        dataStore.edit { prefs ->
            val recordings = AdhanSoundPreferences.decodeCustomRecordingsJson(
                prefs[Keys.ADHAN_CUSTOM_RECORDINGS],
            )
            val downloaded = AdhanSoundPreferences.decodeDownloadedMuezzinsJson(
                prefs[Keys.ADHAN_DOWNLOADED_MUEZZINS],
            )
            val normalized = AdhanSoundPreferences.normalizeSoundId(soundId, recordings, downloaded)
            prefs[Keys.SELECTED_ADHAN_SOUND] = normalized
        }
    }

    suspend fun setPrayerAdhanSound(prayerType: PrayerType, soundId: String?) {
        val key = prayerAdhanKeyFor(prayerType) ?: return
        dataStore.edit { prefs ->
            if (soundId.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                val recordings = AdhanSoundPreferences.decodeCustomRecordingsJson(
                    prefs[Keys.ADHAN_CUSTOM_RECORDINGS],
                )
                val downloaded = AdhanSoundPreferences.decodeDownloadedMuezzinsJson(
                    prefs[Keys.ADHAN_DOWNLOADED_MUEZZINS],
                )
                val normalized = AdhanSoundPreferences.normalizeSoundId(soundId, recordings, downloaded)
                prefs[key] = normalized
            }
        }
    }

    suspend fun setDownloadedAdhanMuezzins(muezzins: List<DownloadedMuezzin>): List<String> {
        val resetNames = LinkedHashSet<String>()
        dataStore.edit { prefs ->
            val previousDownloaded = AdhanSoundPreferences.decodeDownloadedMuezzinsJson(
                prefs[Keys.ADHAN_DOWNLOADED_MUEZZINS],
            )
            val prevById = previousDownloaded.associateBy { it.id }
            val newIds = muezzins.map { it.id }.toSet()
            prefs[Keys.ADHAN_DOWNLOADED_MUEZZINS] =
                AdhanSoundPreferences.encodeDownloadedMuezzinsJson(muezzins)

            val globalId = prefs[Keys.SELECTED_ADHAN_SOUND]
            if (!globalId.isNullOrBlank() && globalId in prevById && globalId !in newIds) {
                prefs[Keys.SELECTED_ADHAN_SOUND] = AdhanSoundPreferences.DEFAULT_MUEZZIN_ID
                prevById[globalId]?.displayNameAr?.let { resetNames.add(it) }
            }
            listOf(
                Keys.ADHAN_FAJR_SOUND,
                Keys.ADHAN_DHUHR_SOUND,
                Keys.ADHAN_ASR_SOUND,
                Keys.ADHAN_MAGHRIB_SOUND,
                Keys.ADHAN_ISHA_SOUND,
            ).forEach { key ->
                val selected = prefs[key]
                if (!selected.isNullOrBlank() && selected in prevById && selected !in newIds) {
                    prefs[key] = AdhanSoundPreferences.DEFAULT_MUEZZIN_ID
                    prevById[selected]?.displayNameAr?.let { resetNames.add(it) }
                }
            }
        }
        return resetNames.toList()
    }

    suspend fun addCustomAdhanRecording(recording: CustomAdhanRecording) {
        dataStore.edit { prefs ->
            val current = AdhanSoundPreferences.decodeCustomRecordingsJson(
                prefs[Keys.ADHAN_CUSTOM_RECORDINGS],
            )
            val updated = current.filterNot { it.id == recording.id } + recording
            prefs[Keys.ADHAN_CUSTOM_RECORDINGS] = AdhanSoundPreferences.encodeCustomRecordingsJson(updated)
        }
    }

    suspend fun removeCustomAdhanRecording(recordingId: String): CustomAdhanRecording? {
        var removed: CustomAdhanRecording? = null
        dataStore.edit { prefs ->
            val current = AdhanSoundPreferences.decodeCustomRecordingsJson(
                prefs[Keys.ADHAN_CUSTOM_RECORDINGS],
            )
            removed = current.firstOrNull { it.id == recordingId }
            val updated = current.filterNot { it.id == recordingId }
            prefs[Keys.ADHAN_CUSTOM_RECORDINGS] = AdhanSoundPreferences.encodeCustomRecordingsJson(updated)

            if (prefs[Keys.SELECTED_ADHAN_SOUND] == recordingId) {
                prefs[Keys.SELECTED_ADHAN_SOUND] = AdhanSoundPreferences.DEFAULT_MUEZZIN_ID
            }
            listOf(
                Keys.ADHAN_FAJR_SOUND,
                Keys.ADHAN_DHUHR_SOUND,
                Keys.ADHAN_ASR_SOUND,
                Keys.ADHAN_MAGHRIB_SOUND,
                Keys.ADHAN_ISHA_SOUND,
            ).forEach { key ->
                if (prefs[key] == recordingId) {
                    prefs.remove(key)
                }
            }
        }
        return removed
    }

    suspend fun setSalawatEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SALAWAT_ENABLED] = enabled }
    }

    suspend fun setSalawatSoundId(soundId: String) {
        val normalized = SalawatReminderPreferences.normalizeSoundId(soundId)
        dataStore.edit { it[Keys.SALAWAT_SOUND_ID] = normalized }
    }

    suspend fun setSalawatIntervalSeconds(seconds: Int) {
        val normalized = SalawatReminderPreferences.normalizeIntervalSeconds(seconds)
        dataStore.edit { it[Keys.SALAWAT_INTERVAL_SECONDS] = normalized }
    }

    suspend fun setSalawatStartMinuteOfDay(minuteOfDay: Int) {
        val normalized = SalawatReminderPreferences.normalizeMinuteOfDay(minuteOfDay)
        dataStore.edit { it[Keys.SALAWAT_START_MINUTE] = normalized }
    }

    suspend fun setSalawatEndMinuteOfDay(minuteOfDay: Int) {
        val normalized = SalawatReminderPreferences.normalizeMinuteOfDay(minuteOfDay)
        dataStore.edit {
            it[Keys.SALAWAT_END_MINUTE] = normalized
            it[Keys.SALAWAT_END_AT_FAJR] = false
        }
    }

    suspend fun setSalawatEndAtFajr(endAtFajr: Boolean) {
        dataStore.edit { it[Keys.SALAWAT_END_AT_FAJR] = endAtFajr }
    }

    suspend fun setNextPrayerNotificationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NEXT_PRAYER_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun setGoodDeedsReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GOOD_DEEDS_REMINDER_ENABLED] = enabled }
    }

    suspend fun setSunriseAlertEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SUNRISE_ALERT_ENABLED] = enabled }
    }

    suspend fun markSunriseAlertFiredIfNotToday(dateIso: String): Boolean {
        var shouldFire = false
        dataStore.edit { prefs ->
            val lastDate = prefs[Keys.LAST_SUNRISE_ALERT_DATE_ISO]
            if (lastDate != dateIso) {
                prefs[Keys.LAST_SUNRISE_ALERT_DATE_ISO] = dateIso
                shouldFire = true
            }
        }
        return shouldFire
    }

    suspend fun setIqamahMinutesForPrayer(prayerType: PrayerType, minutes: Int) {
        val clamped = minutes.coerceIn(IqamahDurations.MIN_MINUTES, IqamahDurations.MAX_MINUTES)
        val key = iqamahKeyFor(prayerType) ?: return
        dataStore.edit { prefs ->
            prefs[key] = clamped
        }
    }

    suspend fun markIqamahAlertFiredIfNew(eventKey: String): Boolean {
        var shouldFire = false
        dataStore.edit { prefs ->
            if (prefs[Keys.LAST_IQAMAH_ALERT_KEY] != eventKey) {
                prefs[Keys.LAST_IQAMAH_ALERT_KEY] = eventKey
                shouldFire = true
            }
        }
        return shouldFire
    }

    private fun iqamahKeyFor(prayerType: PrayerType): Preferences.Key<Int>? = when (prayerType) {
        PrayerType.FAJR -> Keys.IQAMAH_FAJR_MINUTES
        PrayerType.DHUHR -> Keys.IQAMAH_DHUHR_MINUTES
        PrayerType.ASR -> Keys.IQAMAH_ASR_MINUTES
        PrayerType.MAGHRIB -> Keys.IQAMAH_MAGHRIB_MINUTES
        PrayerType.ISHA -> Keys.IQAMAH_ISHA_MINUTES
        PrayerType.SUNRISE -> null
    }

    private fun prayerAdhanKeyFor(prayerType: PrayerType): Preferences.Key<String>? = when (prayerType) {
        PrayerType.FAJR -> Keys.ADHAN_FAJR_SOUND
        PrayerType.DHUHR -> Keys.ADHAN_DHUHR_SOUND
        PrayerType.ASR -> Keys.ADHAN_ASR_SOUND
        PrayerType.MAGHRIB -> Keys.ADHAN_MAGHRIB_SOUND
        PrayerType.ISHA -> Keys.ADHAN_ISHA_SOUND
        PrayerType.SUNRISE -> null
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        if (this == null) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}
