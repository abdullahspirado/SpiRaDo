package com.example

import com.example.domain.model.CitiesCatalog
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CitiesCatalogUnitTest {

    @Test
    fun allCities_haveValidIanaTimeZonesAndUniqueIds() {
        val ids = CitiesCatalog.allCities.map { it.id }.toSet()
        assertEquals(CitiesCatalog.allCities.size, ids.size)
        assertTrue(CitiesCatalog.allCities.size >= 30)

        CitiesCatalog.allCities.forEach { city ->
            val zone = ZoneId.of(city.timeZoneId)
            assertEquals(city.timeZoneId, zone.id)
        }
    }

    @Test
    fun search_filtersByArabicCityAndCountry() {
        val cairoMatches = CitiesCatalog.search("القاهرة")
        assertTrue(cairoMatches.any { it.id == "cairo" })

        val saudiMatches = CitiesCatalog.search("السعودية")
        assertTrue(saudiMatches.size >= 4)

        val noMatches = CitiesCatalog.search("مدينة_غير_موجودة")
        assertTrue(noMatches.isEmpty())
    }

    @Test
    fun search_normalizesHamzaTaaMarbutaYaaAndDiacritics() {
        assertTrue(CitiesCatalog.search("مكه").any { it.id == "makkah" })
        assertTrue(CitiesCatalog.search("القاهره").any { it.id == "cairo" })
        assertTrue(CitiesCatalog.search("الرِّيَاض").any { it.id == "riyadh" })
        assertTrue(CitiesCatalog.search("اسطنبول").any { it.id == "istanbul" })
    }
}
