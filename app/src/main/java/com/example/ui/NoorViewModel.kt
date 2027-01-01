package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AdhanAudioManager
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.audio.SalawatAudioPlayer
import com.example.audio.SalawatPreviewState
import com.example.data.adhan.CustomAdhanImportResult
import com.example.data.adhan.CustomAdhanStorage
import com.example.data.local.entities.Athkar
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.data.local.entities.SelfReflectionEntity
import com.example.data.local.entities.TasbeehItemEntity
import com.example.data.local.entities.TasbeehLogEntity
import com.example.data.local.entities.WirdDailyLogEntity
import com.example.data.location.LocationProvider
import com.example.data.location.LocationResult
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HisnAlMuslimRepository
import com.example.data.repository.NoorLocalRepository
import com.example.data.repository.PrayerRepository
import com.example.data.repository.QuranRepository
import com.example.data.repository.SelfReflectionRepository
import com.example.domain.adhkar.DailyMorningEveningWirdSummary
import com.example.domain.adhkar.HisnAlMuslimDocument
import com.example.domain.adhkar.HisnAlMuslimParser
import com.example.domain.adhkar.HisnDhikr
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityInfo
import com.example.domain.model.MeetingModeBehavior
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerType
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafDocument
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.MushafSurah
import com.example.domain.quran.QuranSearchIndex
import com.example.domain.reflection.ReflectionFocusArea
import com.example.domain.reflection.ReflectionQuestion
import com.example.domain.reflection.WeeklyReflectionSummary
import com.example.notifications.FastingReminderScheduler
import com.example.notifications.PrayerAlertScheduler
import com.example.notifications.SalawatReminderScheduler
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LocationFeedbackAction {
    NONE,
    OPEN_LOCATION_SETTINGS,
    OPEN_APP_SETTINGS,
}

sealed interface LocationSyncState {
    data object Idle : LocationSyncState
    data object Locating : LocationSyncState
    data class Feedback(
        val messageAr: String,
        val isError: Boolean,
        val action: LocationFeedbackAction = LocationFeedbackAction.NONE,
    ) : LocationSyncState
}

