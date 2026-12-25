package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "prayer_times",
    indices = [
        Index(
            name = "idx_prayer_times_lookup",
            value = ["city_id", "calculation_method", "asr_madhab", "date_iso"],
            unique = true,
        ),
        Index(name = "idx_prayer_times_date", value = ["date_iso"]),
        Index(name = "idx_prayer_times_hijri", value = ["hijri_year", "hijri_month", "hijri_day"]),
    ],
)
data class PrayerTime(
    @PrimaryKey
    @ColumnInfo(name = "schedule_key")
    val scheduleKey: String, // "$dateIso|$cityId|$calculationMethod|$asrMadhab"
    @ColumnInfo(name = "date_iso")
    val dateIso: String, // YYYY-MM-DD in local IANA timezone
    @ColumnInfo(name = "city_id")
    val cityId: String,
    @ColumnInfo(name = "city_name_ar")
    val cityNameAr: String,
    @ColumnInfo(name = "timezone_id")
    val timeZoneId: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double,
    @ColumnInfo(name = "longitude")
    val longitude: Double,
    @ColumnInfo(name = "altitude_meters")
    val altitudeMeters: Double,
    @ColumnInfo(name = "calculation_method")
    val calculationMethod: String,
    @ColumnInfo(name = "asr_madhab")
    val asrMadhab: String,
    @ColumnInfo(name = "fajr_epoch_ms")
    val fajrEpochMs: Long,
    @ColumnInfo(name = "sunrise_epoch_ms")
    val sunriseEpochMs: Long,
    @ColumnInfo(name = "dhuhr_epoch_ms")
    val dhuhrEpochMs: Long,
    @ColumnInfo(name = "asr_epoch_ms")
    val asrEpochMs: Long,
    @ColumnInfo(name = "maghrib_epoch_ms")
    val maghribEpochMs: Long,
    @ColumnInfo(name = "isha_epoch_ms")
    val ishaEpochMs: Long,
    @ColumnInfo(name = "hijri_year")
    val hijriYear: Int = 0,
    @ColumnInfo(name = "hijri_month")
    val hijriMonth: Int = 0,
    @ColumnInfo(name = "hijri_day")
    val hijriDay: Int = 0,
    @ColumnInfo(name = "computed_at_epoch_ms")
    val computedAtEpochMs: Long,
)

@Entity(
    tableName = "prayer_alert_configs",
    indices = [
        Index(name = "idx_prayer_alerts_sort", value = ["sort_order"]),
    ],
)
data class PrayerAlertConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "prayer_key")
    val prayerKey: String, // FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA
    @ColumnInfo(name = "display_name_ar")
    val displayNameAr: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "enabled")
    val enabled: Boolean = true,
    @ColumnInfo(name = "sound_type")
    val soundType: String = "ADHAN_FULL", // ADHAN_FULL, CALM_TONE, SYSTEM_DEFAULT, SILENT
    @ColumnInfo(name = "pre_alert_minutes")
    val preAlertMinutes: Int = 0,
    @ColumnInfo(name = "vibrate")
    val vibrate: Boolean = true,
    @ColumnInfo(name = "minute_offset")
    val minuteOffset: Int = 0,
)
