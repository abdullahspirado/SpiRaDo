package com.example.di

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.audio.AdhanAudioManager
import com.example.audio.SalawatAudioPlayer
import com.example.data.adhan.CustomAdhanStorage
import com.example.data.audio.AudioDownloadsManager
import com.example.data.local.AppDatabase
import com.example.data.local.dao.AthkarDao
import com.example.data.local.dao.DailyWirdDao
import com.example.data.local.dao.FavoriteDao
import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.dao.QuranBookmarkDao
import com.example.data.local.dao.SelfReflectionDao
import com.example.data.local.dao.TasbeehDao
import com.example.data.local.dao.VideoCacheDao
import com.example.data.location.FusedDeviceLocationProvider
import com.example.data.location.LocationProvider
import com.example.data.preferences.GoodDeedsStore
import com.example.data.preferences.SmartTasbeehStore
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DefaultPrayerRepository
import com.example.data.repository.HisnAlMuslimRepository
import com.example.data.repository.NoorLocalRepository
import com.example.data.repository.PrayerRepository
import com.example.data.repository.QuranRepository
import com.example.data.repository.RecitersRepository
import com.example.data.repository.RuqyahRepository
import com.example.data.repository.SelfReflectionRepository
import com.example.data.repository.StoriesRepository
import com.example.data.repository.TafsirRepository
import com.example.domain.prayer.PrayerCalculatorService
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.notifications.FastingReminderScheduler
import com.example.notifications.GoodDeedsReminderScheduler
import com.example.notifications.PrayerAlertScheduler
import com.example.notifications.IqamahAlertScheduler
import com.example.notifications.SalawatReminderScheduler
import com.example.notifications.SunriseReminderScheduler
import com.example.smarttasbeeh.SmartTasbeehController

/**
 * Application-scoped Dependency Injection contract.
 * Enables clean Constructor Injection in production and test doubles in unit/Robolectric tests.
 */
interface AppContainer {
    val appDatabase: AppDatabase
    val prayerTimeDao: PrayerTimeDao
    val athkarDao: AthkarDao
    val dailyWirdDao: DailyWirdDao
    val tasbeehDao: TasbeehDao
    val favoriteDao: FavoriteDao
    val quranBookmarkDao: QuranBookmarkDao
    val videoCacheDao: VideoCacheDao
    val selfReflectionDao: SelfReflectionDao
    val preferencesRepository: UserPreferencesRepository
    val prayerTimeCalculator: PrayerTimeCalculator
    val prayerCalculatorService: PrayerCalculatorService
    val locationProvider: LocationProvider
    val prayerRepository: PrayerRepository
    val quranRepository: QuranRepository
    val tafsirRepository: TafsirRepository
    val recitersRepository: RecitersRepository
    val ruqyahRepository: RuqyahRepository
    val storiesRepository: StoriesRepository
    val hisnAlMuslimRepository: HisnAlMuslimRepository
    val localRepository: NoorLocalRepository
    val selfReflectionRepository: SelfReflectionRepository
    val prayerAlertScheduler: PrayerAlertScheduler
    val fastingReminderScheduler: FastingReminderScheduler
    val goodDeedsStore: GoodDeedsStore
    val goodDeedsReminderScheduler: GoodDeedsReminderScheduler
    val smartTasbeehStore: SmartTasbeehStore
    val smartTasbeehController: SmartTasbeehController
    val customAdhanStorage: CustomAdhanStorage
    val adhanAudioManager: AdhanAudioManager
    val salawatAudioPlayer: SalawatAudioPlayer
    val salawatReminderScheduler: SalawatReminderScheduler
    val sunriseReminderScheduler: SunriseReminderScheduler
    val iqamahAlertScheduler: IqamahAlertScheduler
    val audioDownloadsManager: AudioDownloadsManager
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val appDatabase: AppDatabase by lazy {
        DatabaseModule.provideAppDatabase(appContext)
    }

    override val prayerTimeDao: PrayerTimeDao by lazy {
        DatabaseModule.providePrayerTimeDao(appDatabase)
    }

    override val athkarDao: AthkarDao by lazy {
        DatabaseModule.provideAthkarDao(appDatabase)
    }

    override val dailyWirdDao: DailyWirdDao by lazy {
        DatabaseModule.provideDailyWirdDao(appDatabase)
    }

    override val tasbeehDao: TasbeehDao by lazy {
        DatabaseModule.provideTasbeehDao(appDatabase)
    }

    override val favoriteDao: FavoriteDao by lazy {
        DatabaseModule.provideFavoriteDao(appDatabase)
    }

