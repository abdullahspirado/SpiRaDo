package com.example

import com.example.data.location.LocationCityMatcher
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.HijriCalendarConverter
import com.example.domain.prayer.PrayerCalculationRequest
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.domain.prayer.QiblaCalculator
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerTimeCalculatorUnitTest {

    private val calculator = PrayerTimeCalculator()

    private fun localMinutesOfDay(epochMs: Long, timeZoneId: String): Int {
        val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
        val cal = GregorianCalendar(tz).apply { timeInMillis = epochMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private fun assertWithinMinutes(
        label: String,
        expectedHour: Int,
        expectedMinute: Int,
        actualEpochMs: Long,
        timeZoneId: String,
        toleranceMinutes: Int = 3,
    ) {
        val expected = expectedHour * 60 + expectedMinute
        val actual = localMinutesOfDay(actualEpochMs, timeZoneId)
        val diff = abs(actual - expected)
        assertTrue(
            "$label mismatch: expected ${"%02d:%02d".format(expectedHour, expectedMinute)} ($expected min) " +
                "but got ${PrayerTimeCalculator.formatTime24h(actualEpochMs, timeZoneId)} ($actual min), diff=${diff}m",
            diff <= toleranceMinutes,
        )
    }

    @Test
    fun cairo_winterAndSummerDst_matchAstronomicalReference() {
        val cairo = CitiesCatalog.findById("cairo")!!.copy(altitudeMeters = 0.0)

        // Winter (Jan 15, 2025 — Africa/Cairo is UTC+2)
        val winter = calculator.calculateForCity(
            date = CalendarDate(2025, 1, 15),
            city = cairo,
            method = CalculationMethod.EGYPTIAN,
            madhab = AsrMadhab.SHAFI,
        )
        assertStrictChronologicalOrder(winter)
        assertWithinMinutes("Cairo Winter Fajr", 5, 20, winter.fajrEpochMs, cairo.timeZoneId)
        assertWithinMinutes("Cairo Winter Sunrise", 6, 51, winter.sunriseEpochMs, cairo.timeZoneId)
        assertWithinMinutes("Cairo Winter Dhuhr", 12, 4, winter.dhuhrEpochMs, cairo.timeZoneId)
        assertWithinMinutes("Cairo Winter Asr", 14, 58, winter.asrEpochMs, cairo.timeZoneId)
        assertWithinMinutes("Cairo Winter Maghrib", 17, 17, winter.maghribEpochMs, cairo.timeZoneId)
        assertWithinMinutes("Cairo Winter Isha", 18, 39, winter.ishaEpochMs, cairo.timeZoneId)

        // Summer DST (Jul 15, 2025 — Africa/Cairo is UTC+3)
        val summer = calculator.calculateForCity(
            date = CalendarDate(2025, 7, 15),
            city = cairo,
            method = CalculationMethod.EGYPTIAN,
            madhab = AsrMadhab.SHAFI,
        )
        assertStrictChronologicalOrder(summer)
        // Dhuhr shifts ~1 hour later in local clock during Cairo DST (~13:01)
        assertWithinMinutes("Cairo Summer DST Dhuhr", 13, 1, summer.dhuhrEpochMs, cairo.timeZoneId)
        assertWithinMinutes("Cairo Summer DST Maghrib", 19, 57, summer.maghribEpochMs, cairo.timeZoneId)
    }

    @Test
    fun makkah_ummAlQura_uses90MinutesNormallyAnd120MinutesInRamadan() {
        val makkah = CitiesCatalog.findById("makkah")!!.copy(altitudeMeters = 0.0)

        // Non-Ramadan date: Jan 15, 2025 (15 Rajab 1446)
        val normalDay = calculator.calculateForCity(
            date = CalendarDate(2025, 1, 15),
            city = makkah,
            method = CalculationMethod.UMM_AL_QURA,
            madhab = AsrMadhab.SHAFI,
        )
        assertStrictChronologicalOrder(normalDay)
        assertWithinMinutes("Makkah Jan Fajr", 5, 42, normalDay.fajrEpochMs, makkah.timeZoneId)
        assertWithinMinutes("Makkah Jan Dhuhr", 12, 30, normalDay.dhuhrEpochMs, makkah.timeZoneId)
        assertWithinMinutes("Makkah Jan Maghrib", 18, 0, normalDay.maghribEpochMs, makkah.timeZoneId)
        val normalIshaDiffMin = (normalDay.ishaEpochMs - normalDay.maghribEpochMs) / 60_000L
        assertEquals(90L, normalIshaDiffMin)

        // Ramadan date: Mar 11, 2024 (1 Ramadan 1445)
        val hijri = HijriCalendarConverter.fromGregorian(CalendarDate(2024, 3, 11))
        assertTrue(hijri.isRamadan)
        val ramadanDay = calculator.calculateForCity(
            date = CalendarDate(2024, 3, 11),
            city = makkah,
            method = CalculationMethod.UMM_AL_QURA,
            madhab = AsrMadhab.SHAFI,
        )
        val ramadanIshaDiffMin = (ramadanDay.ishaEpochMs - ramadanDay.maghribEpochMs) / 60_000L
        assertEquals(120L, ramadanIshaDiffMin)
    }

    @Test
    fun london_summerSolstice_handlesHighLatitudeFallbackSafely() {
        val london = CitiesCatalog.findById("london")!!.copy(altitudeMeters = 0.0)

        // June 21 at 51.5°N has persistent astronomical twilight (sun never dips to -18°)
        val solstice = calculator.calculateForCity(
            date = CalendarDate(2025, 6, 21),
            city = london,
            method = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            madhab = AsrMadhab.SHAFI,
        )
        assertStrictChronologicalOrder(solstice)
        assertWithinMinutes("London Solstice Sunrise (BST)", 4, 43, solstice.sunriseEpochMs, london.timeZoneId)
        assertWithinMinutes("London Solstice Dhuhr (BST)", 13, 2, solstice.dhuhrEpochMs, london.timeZoneId)
        assertWithinMinutes("London Solstice Maghrib (BST)", 21, 21, solstice.maghribEpochMs, london.timeZoneId)
        assertTrue(solstice.fajrEpochMs < solstice.sunriseEpochMs)
        assertTrue(solstice.ishaEpochMs > solstice.maghribEpochMs)
    }

    @Test
    fun newYork_negativeLongitudeAndEstDst_matchReference() {
        val nyc = CitiesCatalog.findById("newyork")!!.copy(altitudeMeters = 0.0)

        // Winter EST (UTC-5) on Jan 15, 2025
        val winter = calculator.calculateForCity(
            date = CalendarDate(2025, 1, 15),
            city = nyc,
            method = CalculationMethod.ISNA,
            madhab = AsrMadhab.SHAFI,
        )
        assertStrictChronologicalOrder(winter)
        assertWithinMinutes("NYC Winter Fajr", 5, 58, winter.fajrEpochMs, nyc.timeZoneId)
        assertWithinMinutes("NYC Winter Dhuhr", 12, 6, winter.dhuhrEpochMs, nyc.timeZoneId)
        assertWithinMinutes("NYC Winter Maghrib", 16, 53, winter.maghribEpochMs, nyc.timeZoneId)

        // Summer EDT (UTC-4) on Jul 15, 2025
        val summer = calculator.calculateForCity(
            date = CalendarDate(2025, 7, 15),
            city = nyc,
            method = CalculationMethod.ISNA,
            madhab = AsrMadhab.SHAFI,
        )
        assertStrictChronologicalOrder(summer)
        assertWithinMinutes("NYC Summer Dhuhr", 13, 2, summer.dhuhrEpochMs, nyc.timeZoneId)
        assertWithinMinutes("NYC Summer Maghrib", 20, 26, summer.maghribEpochMs, nyc.timeZoneId)
    }

    @Test
    fun hanafiMadhab_asrIsStrictlyLaterThanShafi() {
        val riyadh = CitiesCatalog.findById("riyadh")!!
        val date = CalendarDate(2025, 4, 10)
        val shafi = calculator.calculateForCity(date, riyadh, madhab = AsrMadhab.SHAFI)
        val hanafi = calculator.calculateForCity(date, riyadh, madhab = AsrMadhab.HANAFI)

        val diffMinutes = (hanafi.asrEpochMs - shafi.asrEpochMs) / 60_000L
        assertTrue("Expected Hanafi Asr 40..75m after Shafi'i, got ${diffMinutes}m", diffMinutes in 40L..75L)
        assertEquals(shafi.dhuhrEpochMs, hanafi.dhuhrEpochMs)
    }

    @Test
    fun altitudeAndMinuteAdjustments_applyAccurately() {
        val sanaa = CitiesCatalog.findById("sanaa")!! // 2250m elevation
        val date = CalendarDate(2025, 3, 20)

        val seaLevel = calculator.calculateForCity(date, sanaa.copy(altitudeMeters = 0.0))
        val defaultPlateau = calculator.calculateForCity(date, sanaa)
        assertEquals(
            "Default calculation keeps inland plateau cities aligned with official schedules",
            seaLevel.sunriseEpochMs,
            defaultPlateau.sunriseEpochMs,
        )
        assertEquals(seaLevel.maghribEpochMs, defaultPlateau.maghribEpochMs)

        val mountainWithDip = calculator.calculateForCity(
            date = date,
            city = sanaa,
            applyElevationDip = true,
        )
        assertTrue(
            "Opt-in elevation dip should yield earlier sunrise",
            mountainWithDip.sunriseEpochMs < seaLevel.sunriseEpochMs,
        )
        assertTrue(
            "Opt-in elevation dip should yield later sunset",
            mountainWithDip.maghribEpochMs > seaLevel.maghribEpochMs,
        )

        val adjusted = calculator.calculate(
            PrayerCalculationRequest(
                date = date,
                cityId = sanaa.id,
                cityNameAr = sanaa.nameAr,
                latitude = sanaa.latitude,
                longitude = sanaa.longitude,
                altitudeMeters = sanaa.altitudeMeters,
                timeZoneId = sanaa.timeZoneId,
                calculationMethod = sanaa.recommendedMethod,
                adjustments = PrayerMinuteAdjustments(fajr = -3, dhuhr = 2, maghrib = 5),
                applyElevationDip = true,
            ),
        )
        assertEquals(mountainWithDip.fajrEpochMs - 3 * 60_000L, adjusted.fajrEpochMs)
        assertEquals(mountainWithDip.dhuhrEpochMs + 2 * 60_000L, adjusted.dhuhrEpochMs)
        assertEquals(mountainWithDip.maghribEpochMs + 5 * 60_000L, adjusted.maghribEpochMs)
    }

    @Test
    fun nextPrayerResolver_rollsOverToTomorrowFajrAfterIsha() {
        val cairo = CitiesCatalog.findById("cairo")!!
        val today = calculator.calculateForCity(CalendarDate(2025, 5, 1), cairo)
        val tomorrow = calculator.calculateForCity(CalendarDate(2025, 5, 2), cairo)

        val beforeDhuhr = PrayerTimeCalculator.resolveNextPrayer(
            today = today,
            tomorrow = tomorrow,
            nowEpochMs = today.dhuhrEpochMs - 15 * 60_000L,
        )!!
        assertEquals(PrayerType.DHUHR, beforeDhuhr.prayerType)
        assertFalse(beforeDhuhr.isTomorrow)
        assertEquals("00:15:00", PrayerTimeCalculator.formatCountdown(beforeDhuhr.remainingMs))

        val afterIsha = PrayerTimeCalculator.resolveNextPrayer(
            today = today,
            tomorrow = tomorrow,
            nowEpochMs = today.ishaEpochMs + 10 * 60_000L,
        )!!
        assertEquals(PrayerType.FAJR, afterIsha.prayerType)
        assertTrue(afterIsha.isTomorrow)
        assertEquals(tomorrow.fajrEpochMs, afterIsha.epochMs)
    }

    @Test
    fun locationCityMatcher_matchesNearestCatalogCityAndFormatsGpsId() {
        val nearCairo = LocationCityMatcher.resolveCoordinates(
            latitude = 30.0501,
            longitude = 31.2402,
            altitudeMeters = 25.0,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("القاهرة", nearCairo.cityNameAr)
        assertEquals(CalculationMethod.EGYPTIAN, nearCairo.recommendedMethod)
        assertEquals("gps_30.05_31.24", nearCairo.cityId)

        val remoteOcean = LocationCityMatcher.resolveCoordinates(
            latitude = 0.0,
            longitude = -30.0,
            deviceTimeZoneId = "UTC",
        )
        assertEquals("الموقع الحالي", remoteOcean.cityNameAr)
        assertEquals(CalculationMethod.MUSLIM_WORLD_LEAGUE, remoteOcean.recommendedMethod)
        assertEquals("gps_0.00_-30.00", remoteOcean.cityId)
    }

    @Test
    fun qiblaCalculator_computesAccurateBearingsDistancesAndShortestDelta() {
        val cairoQibla = QiblaCalculator.calculate(30.0444, 31.2357)
        assertTrue("Cairo Qibla should be ~136°, got ${cairoQibla.bearingDegrees}", cairoQibla.bearingDegrees in 134.0..138.0)
        assertTrue("Cairo distance to Makkah should be ~1285 km", cairoQibla.distanceKm in 1200.0..1350.0)

        val riyadhQibla = QiblaCalculator.calculate(24.7136, 46.6753)
        assertTrue("Riyadh Qibla should be ~244°, got ${riyadhQibla.bearingDegrees}", riyadhQibla.bearingDegrees in 241.0..247.0)

        val nycQibla = QiblaCalculator.calculate(40.7128, -74.0060)
        assertTrue("NYC Qibla should be ~58°, got ${nycQibla.bearingDegrees}", nycQibla.bearingDegrees in 56.0..61.0)

        // Shortest delta handles 0°/360° wraparound cleanly
        assertEquals(10.0, QiblaCalculator.shortestAngleDelta(currentHeadingDeg = 355.0, targetBearingDeg = 5.0), 0.01)
        assertEquals(-10.0, QiblaCalculator.shortestAngleDelta(currentHeadingDeg = 5.0, targetBearingDeg = 355.0), 0.01)
        assertEquals(0.0, QiblaCalculator.shortestAngleDelta(currentHeadingDeg = 136.0, targetBearingDeg = 136.0), 0.01)
    }

    private fun assertStrictChronologicalOrder(schedule: com.example.data.local.entities.PrayerTime) {
        assertTrue("Fajr < Sunrise", schedule.fajrEpochMs < schedule.sunriseEpochMs)
        assertTrue("Sunrise < Dhuhr", schedule.sunriseEpochMs < schedule.dhuhrEpochMs)
        assertTrue("Dhuhr < Asr", schedule.dhuhrEpochMs < schedule.asrEpochMs)
        assertTrue("Asr < Maghrib", schedule.asrEpochMs < schedule.maghribEpochMs)
        assertTrue("Maghrib < Isha", schedule.maghribEpochMs < schedule.ishaEpochMs)
    }
}