sealed interface NoorUiState {
    data object Loading : NoorUiState
    data class Ready(
        val preferences: UserPreferences,
        val todayDateIso: String,
        val wirdItems: List<DailyWird>,
        val todayWirdLogs: List<WirdDailyLogEntity>,
        val wirdStreakCount: Int,
        val todayWirdCompletionPercent: Int,
        val adhkarItems: List<Athkar>,
        val todayAthkarProgress: List<AthkarProgressEntity>,
        val hisnDocument: HisnAlMuslimDocument?,
        val hisnLoadError: String?,
        val hisnFavoriteIds: Set<String>,
        val dailyMorningEveningWird: DailyMorningEveningWirdSummary,
        val prayerAlertConfigs: List<PrayerAlertConfigEntity>,
        val todayPrayerTime: PrayerTime?,
        val tomorrowPrayerTime: PrayerTime?,
        val locationSyncState: LocationSyncState,
        val tasbeehItems: List<TasbeehItemEntity>,
        val tasbeehTodayTotal: Int,
        val tasbeehRecentLogs: List<TasbeehLogEntity>,
        val lastAddedTasbeehId: Long?,
        val mushafDocument: MushafDocument?,
        val mushafLoadError: String?,
        val quranSearchIndex: QuranSearchIndex? = null,
        val quranBookmarks: List<QuranBookmarkEntity>,
        val quranActionFeedback: String?,
        val todayReflection: SelfReflectionEntity?,
        val allReflections: List<SelfReflectionEntity>,
        val weeklyReflectionSummary: WeeklyReflectionSummary,
        val reflectionFeedback: String?,
        val adhanPreviewState: AdhanPreviewState = AdhanPreviewState.Idle,
        val adhanRecordingState: AdhanVoiceRecordingState = AdhanVoiceRecordingState.Idle,
        val adhanFeedback: String? = null,
        val salawatPreviewState: SalawatPreviewState = SalawatPreviewState.Idle,
        val salawatFeedback: String? = null,
        val isRecalculatingPrayerTimes: Boolean = false,
    ) : NoorUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NoorViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val prayerRepository: PrayerRepository,
    private val localRepository: NoorLocalRepository,
    private val quranRepository: QuranRepository,
    private val hisnAlMuslimRepository: HisnAlMuslimRepository,
    private val selfReflectionRepository: SelfReflectionRepository,
    private val locationProvider: LocationProvider,
    private val prayerAlertScheduler: PrayerAlertScheduler? = null,
    private val fastingReminderScheduler: FastingReminderScheduler? = null,
    private val adhanAudioManager: AdhanAudioManager? = null,
    private val customAdhanStorage: CustomAdhanStorage? = null,
    private val salawatAudioPlayer: SalawatAudioPlayer? = null,
    private val salawatReminderScheduler: SalawatReminderScheduler? = null,
    private val nextPrayerSyncHandler: ((Boolean, UserPreferences, PrayerTime?, PrayerTime?) -> Unit)? = null,
    private val goodDeedsReminderScheduler: com.example.notifications.GoodDeedsReminderScheduler? = null,
    private val sunriseReminderScheduler: com.example.notifications.SunriseReminderScheduler? = null,
    private val iqamahAlertScheduler: com.example.notifications.IqamahAlertScheduler? = null,
) : ViewModel() {

    private val _dateRefreshTick = MutableStateFlow(0L)
    private val _locationSyncState = MutableStateFlow<LocationSyncState>(LocationSyncState.Idle)
    private val _quranActionFeedback = MutableStateFlow<String?>(null)
    private val _mushafDocument = MutableStateFlow<MushafDocument?>(null)
    private val _mushafLoadError = MutableStateFlow<String?>(null)
    private val _quranSearchIndex = MutableStateFlow<QuranSearchIndex?>(null)
    private val _hisnDocument = MutableStateFlow<HisnAlMuslimDocument?>(null)
    private val _hisnLoadError = MutableStateFlow<String?>(null)
    private val _reflectionFeedback = MutableStateFlow<String?>(null)
    private val _adhanFeedback = MutableStateFlow<String?>(null)
    private val _salawatFeedback = MutableStateFlow<String?>(null)
    private val _lastAddedTasbeehId = MutableStateFlow<Long?>(null)
    private val _isRecalculatingPrayerTimes = MutableStateFlow(false)

    private var reflectionFeedbackJob: Job? = null
    private var locationFeedbackJob: Job? = null
    private var adhanFeedbackJob: Job? = null
    private var salawatFeedbackJob: Job? = null

    private data class PrayerCalcKey(
        val cityId: String,
        val latitude: Double,
        val longitude: Double,
        val altitudeMeters: Double,
        val timeZoneId: String,
        val method: CalculationMethod,
        val madhab: AsrMadhab,
        val adjustments: PrayerMinuteAdjustments,
        val hijriOffsetDays: Int,
        val applyElevationDip: Boolean,
    )

    private val activeTodayDateFlow = combine(
        preferencesRepository.preferencesFlow.map { it.timeZoneId }.distinctUntilChanged(),
        _dateRefreshTick,
    ) { tzId, _ ->
        CalendarDate.todayIn(tzId)
    }.distinctUntilChanged()

    private val activeTodayTomorrowFlow = prayerRepository.observeActiveTodayAndTomorrow(
        dateRefreshTrigger = _dateRefreshTick,
    )

    init {
        viewModelScope.launch {
            runCatching { localRepository.initializeDefaults() }
                .onFailure { err -> Log.e("NoorViewModel", "initializeDefaults failed safely", err) }
            runCatching { prayerRepository.ensureDefaultAlertConfigs() }
                .onFailure { err -> Log.e("NoorViewModel", "ensureDefaultAlertConfigs failed safely", err) }
        }

        loadMushafSafe()
        loadHisnAlMuslimSafe()

        // Automatically tick at local midnight in the active city's timezone so dates roll over live
        viewModelScope.launch {
            preferencesRepository.preferencesFlow
                .map { it.timeZoneId }
                .distinctUntilChanged()
                .collectLatest { tzId ->
                    while (isActive) {
                        val msUntilMidnight = millisUntilNextMidnight(tzId)
                        delay(msUntilMidnight + 1_500L)
                        _dateRefreshTick.value = System.currentTimeMillis()
                    }
                }
        }

        // Automatically recalculate & persist 30-day schedule in Room whenever prayer parameters or day change
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                    PrayerCalcKey(
                        cityId = prefs.cityId,
                        latitude = prefs.latitude,
                        longitude = prefs.longitude,
                        altitudeMeters = prefs.altitudeMeters,
                        timeZoneId = prefs.timeZoneId,
                        method = prefs.calculationMethod,
                        madhab = prefs.asrMadhab,
                        adjustments = prefs.adjustments,
                        hijriOffsetDays = prefs.hijriOffsetDays,
                        applyElevationDip = prefs.applyElevationDip,
                    )
                },
                activeTodayDateFlow,
            ) { prefs, _ -> prefs }
                .collectLatest {
                    _isRecalculatingPrayerTimes.value = true
                    try {
                        runCatching { prayerRepository.recalculateActiveSchedule(daysAhead = 30) }
                            .onFailure { err -> Log.e("NoorViewModel", "recalculateActiveSchedule failed safely", err) }
                    } finally {
                        _isRecalculatingPrayerTimes.value = false
                    }
                }
        }

        // Automatically reschedule local prayer notifications whenever schedule, alerts, or meeting mode change
        if (prayerAlertScheduler != null) {
            viewModelScope.launch {
                combine(
                    activeTodayTomorrowFlow,
                    prayerRepository.alertConfigs,
                    preferencesRepository.preferencesFlow,
                ) { (today, tomorrow), configs, prefs ->
                    Triple(today to tomorrow, configs, prefs)
                }.collectLatest { (schedules, configs, prefs) ->
                    runCatching {
                        prayerAlertScheduler.scheduleUpcomingAlerts(
                            today = schedules.first,
                            tomorrow = schedules.second,
                            alertConfigs = configs,
                            preferences = prefs,
                        )
                    }.onFailure { err ->
                        Log.w("NoorViewModel", "scheduleUpcomingAlerts failed safely", err)
                    }
                }
            }
        }

        // Automatically sync evening fasting reminders when toggle, time, Hijri offset, or day change
        if (fastingReminderScheduler != null) {
            viewModelScope.launch {
                combine(
                    preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.fastingReminderEnabled,
                            prefs.fastingReminderHour,
                            prefs.fastingReminderMinute,
                            prefs.hijriOffsetDays,
                            prefs.timeZoneId,
                        )
                    },
                    activeTodayDateFlow,
                ) { prefs, _ -> prefs }
                    .collectLatest { prefs ->
                        runCatching { fastingReminderScheduler.syncSchedule(prefs) }
                            .onFailure { err -> Log.w("NoorViewModel", "fastingReminderScheduler sync failed safely", err) }
                    }
            }
        }

        // Automatically sync Salawat on the Prophet reminder (Foreground Service < 60s or AlarmManager >= 60s)
        if (salawatReminderScheduler != null) {
            viewModelScope.launch {
                combine(
                    preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.salawatPreferences,
                            prefs.timeZoneId,
                            prefs.cityId,
                            prefs.calculationMethod,
                            prefs.asrMadhab,
                            prefs.adjustments,
                        )
                    },
                    activeTodayTomorrowFlow,
                ) { prefs, (today, tomorrow) ->
                    Triple(prefs, today, tomorrow)
                }.collectLatest { (prefs, today, tomorrow) ->
                    runCatching {
                        salawatReminderScheduler.syncSchedule(
                            preferences = prefs,
                            todayPrayerTime = today,
                            tomorrowPrayerTime = tomorrow,
                        )
                    }.onFailure { err ->
                        Log.w("NoorViewModel", "salawatReminderScheduler sync failed safely", err)
                    }
                }
            }
        }

        // Automatically sync the ongoing silent "الصلاة القادمة" notification service
        if (nextPrayerSyncHandler != null) {
            viewModelScope.launch {
                combine(
                    preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.nextPrayerNotificationEnabled,
                            prefs.timeZoneId,
                            prefs.cityId,
                            prefs.cityNameAr,
                            prefs.latitude,
                            prefs.longitude,
                            prefs.calculationMethod,
                            prefs.asrMadhab,
                            prefs.adjustments,
                            prefs.hijriOffsetDays,
                            prefs.onboardingCompleted,
                            prefs.locationMode,
                        )
                    },
                    activeTodayTomorrowFlow,
                ) { prefs, (today, tomorrow) ->
                    Triple(prefs, today, tomorrow)
                }.collectLatest { (prefs, today, tomorrow) ->
                    runCatching {
                        nextPrayerSyncHandler.invoke(
                            prefs.nextPrayerNotificationEnabled,
                            prefs,
                            today,
                            tomorrow,
                        )
                    }.onFailure { err ->
                        Log.w("NoorViewModel", "nextPrayerSyncHandler failed safely", err)
                    }
                }
            }
        }

        // Automatically sync the daily post-Isha good deeds reminder
        if (goodDeedsReminderScheduler != null) {
            viewModelScope.launch {
                combine(
                    preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.goodDeedsReminderEnabled,
                            prefs.timeZoneId,
                            prefs.cityId,
                            prefs.calculationMethod,
                            prefs.asrMadhab,
                            prefs.adjustments,
                        )
                    },
                    activeTodayTomorrowFlow,
                ) { prefs, (today, tomorrow) ->
                    Triple(prefs, today, tomorrow)
                }.collectLatest { (prefs, today, tomorrow) ->
                    runCatching {
                        goodDeedsReminderScheduler.syncSchedule(
                            preferences = prefs,
                            todayPrayerTime = today,
                            tomorrowPrayerTime = tomorrow,
                        )
                    }.onFailure { err ->
                        Log.w("NoorViewModel", "goodDeedsReminderScheduler sync failed safely", err)
                    }
                }
            }
        }

        // Automatically sync the daily once-per-day Sunrise ("وقت صلاة الضحى") alert
        if (sunriseReminderScheduler != null) {
            viewModelScope.launch {
                combine(
                    preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.sunriseAlertEnabled,
                            prefs.timeZoneId,
                            prefs.cityId,
                            prefs.calculationMethod,
                            prefs.asrMadhab,
                            prefs.adjustments,
                        )
                    },
                    activeTodayTomorrowFlow,
                ) { prefs, (today, tomorrow) ->
                    Triple(prefs, today, tomorrow)
                }.collectLatest { (prefs, today, tomorrow) ->
                    runCatching {
                        sunriseReminderScheduler.syncSchedule(
                            preferences = prefs,
                            todayPrayerTime = today,
                            tomorrowPrayerTime = tomorrow,
                        )
                    }.onFailure { err ->
                        Log.w("NoorViewModel", "sunriseReminderScheduler sync failed safely", err)
                    }
                }
            }
        }

        // Automatically sync the Iqamah countdown-end alert
        if (iqamahAlertScheduler != null) {
            viewModelScope.launch {
                combine(
                    preferencesRepository.preferencesFlow.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.iqamahDurations,
                            prefs.timeZoneId,
                            prefs.cityId,
                            prefs.calculationMethod,
                            prefs.asrMadhab,
                            prefs.adjustments,
                        )
                    },
                    activeTodayTomorrowFlow,
                ) { prefs, (today, tomorrow) ->
                    Triple(prefs, today, tomorrow)
                }.collectLatest { (prefs, today, tomorrow) ->
                    runCatching {
                        iqamahAlertScheduler.syncSchedule(
                            preferences = prefs,
                            todayPrayerTime = today,
                            tomorrowPrayerTime = tomorrow,
                        )
                    }.onFailure { err ->
                        Log.w("NoorViewModel", "iqamahAlertScheduler sync failed safely", err)
                    }
                }
            }
        }
    }

    fun onAppForegrounded() {
        _dateRefreshTick.value = System.currentTimeMillis()
        rescheduleUpcomingPrayerAlarms()
        syncNextPrayerNotificationNow()
    }

    fun onNotificationPermissionGranted() {
        rescheduleUpcomingPrayerAlarms()
        syncNextPrayerNotificationNow()
    }

    private fun syncNextPrayerNotificationNow() {
        val handler = nextPrayerSyncHandler ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val prefs = preferencesRepository.preferencesFlow.first()
                val todayDate = CalendarDate.todayIn(prefs.timeZoneId)
                val tomorrowDate = todayDate.plusDays(1)
                val today = prayerRepository.getPrayerTimeForDate(
                    dateIso = todayDate.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
                val tomorrow = prayerRepository.getPrayerTimeForDate(
                    dateIso = tomorrowDate.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
                handler.invoke(prefs.nextPrayerNotificationEnabled, prefs, today, tomorrow)
            }.onFailure { err ->
                Log.w("NoorViewModel", "syncNextPrayerNotificationNow failed safely", err)
            }
        }
    }

    fun rescheduleUpcomingPrayerAlarms() {
        val scheduler = prayerAlertScheduler ?: return
        viewModelScope.launch(Dispatchers.IO) {
            prayerRepository.ensureDefaultAlertConfigs()
            val prefs = preferencesRepository.preferencesFlow.first()
            val today = CalendarDate.todayIn(prefs.timeZoneId)
            val tomorrow = today.plusDays(1)
            var todaySchedule = prayerRepository.getPrayerTimeForDate(
                dateIso = today.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            var tomorrowSchedule = prayerRepository.getPrayerTimeForDate(
                dateIso = tomorrow.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            if (todaySchedule == null || tomorrowSchedule == null) {
                prayerRepository.recalculateActiveSchedule(daysAhead = 30)
                todaySchedule = prayerRepository.getPrayerTimeForDate(
                    dateIso = today.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
                tomorrowSchedule = prayerRepository.getPrayerTimeForDate(
                    dateIso = tomorrow.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
            }
            val configs = prayerRepository.alertConfigs.first()
            scheduler.scheduleUpcomingAlerts(
                today = todaySchedule,
                tomorrow = tomorrowSchedule,
                alertConfigs = configs,
                preferences = prefs,
            )
        }
    }

    private fun loadMushafSafe() {
        viewModelScope.launch {
            _mushafLoadError.value = null
            runCatching { quranRepository.loadMushaf() }
                .onSuccess { doc ->
                    _mushafDocument.value = doc
                    if (doc.pages.isEmpty()) {
                        _mushafLoadError.value = "تعذر قراءة صفحات المصحف المحلي."
                    } else {
                        runCatching { quranRepository.getOrBuildSearchIndex(doc) }
                            .onSuccess { index -> _quranSearchIndex.value = index }
                    }
                }
                .onFailure {
                    _mushafLoadError.value = "تعذر تحميل ملف المصحف المحلي. يرجى المحاولة مرة أخرى."
                }
        }
    }

    fun retryLoadMushaf() {
        loadMushafSafe()
    }

    private fun loadHisnAlMuslimSafe() {
        viewModelScope.launch {
            _hisnLoadError.value = null
            runCatching { hisnAlMuslimRepository.loadDocument() }
                .onSuccess { doc ->
                    _hisnDocument.value = doc
                    if (doc.categories.isEmpty()) {
                        _hisnLoadError.value = "تعذر قراءة أقسام الأذكار من ملف حصن المسلم المحلي."
                    }
                }
                .onFailure {
                    _hisnLoadError.value = "تعذر تحميل ملف أذكار حصن المسلم المحلي. يرجى المحاولة مرة أخرى."
                }
        }
    }

    fun retryLoadHisnAlMuslim() {
        loadHisnAlMuslimSafe()
    }

    private val todayTasbeehTotalFlow = activeTodayDateFlow
        .flatMapLatest { today ->
            localRepository.observeTodayTasbeehTotal(today.toIsoString())
        }

    private val hisnMetaFlow = combine(
        _hisnDocument,
        _hisnLoadError,
        hisnAlMuslimRepository.observeFavoriteDhikrIds(),
    ) { doc, error, favIds ->
        Triple(doc, error, favIds)
    }

    private val todayAthkarAndWirdFlow = activeTodayDateFlow.flatMapLatest { today ->
        val todayIso = today.toIsoString()
        combine(
            hisnAlMuslimRepository.observeProgressForDate(todayIso),
            hisnMetaFlow,
            localRepository.observeWirdDailyLogs(todayIso),
            localRepository.wirdStreakDays,
            localRepository.dailyWirdItems,
        ) { athkarProgress, (hisnDoc, hisnError, hisnFavorites), wirdLogs, streakDays, wirdItems ->
            val streakCount = NoorLocalRepository.computeConsecutiveStreak(todayIso, streakDays)
            val logsByItemId = wirdLogs.associateBy { it.wirdItemId }
            val targetTotal = wirdItems.sumOf { it.targetCount.coerceAtLeast(1) }
            val completedTotal = wirdItems.sumOf { item ->
                (logsByItemId[item.id]?.completedCount ?: 0).coerceIn(0, item.targetCount.coerceAtLeast(1))
            }
            val completionPercent = if (targetTotal > 0) {
                ((completedTotal * 100.0) / targetTotal).toInt().coerceIn(0, 100)
            } else {
                0
            }
            val morningEveningSummary = HisnAlMuslimParser.computeMorningEveningWirdSummary(
                document = hisnDoc,
                todayProgress = athkarProgress,
            )
            AthkarWirdState(
                athkarProgress = athkarProgress,
                hisnDocument = hisnDoc,
                hisnLoadError = hisnError,
                hisnFavoriteIds = hisnFavorites,
                dailyMorningEveningWird = morningEveningSummary,
                wirdLogs = wirdLogs,
                wirdStreakCount = streakCount,
                wirdCompletionPercent = completionPercent,
            )
        }
    }

    private val baseDataFlow = combine(
        preferencesRepository.preferencesFlow,
        activeTodayDateFlow,
        localRepository.dailyWirdItems,
        localRepository.allAthkar,
        prayerRepository.alertConfigs,
    ) { prefs, todayDate, wirdItems, adhkarItems, prayerAlertConfigs ->
        BaseState(
            preferences = prefs,
            todayDateIso = todayDate.toIsoString(),
            wirdItems = wirdItems,
            adhkarItems = adhkarItems,
            prayerAlertConfigs = prayerAlertConfigs,
        )
    }

    private val tasbeehStateFlow = combine(
        localRepository.tasbeehItems,
        todayTasbeehTotalFlow,
        localRepository.tasbeehRecentLogs,
        _lastAddedTasbeehId,
    ) { items, todayTotal, logs, lastAddedId ->
        TasbeehState(
            items = items,
            todayTotal = todayTotal,
            recentLogs = logs,
            lastAddedId = lastAddedId,
        )
    }

    private val quranStateFlow = combine(
        _mushafDocument,
        _mushafLoadError,
        _quranSearchIndex,
        quranRepository.bookmarks,
        _quranActionFeedback,
    ) { mushaf, loadError, searchIndex, bookmarks, feedback ->
        QuranState(
            mushaf = mushaf,
            loadError = loadError,
            searchIndex = searchIndex,
            bookmarks = bookmarks,
            actionFeedback = feedback,
        )
    }

    private val reflectionStateFlow = activeTodayDateFlow.flatMapLatest { today ->
        val todayIso = today.toIsoString()
        combine(
            selfReflectionRepository.observeReflectionForDate(todayIso),
            selfReflectionRepository.allReflections,
            selfReflectionRepository.observeWeeklySummary(today),
            _reflectionFeedback,
        ) { todayEntry, allEntries, weeklySummary, feedback ->
            ReflectionState(
                todayReflection = todayEntry,
                allReflections = allEntries,
                weeklySummary = weeklySummary,
                feedback = feedback,
            )
        }
    }

    private val growthAndWorshipFlow = combine(
        reflectionStateFlow,
        todayAthkarAndWirdFlow,
    ) { reflection, athkarWird ->
        reflection to athkarWird
    }

    private val adhanAudioUiFlow = combine(
        adhanAudioManager?.previewState ?: MutableStateFlow<AdhanPreviewState>(AdhanPreviewState.Idle),
        adhanAudioManager?.recordingState ?: MutableStateFlow<AdhanVoiceRecordingState>(AdhanVoiceRecordingState.Idle),
        _adhanFeedback,
        salawatAudioPlayer?.previewState ?: MutableStateFlow<SalawatPreviewState>(SalawatPreviewState.Idle),
        _salawatFeedback,
    ) { preview, recording, feedback, salawatPreview, salawatFeedback ->
        AdhanAudioUiState(
            previewState = preview,
            recordingState = recording,
            feedback = feedback,
            salawatPreviewState = salawatPreview,
            salawatFeedback = salawatFeedback,
        )
    }

    val uiState: StateFlow<NoorUiState> = combine(
        baseDataFlow,
        activeTodayTomorrowFlow,
        combine(_locationSyncState, _isRecalculatingPrayerTimes) { loc, recalc -> loc to recalc },
        tasbeehStateFlow,
        combine(quranStateFlow, growthAndWorshipFlow, adhanAudioUiFlow) { quran, growth, adhanAudio ->
            Triple(quran, growth, adhanAudio)
        },
    ) { base, todayTomorrow, (locationState, isRecalculating), tasbeeh, (quran, growth, adhanAudio) ->
        val (reflection, athkarWird) = growth
        NoorUiState.Ready(
            preferences = base.preferences,
            todayDateIso = base.todayDateIso,
            wirdItems = base.wirdItems,
            todayWirdLogs = athkarWird.wirdLogs,
            wirdStreakCount = athkarWird.wirdStreakCount,
            todayWirdCompletionPercent = athkarWird.wirdCompletionPercent,
            adhkarItems = base.adhkarItems,
            todayAthkarProgress = athkarWird.athkarProgress,
            hisnDocument = athkarWird.hisnDocument,
            hisnLoadError = athkarWird.hisnLoadError,
            hisnFavoriteIds = athkarWird.hisnFavoriteIds,
            dailyMorningEveningWird = athkarWird.dailyMorningEveningWird,
            prayerAlertConfigs = base.prayerAlertConfigs,
            todayPrayerTime = todayTomorrow.first,
            tomorrowPrayerTime = todayTomorrow.second,
            locationSyncState = locationState,
            tasbeehItems = tasbeeh.items,
            tasbeehTodayTotal = tasbeeh.todayTotal,
            tasbeehRecentLogs = tasbeeh.recentLogs,
            lastAddedTasbeehId = tasbeeh.lastAddedId,
            mushafDocument = quran.mushaf,
            mushafLoadError = quran.loadError,
            quranSearchIndex = quran.searchIndex,
            quranBookmarks = quran.bookmarks,
            quranActionFeedback = quran.actionFeedback,
            todayReflection = reflection.todayReflection,
            allReflections = reflection.allReflections,
            weeklyReflectionSummary = reflection.weeklySummary,
            reflectionFeedback = reflection.feedback,
            adhanPreviewState = adhanAudio.previewState,
            adhanRecordingState = adhanAudio.recordingState,
            adhanFeedback = adhanAudio.feedback,
            salawatPreviewState = adhanAudio.salawatPreviewState,
            salawatFeedback = adhanAudio.salawatFeedback,
            isRecalculatingPrayerTimes = isRecalculating,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NoorUiState.Loading,
    )

    private data class AdhanAudioUiState(
        val previewState: AdhanPreviewState,
        val recordingState: AdhanVoiceRecordingState,
        val feedback: String?,
        val salawatPreviewState: SalawatPreviewState,
        val salawatFeedback: String?,
    )

    private data class BaseState(
        val preferences: UserPreferences,
        val todayDateIso: String,
        val wirdItems: List<DailyWird>,
        val adhkarItems: List<Athkar>,
        val prayerAlertConfigs: List<PrayerAlertConfigEntity>,
    )

    private data class AthkarWirdState(
        val athkarProgress: List<AthkarProgressEntity>,
        val hisnDocument: HisnAlMuslimDocument?,
        val hisnLoadError: String?,
        val hisnFavoriteIds: Set<String>,
        val dailyMorningEveningWird: DailyMorningEveningWirdSummary,
        val wirdLogs: List<WirdDailyLogEntity>,
        val wirdStreakCount: Int,
        val wirdCompletionPercent: Int,
    )

    private data class TasbeehState(
        val items: List<TasbeehItemEntity>,
        val todayTotal: Int,
        val recentLogs: List<TasbeehLogEntity>,
        val lastAddedId: Long?,
    )

    private data class QuranState(
        val mushaf: MushafDocument?,
        val loadError: String?,
        val searchIndex: QuranSearchIndex?,
        val bookmarks: List<QuranBookmarkEntity>,
        val actionFeedback: String?,
    )

    private data class ReflectionState(
        val todayReflection: SelfReflectionEntity?,
        val allReflections: List<SelfReflectionEntity>,
        val weeklySummary: WeeklyReflectionSummary,
        val feedback: String?,
    )

    private fun postReflectionFeedback(message: String) {
        reflectionFeedbackJob?.cancel()
        _reflectionFeedback.value = message
        reflectionFeedbackJob = viewModelScope.launch {
            delay(3_500L)
            _reflectionFeedback.value = null
        }
    }

    private fun postLocationFeedback(
        messageAr: String,
        isError: Boolean,
        action: LocationFeedbackAction = LocationFeedbackAction.NONE,
    ) {
        locationFeedbackJob?.cancel()
        _locationSyncState.value = LocationSyncState.Feedback(
            messageAr = messageAr,
            isError = isError,
            action = action,
        )
        if (!isError) {
            locationFeedbackJob = viewModelScope.launch {
                delay(4_500L)
                if (_locationSyncState.value is LocationSyncState.Feedback) {
                    _locationSyncState.value = LocationSyncState.Idle
                }
            }
        }
    }

    fun clearLocationFeedback() {
        locationFeedbackJob?.cancel()
        _locationSyncState.value = LocationSyncState.Idle
    }

    fun clearReflectionFeedback() {
        reflectionFeedbackJob?.cancel()
        _reflectionFeedback.value = null
    }

    fun completeOnboarding(
        city: CityInfo,
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        viewModelScope.launch {
            preferencesRepository.completeOnboarding(
                city = city,
                method = method,
                madhab = madhab,
            )
            _locationSyncState.value = LocationSyncState.Idle
        }
    }

    fun completeOnboardingKeepingGps(
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        viewModelScope.launch {
            preferencesRepository.completeOnboardingKeepingGps(
                method = method,
                madhab = madhab,
            )
            _locationSyncState.value = LocationSyncState.Idle
        }
    }

    fun updateCityAndMethod(
        city: CityInfo,
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepository.updateCityAndMethod(
                city = city,
                method = method,
                madhab = madhab,
            )
            rescheduleUpcomingPrayerAlarms()
            postLocationFeedback(
                messageAr = "تم تحديث مواقيت ${city.formattedPlaceNameAr} وحفظها محليًا.",
                isError = false,
            )
        }
    }

    fun updateCalculationPreferencesKeepingGps(
        method: CalculationMethod,
        madhab: AsrMadhab,
    ) {
        viewModelScope.launch {
            preferencesRepository.updateCalculationPreferencesOnly(
                method = method,
                madhab = madhab,
            )
            val currentPrefs = preferencesRepository.preferencesFlow.first()
            postLocationFeedback(
                messageAr = "تم حفظ إعدادات الحساب لموقعك (${currentPrefs.cityNameAr}) محليًا.",
                isError = false,
            )
        }
    }

    fun refreshPrayerTimesFromGps() {
        viewModelScope.launch {
            locationFeedbackJob?.cancel()
            _locationSyncState.value = LocationSyncState.Locating
            val previousPrefs = preferencesRepository.preferencesFlow.first()
            when (val result = locationProvider.getCurrentLocation()) {
                is LocationResult.Success -> {
                    preferencesRepository.updateGpsLocation(
                        location = result.location,
                        updateMethodToRecommended = true,
                    )
                    // Avoid double recalculation: the preferences observer recalculates automatically
                    // whenever any PrayerCalcKey field changes; only recalculate manually if identical.
                    val keyUnchanged = previousPrefs.cityId == result.location.cityId &&
                        previousPrefs.latitude == result.location.latitude &&
                        previousPrefs.longitude == result.location.longitude &&
                        previousPrefs.altitudeMeters == result.location.altitudeMeters &&
                        previousPrefs.timeZoneId == result.location.timeZoneId &&
                        previousPrefs.calculationMethod == result.location.recommendedMethod
                    if (keyUnchanged) {
                        prayerRepository.recalculateActiveSchedule(daysAhead = 30)
                    }
                    postLocationFeedback(
                        messageAr = "تم تحديد موقعك (${result.location.cityNameAr}) وحساب مواقيت الصلاة والقبلة محليًا.",
                        isError = false,
                    )
                }

                LocationResult.PermissionMissing -> {
                    postLocationFeedback(
                        messageAr = "لم يتم منح إذن الموقع. يُستخدم الموقع فقط لحساب مواقيت الصلاة والقبلة، ويمكنك اختيار مدينتك يدويًا بسهولة.",
                        isError = true,
                        action = LocationFeedbackAction.OPEN_APP_SETTINGS,
                    )
                }

                LocationResult.GpsDisabled -> {
                    postLocationFeedback(
                        messageAr = "خدمة الموقع (GPS) مغلقة حاليًا. يُرجى تفعيل الموقع من إعدادات الجهاز لتحديد موقعك بدقة حتى دون إنترنت.",
                        isError = true,
                        action = LocationFeedbackAction.OPEN_LOCATION_SETTINGS,
                    )
                }

                is LocationResult.Unavailable -> {
                    postLocationFeedback(
                        messageAr = result.messageAr,
                        isError = true,
                        action = LocationFeedbackAction.NONE,
                    )
                }
            }
        }
    }

    fun onLocationPermissionDenied() {
        postLocationFeedback(
            messageAr = "لم يتم منح إذن الموقع. يُستخدم الموقع فقط لحساب مواقيت الصلاة والقبلة، ويمكنك اختيار مدينتك يدويًا بسهولة.",
            isError = true,
            action = LocationFeedbackAction.OPEN_APP_SETTINGS,
        )
    }

    fun recalculateTodayPrayerTimes() {
        viewModelScope.launch(Dispatchers.IO) {
            _isRecalculatingPrayerTimes.value = true
            try {
                prayerRepository.recalculateActiveSchedule(daysAhead = 30)
                rescheduleUpcomingPrayerAlarms()
            } finally {
                _isRecalculatingPrayerTimes.value = false
            }
        }
    }

    // --- Prayer Alerts & Timing Settings ---
    fun setPrayerAlertEnabled(prayerKey: String, enabled: Boolean) {
        viewModelScope.launch {
            prayerRepository.setPrayerAlertEnabled(prayerKey, enabled)
        }
    }

    fun setPrayerMinuteAdjustments(adjustments: PrayerMinuteAdjustments) {
        viewModelScope.launch {
            preferencesRepository.setPrayerMinuteAdjustments(adjustments)
        }
    }

    fun setHijriOffsetDays(offsetDays: Int) {
        viewModelScope.launch {
            preferencesRepository.setHijriOffsetDays(offsetDays)
        }
    }

    fun setFastingReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFastingReminderEnabled(enabled)
        }
    }

    fun setFastingReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            preferencesRepository.setFastingReminderTime(hour, minute)
        }
    }

    fun setApplyElevationDip(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setApplyElevationDip(enabled)
        }
    }

    // --- Interactive Hisn Al-Muslim Adhkar & Daily Wird ---
    fun saveHisnDhikrProgress(dhikr: HisnDhikr, newCompletedCount: Int) {
        viewModelScope.launch {
            val tzId = preferencesRepository.preferencesFlow.first().timeZoneId
            val todayIso = CalendarDate.todayIn(tzId).toIsoString()
            hisnAlMuslimRepository.saveDhikrProgress(
                dateIso = todayIso,
                dhikr = dhikr,
                completedCount = newCompletedCount,
            )
        }
    }

    fun toggleHisnDhikrFavorite(dhikr: HisnDhikr, categoryNameAr: String, isFavorite: Boolean) {
        viewModelScope.launch {
            hisnAlMuslimRepository.toggleFavorite(
                dhikr = dhikr,
                categoryNameAr = categoryNameAr,
                isFavorite = isFavorite,
            )
        }
    }

    fun resetHisnCategory(categoryKey: String) {
        viewModelScope.launch {
            val tzId = preferencesRepository.preferencesFlow.first().timeZoneId
            val todayIso = CalendarDate.todayIn(tzId).toIsoString()
            hisnAlMuslimRepository.resetCategoryProgress(todayIso, categoryKey)
        }
    }

    fun updateWirdProgress(wirdItemId: Long, newCompletedCount: Int) {
        viewModelScope.launch {
            val tzId = preferencesRepository.preferencesFlow.first().timeZoneId
            val todayIso = CalendarDate.todayIn(tzId).toIsoString()
            runCatching {
                localRepository.recordWirdProgress(
                    dateIso = todayIso,
                    wirdItemId = wirdItemId,
                    newCompletedCount = newCompletedCount,
                )
            }
        }
    }

    fun addDailyWird(titleAr: String, sourceNote: String, targetCount: Int) {
        viewModelScope.launch {
            val tzId = preferencesRepository.preferencesFlow.first().timeZoneId
            val todayIso = CalendarDate.todayIn(tzId).toIsoString()
            val id = localRepository.addDailyWird(titleAr, sourceNote, targetCount)
            runCatching {
                localRepository.recordWirdProgress(todayIso, id, 0)
            }
        }
    }

    fun deleteDailyWird(itemId: Long) {
        viewModelScope.launch {
            val tzId = preferencesRepository.preferencesFlow.first().timeZoneId
            val todayIso = CalendarDate.todayIn(tzId).toIsoString()
            localRepository.deleteDailyWird(itemId, recalculateDateIso = todayIso)
        }
    }

    // --- Tasbih Actions ---
    fun incrementTasbeeh(item: TasbeehItemEntity) {
        incrementTasbeehWithResult(item) {}
    }

    fun incrementTasbeehWithResult(item: TasbeehItemEntity, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val tzId = preferencesRepository.preferencesFlow.first().timeZoneId
            val todayIso = CalendarDate.todayIn(tzId).toIsoString()
            val reachedMilestone = localRepository.incrementTasbeeh(item = item, dateIso = todayIso)
            onResult(reachedMilestone)
        }
    }

    fun resetTasbeeh(item: TasbeehItemEntity) {
        viewModelScope.launch {
            localRepository.resetTasbeehCurrentCount(item)
        }
    }

    fun updateTasbeehTarget(item: TasbeehItemEntity, newTarget: Int) {
        viewModelScope.launch {
            localRepository.updateTasbeehTarget(item, newTarget)
        }
    }

    fun addCustomTasbeeh(phraseAr: String, targetCount: Int) {
        viewModelScope.launch {
            val newId = localRepository.addCustomTasbeeh(phraseAr, targetCount)
            _lastAddedTasbeehId.value = newId
        }
    }

    fun deleteCustomTasbeeh(itemId: Long) {
        viewModelScope.launch {
            localRepository.deleteTasbeeh(itemId)
        }
    }

    fun clearLastAddedTasbeehId() {
        _lastAddedTasbeehId.value = null
    }

    fun setHapticEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticEnabled(enabled)
        }
    }

    // --- 604-Page Offline Mushaf Reader, Bookmarks & Daily Wird ---
    fun setLastQuranPage(page: Int) {
        viewModelScope.launch {
            preferencesRepository.setLastQuranPage(page)
        }
    }

    fun toggleAyahBookmark(
        surah: MushafSurah,
        ayah: MushafAyah,
        pageNumber: Int,
        juzNumber: Int,
    ) {
        viewModelScope.launch {
            val bookmarked = quranRepository.toggleAyahBookmark(
                surah = surah,
                ayah = ayah,
                pageNumber = pageNumber,
                juzNumber = juzNumber,
            )
            val ayahIndic = MushafFormatting.toArabicIndicDigits(ayah.ayah)
            _quranActionFeedback.value = if (bookmarked) {
                "تم حفظ سورة ${surah.nameAr} آية $ayahIndic في العلامات المرجعية."
            } else {
                "تمت إزالة العلامة المرجعية لآية $ayahIndic."
            }
        }
    }

    fun addAyahToDailyWird(
        surah: MushafSurah,
        ayah: MushafAyah,
        pageNumber: Int,
        juzNumber: Int,
    ) {
        viewModelScope.launch {
            quranRepository.bookmarkAyahForDailyWird(
                surah = surah,
                ayah = ayah,
                pageNumber = pageNumber,
                juzNumber = juzNumber,
                targetCount = 1,
            )
            val ayahIndic = MushafFormatting.toArabicIndicDigits(ayah.ayah)
            _quranActionFeedback.value =
                "تم حفظ سورة ${surah.nameAr} آية $ayahIndic وإضافتها إلى وردي اليومي."
        }
    }

    fun removeQuranBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            quranRepository.removeBookmark(bookmarkId)
        }
    }

    fun clearQuranFeedback() {
        _quranActionFeedback.value = null
    }

    fun setQuranFontSizeSp(fontSizeSp: Float) {
        viewModelScope.launch {
            preferencesRepository.setQuranFontSizeSp(fontSizeSp)
        }
    }

    fun toggleNightMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMushafNightMode(enabled)
        }
    }

    // --- Feature 2: وقفة مع النفس (Self-Reflection) ---
    fun setShowWeeklyReflectionSummary(show: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowWeeklyReflectionSummary(show)
        }
    }

    fun saveTodayReflection(
        question: ReflectionQuestion,
        noteText: String,
        focusArea: ReflectionFocusArea?,
        nextWeekGoal: String,
        dateIso: String? = null,
    ) {
        viewModelScope.launch {
            val targetDateIso = dateIso?.takeIf { CalendarDate.tryParseIso(it) != null }
                ?: CalendarDate.todayIn(preferencesRepository.preferencesFlow.first().timeZoneId).toIsoString()
            selfReflectionRepository.saveOrUpdateForDate(
                dateIso = targetDateIso,
                questionId = question.id,
                questionTextAr = question.textAr,
                noteText = noteText,
                focusArea = focusArea,
                nextWeekGoal = nextWeekGoal,
            )
            postReflectionFeedback("تم حفظ وقفتك اليومية محليًا على جهازك بخصوصية تامة.")
        }
    }

    fun updateHistoricalReflection(
        reflectionId: Long,
        noteText: String,
        focusArea: ReflectionFocusArea?,
        nextWeekGoal: String,
    ) {
        viewModelScope.launch {
            selfReflectionRepository.updateExisting(
                reflectionId = reflectionId,
                noteText = noteText,
                focusArea = focusArea,
                nextWeekGoal = nextWeekGoal,
            )
            postReflectionFeedback("تم تحديث الملاحظة وحفظها محليًا.")
        }
    }

    fun deleteReflection(reflectionId: Long) {
        viewModelScope.launch {
            selfReflectionRepository.deleteReflection(reflectionId)
            postReflectionFeedback("تم حذف الملاحظة من جهازك.")
        }
    }

    // --- Theme & Meeting Mode ---
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setAppFontSize(size: com.example.domain.model.AppFontSize) {
        viewModelScope.launch {
            preferencesRepository.setAppFontSize(size)
        }
    }

    fun setMeetingModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMeetingModeEnabled(enabled)
        }
    }

    fun setMeetingModeBehavior(behavior: MeetingModeBehavior) {
        viewModelScope.launch {
            preferencesRepository.setMeetingModeBehavior(behavior)
        }
    }

    // --- Adhan Sound Selection, Preview & Custom Recording ---
    private fun postAdhanFeedback(messageAr: String) {
        adhanFeedbackJob?.cancel()
        _adhanFeedback.value = messageAr
        adhanFeedbackJob = viewModelScope.launch {
            delay(4_000L)
            _adhanFeedback.value = null
        }
    }

    fun clearAdhanFeedback() {
        adhanFeedbackJob?.cancel()
        _adhanFeedback.value = null
    }

    fun reportAdhanMessage(messageAr: String) {
        postAdhanFeedback(messageAr)
    }

    fun setGlobalAdhanSound(soundId: String) {
        viewModelScope.launch {
            preferencesRepository.setGlobalAdhanSound(soundId)
            val updatedPrefs = preferencesRepository.preferencesFlow.first()
            postAdhanFeedback("تم تعيين «${updatedPrefs.adhanSoundPreferences.globalDisplayNameAr()}» صوتًا عامًا لجميع الصلوات.")
        }
    }

    fun setPrayerAdhanSound(prayerType: PrayerType, soundId: String?) {
        viewModelScope.launch {
            preferencesRepository.setPrayerAdhanSound(prayerType, soundId)
            val updatedPrefs = preferencesRepository.preferencesFlow.first()
            val message = if (soundId.isNullOrBlank()) {
                "تمت إعادة صلاة ${prayerType.displayNameAr} إلى الاختيار العام."
            } else {
                "تم تعيين «${updatedPrefs.adhanSoundPreferences.displayNameArFor(prayerType)}» لصلاة ${prayerType.displayNameAr}."
            }
            postAdhanFeedback(message)
        }
    }

    fun toggleAdhanPreview(soundId: String, useFajrVariant: Boolean) {
        viewModelScope.launch {
            salawatAudioPlayer?.stopPreview()
            val adhanPrefs = preferencesRepository.preferencesFlow.first().adhanSoundPreferences
            val error = adhanAudioManager?.togglePreview(
                soundId = soundId,
                useFajrVariant = useFajrVariant,
                customRecordings = adhanPrefs.customRecordings,
                downloadedMuezzins = adhanPrefs.downloadedMuezzins,
            )
            if (!error.isNullOrBlank()) {
                postAdhanFeedback(error)
            }
        }
    }

    fun stopAdhanPreview() {
        adhanAudioManager?.stopPreview()
    }

    fun toggleDraftRecordingPreview() {
        val state = adhanAudioManager?.recordingState?.value as? AdhanVoiceRecordingState.ReadyToSave
            ?: return
        val error = adhanAudioManager.togglePreviewFile(state.recordedFile)
        if (!error.isNullOrBlank()) {
            postAdhanFeedback(error)
        }
    }

    fun startAdhanVoiceRecording() {
        val error = adhanAudioManager?.startRecording()
        if (!error.isNullOrBlank()) {
            postAdhanFeedback(error)
        }
    }

    fun stopAdhanVoiceRecording() {
        val error = adhanAudioManager?.stopRecording()
        if (!error.isNullOrBlank()) {
            postAdhanFeedback(error)
        }
    }

    fun discardAdhanVoiceRecording() {
        adhanAudioManager?.discardRecording()
    }

    fun saveRecordedAdhan(
        displayNameAr: String,
        assignToPrayer: PrayerType? = null,
    ) {
        viewModelScope.launch {
            val storage = customAdhanStorage ?: return@launch
            adhanAudioManager?.stopPreview()
            val ready = adhanAudioManager?.consumeReadyRecording() ?: run {
                postAdhanFeedback("لا يوجد تسجيل جاهز للحفظ حاليًا.")
                return@launch
            }
            when (val result = storage.finalizeRecordedFile(
                recordedFile = ready.recordedFile,
                displayNameAr = displayNameAr,
                fallbackDurationMs = ready.durationMs,
            )) {
                is CustomAdhanImportResult.Success -> {
                    preferencesRepository.addCustomAdhanRecording(result.recording)
                    if (assignToPrayer != null) {
                        preferencesRepository.setPrayerAdhanSound(assignToPrayer, result.recording.id)
                    } else {
                        preferencesRepository.setGlobalAdhanSound(result.recording.id)
                    }
                    postAdhanFeedback("تم حفظ التسجيل المخصص «${result.recording.displayNameAr}» وتفعيله بنجاح.")
                }

                is CustomAdhanImportResult.Error -> {
                    postAdhanFeedback(result.messageAr)
                }
            }
        }
    }

    fun importCustomAdhanFile(
        uri: Uri,
        displayNameAr: String,
        assignToPrayer: PrayerType? = null,
    ) {
        viewModelScope.launch {
            val storage = customAdhanStorage ?: return@launch
            when (val result = storage.importFromUri(uri = uri, displayNameAr = displayNameAr)) {
                is CustomAdhanImportResult.Success -> {
                    preferencesRepository.addCustomAdhanRecording(result.recording)
                    if (assignToPrayer != null) {
                        preferencesRepository.setPrayerAdhanSound(assignToPrayer, result.recording.id)
                    } else {
                        preferencesRepository.setGlobalAdhanSound(result.recording.id)
                    }
                    postAdhanFeedback("تم حفظ الصوت المخصص «${result.recording.displayNameAr}» وتفعيله بنجاح.")
                }

                is CustomAdhanImportResult.Error -> {
                    postAdhanFeedback(result.messageAr)
                }
            }
        }
    }

    fun deleteCustomAdhanRecording(recordingId: String) {
        viewModelScope.launch {
            val currentPlaying = adhanAudioManager?.previewState?.value
            if (currentPlaying is AdhanPreviewState.Playing && currentPlaying.soundId == recordingId) {
                adhanAudioManager.stopPreview()
            }
            val removed = preferencesRepository.removeCustomAdhanRecording(recordingId)
            if (removed != null) {
                customAdhanStorage?.deleteAudioFile(removed.fileName)
                postAdhanFeedback("تم حذف التسجيل المخصص «${removed.displayNameAr}».")
            }
        }
    }

    fun scheduleTestAdhanInOneMinute() {
        val scheduler = prayerAlertScheduler ?: return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val scheduledAt = scheduler.scheduleTestAdhanInOneMinute(prefs)
            if (scheduledAt != null) {
                postAdhanFeedback(
                    "تم حجز تجربة الأذان بعد ٦٠ ثانية. يمكنك إغلاق التطبيق أو قفل الشاشة الآن للتأكد من انطلاق الأذان تلقائيًا.",
                )
            } else {
                postAdhanFeedback("تعذر جدولة تجربة الأذان على هذا الجهاز.")
            }
        }
    }

    fun setNextPrayerNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNextPrayerNotificationEnabled(enabled)
            postAdhanFeedback(
                if (enabled) {
                    "تم تفعيل إشعار الصلاة القادمة الدائم في شريط الإشعارات."
                } else {
                    "تم إيقاف إشعار الصلاة القادمة الدائم."
                },
            )
        }
    }

    fun setGoodDeedsReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setGoodDeedsReminderEnabled(enabled)
        }
    }

    fun setSunriseAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSunriseAlertEnabled(enabled)
        }
    }

    fun setIqamahMinutesForPrayer(prayerType: PrayerType, minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setIqamahMinutesForPrayer(prayerType, minutes)
        }
    }

    private fun millisUntilNextMidnight(timeZoneId: String): Long {
        val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
        val now = Calendar.getInstance(tz)
        val nextMidnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
    }

    // --- Salawat on the Prophet Reminder (ذكر الصلاة على النبي) ---
    private fun postSalawatFeedback(messageAr: String) {
        salawatFeedbackJob?.cancel()
        _salawatFeedback.value = messageAr
        salawatFeedbackJob = viewModelScope.launch {
            delay(4_000L)
            _salawatFeedback.value = null
        }
    }

    fun clearSalawatFeedback() {
        salawatFeedbackJob?.cancel()
        _salawatFeedback.value = null
    }

    fun setSalawatEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSalawatEnabled(enabled)
            postSalawatFeedback(
                if (enabled) "تم تفعيل ذكر الصلاة على النبي ﷺ." else "تم إيقاف ذكر الصلاة على النبي.",
            )
        }
    }

    fun setSalawatSoundId(soundId: String) {
        viewModelScope.launch {
            preferencesRepository.setSalawatSoundId(soundId)
        }
    }

    fun setSalawatIntervalSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setSalawatIntervalSeconds(seconds)
            val label = com.example.domain.salawat.SalawatReminderPreferences.formatIntervalAr(seconds)
            postSalawatFeedback("تم ضبط الفاصل الزمني على كل $label.")
        }
    }

    fun setSalawatStartMinuteOfDay(minuteOfDay: Int) {
        viewModelScope.launch {
            preferencesRepository.setSalawatStartMinuteOfDay(minuteOfDay)
        }
    }

    fun setSalawatEndMinuteOfDay(minuteOfDay: Int) {
        viewModelScope.launch {
            preferencesRepository.setSalawatEndMinuteOfDay(minuteOfDay)
        }
    }

    fun setSalawatEndAtFajr(endAtFajr: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSalawatEndAtFajr(endAtFajr)
        }
    }

    fun toggleSalawatPreview(soundId: String) {
        adhanAudioManager?.stopPreview()
        val error = salawatAudioPlayer?.togglePreview(soundId)
        if (!error.isNullOrBlank()) {
            postSalawatFeedback(error)
        }
    }

    fun stopSalawatPreview() {
        salawatAudioPlayer?.stopPreview()
    }

    companion object {
        fun factory(
            preferencesRepository: UserPreferencesRepository,
            prayerRepository: PrayerRepository,
            localRepository: NoorLocalRepository,
            quranRepository: QuranRepository,
            hisnAlMuslimRepository: HisnAlMuslimRepository,
            selfReflectionRepository: SelfReflectionRepository,
            locationProvider: LocationProvider,
            prayerAlertScheduler: PrayerAlertScheduler? = null,
            fastingReminderScheduler: FastingReminderScheduler? = null,
            adhanAudioManager: AdhanAudioManager? = null,
            customAdhanStorage: CustomAdhanStorage? = null,
            salawatAudioPlayer: SalawatAudioPlayer? = null,
            salawatReminderScheduler: SalawatReminderScheduler? = null,
            nextPrayerSyncHandler: ((Boolean, UserPreferences, PrayerTime?, PrayerTime?) -> Unit)? = null,
            goodDeedsReminderScheduler: com.example.notifications.GoodDeedsReminderScheduler? = null,
            sunriseReminderScheduler: com.example.notifications.SunriseReminderScheduler? = null,
            iqamahAlertScheduler: com.example.notifications.IqamahAlertScheduler? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NoorViewModel(
                    preferencesRepository = preferencesRepository,
                    prayerRepository = prayerRepository,
                    localRepository = localRepository,
                    quranRepository = quranRepository,
                    hisnAlMuslimRepository = hisnAlMuslimRepository,
                    selfReflectionRepository = selfReflectionRepository,
                    locationProvider = locationProvider,
                    prayerAlertScheduler = prayerAlertScheduler,
                    fastingReminderScheduler = fastingReminderScheduler,
                    adhanAudioManager = adhanAudioManager,
                    customAdhanStorage = customAdhanStorage,
                    salawatAudioPlayer = salawatAudioPlayer,
                    salawatReminderScheduler = salawatReminderScheduler,
                    nextPrayerSyncHandler = nextPrayerSyncHandler,
                    goodDeedsReminderScheduler = goodDeedsReminderScheduler,
                    sunriseReminderScheduler = sunriseReminderScheduler,
                    iqamahAlertScheduler = iqamahAlertScheduler,
                ) as T
            }
        }
    }
}