    override val quranBookmarkDao: QuranBookmarkDao by lazy {
        DatabaseModule.provideQuranBookmarkDao(appDatabase)
    }

    override val videoCacheDao: VideoCacheDao by lazy {
        DatabaseModule.provideVideoCacheDao(appDatabase)
    }

    override val selfReflectionDao: SelfReflectionDao by lazy {
        DatabaseModule.provideSelfReflectionDao(appDatabase)
    }

    override val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    override val prayerTimeCalculator: PrayerTimeCalculator by lazy {
        PrayerTimeCalculator()
    }

    override val prayerCalculatorService: PrayerCalculatorService by lazy {
        PrayerCalculatorService(
            prayerTimeDao = prayerTimeDao,
            calculator = prayerTimeCalculator,
        )
    }

    override val locationProvider: LocationProvider by lazy {
        FusedDeviceLocationProvider(appContext)
    }

    override val prayerRepository: PrayerRepository by lazy {
        DefaultPrayerRepository(
            prayerTimeDao = prayerTimeDao,
            preferencesRepository = preferencesRepository,
            calculator = prayerTimeCalculator,
            calculatorService = prayerCalculatorService,
        )
    }

    override val quranRepository: QuranRepository by lazy {
        QuranRepository(
            context = appContext,
            bookmarkDao = quranBookmarkDao,
            dailyWirdDao = dailyWirdDao,
        )
    }

    override val tafsirRepository: TafsirRepository by lazy {
        TafsirRepository(context = appContext)
    }

    override val recitersRepository: RecitersRepository by lazy {
        RecitersRepository(context = appContext)
    }

    override val ruqyahRepository: RuqyahRepository by lazy {
        RuqyahRepository(
            context = appContext,
            quranRepository = quranRepository,
            audioDownloadsManager = audioDownloadsManager,
        )
    }

    override val storiesRepository: StoriesRepository by lazy {
        StoriesRepository(context = appContext)
    }

    override val hisnAlMuslimRepository: HisnAlMuslimRepository by lazy {
        HisnAlMuslimRepository(
            context = appContext,
            athkarDao = athkarDao,
            favoriteDao = favoriteDao,
        )
    }

    override val localRepository: NoorLocalRepository by lazy {
        NoorLocalRepository(
            database = appDatabase,
            prayerTimeDao = prayerTimeDao,
            athkarDao = athkarDao,
            dailyWirdDao = dailyWirdDao,
            tasbeehDao = tasbeehDao,
        )
    }

    override val selfReflectionRepository: SelfReflectionRepository by lazy {
        SelfReflectionRepository(
            selfReflectionDao = selfReflectionDao,
        )
    }

    override val prayerAlertScheduler: PrayerAlertScheduler by lazy {
        PrayerAlertScheduler(appContext)
    }

    override val fastingReminderScheduler: FastingReminderScheduler by lazy {
        FastingReminderScheduler(appContext)
    }

    override val goodDeedsStore: GoodDeedsStore by lazy {
        GoodDeedsStore(appContext)
    }

    override val goodDeedsReminderScheduler: GoodDeedsReminderScheduler by lazy {
        GoodDeedsReminderScheduler(appContext)
    }

    override val smartTasbeehStore: SmartTasbeehStore by lazy {
        SmartTasbeehStore(appContext)
    }

    override val smartTasbeehController: SmartTasbeehController by lazy {
        SmartTasbeehController(
            context = appContext,
            store = smartTasbeehStore,
            tasbeehDao = tasbeehDao,
        )
    }

    override val customAdhanStorage: CustomAdhanStorage by lazy {
        CustomAdhanStorage(appContext)
    }

    override val adhanAudioManager: AdhanAudioManager by lazy {
        AdhanAudioManager(
            context = appContext,
            customAdhanStorage = customAdhanStorage,
            downloadedAdhanDir = audioDownloadsManager.adhanDir,
        )
    }

    override val salawatAudioPlayer: SalawatAudioPlayer by lazy {
        SalawatAudioPlayer(appContext)
    }

    override val salawatReminderScheduler: SalawatReminderScheduler by lazy {
        SalawatReminderScheduler(appContext)
    }

    override val sunriseReminderScheduler: SunriseReminderScheduler by lazy {
        SunriseReminderScheduler(appContext)
    }

    override val iqamahAlertScheduler: IqamahAlertScheduler by lazy {
        IqamahAlertScheduler(appContext)
    }

    override val audioDownloadsManager: AudioDownloadsManager by lazy {
        AudioDownloadsManager(
            context = appContext,
            preferencesRepository = preferencesRepository,
        )
    }
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided. Wrap root Composable with CompositionLocalProvider(LocalAppContainer provides container).")
}
