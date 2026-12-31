package com.example

import com.example.domain.prayer.PrayerType
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.prayerIconAssetName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class PhaseOneAssetsAndCardsTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/assets directory")
    }

    private fun readPngDimensions(file: File): Pair<Int, Int> {
        val bytes = file.readBytes()
        assertTrue("${file.name} must be at least 24 bytes", bytes.size >= 24)
        // PNG signature: 89 50 4E 47 0D 0A 1A 0A
        val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        for (i in signature.indices) {
            assertEquals("${file.name} invalid PNG signature byte $i", signature[i], bytes[i])
        }
        val width = ByteBuffer.wrap(bytes, 16, 4).int
        val height = ByteBuffer.wrap(bytes, 20, 4).int
        return width to height
    }

    @Test
    fun allTwentyPhaseOneIconsExistWithExpectedPngDimensions() {
        val assetsDir = resolveAssetsDir()
        val expected256 = listOf(
            Hoda3DIcons.FAJR,
            Hoda3DIcons.SUNRISE,
            Hoda3DIcons.DHUHR,
            Hoda3DIcons.ASR,
            Hoda3DIcons.MAGHRIB,
            Hoda3DIcons.ISHA,
            Hoda3DIcons.ADHAN_BELL,
            Hoda3DIcons.IQAMA_HOURGLASS,
            Hoda3DIcons.IMSAKIYA_TABLE,
        )
        val expected128 = listOf(
            Hoda3DIcons.BACK_ARROW,
            Hoda3DIcons.SETTINGS_GEAR,
            Hoda3DIcons.SHARE,
            Hoda3DIcons.DOWNLOAD,
            Hoda3DIcons.PLAY,
            Hoda3DIcons.PAUSE,
            Hoda3DIcons.SEARCH,
            Hoda3DIcons.BOOKMARK,
            Hoda3DIcons.BELL,
            Hoda3DIcons.CLOSE,
            Hoda3DIcons.CHECK,
        )

        expected256.forEach { name ->
            val file = File(assetsDir, name)
            assertTrue("Missing Phase 1 256x256 asset: $name", file.exists())
            val (w, h) = readPngDimensions(file)
            assertEquals("$name width", 256, w)
            assertEquals("$name height", 256, h)
        }

        expected128.forEach { name ->
            val file = File(assetsDir, name)
            assertTrue("Missing Phase 1 128x128 asset: $name", file.exists())
            val (w, h) = readPngDimensions(file)
            assertEquals("$name width", 128, w)
            assertEquals("$name height", 128, h)
        }
    }

    @Test
    fun prayerIconAssetNameMapsEveryPrayerType() {
        assertEquals("fajr_3d.png", prayerIconAssetName(PrayerType.FAJR))
        assertEquals("sunrise_3d.png", prayerIconAssetName(PrayerType.SUNRISE))
        assertEquals("dhuhr_3d.png", prayerIconAssetName(PrayerType.DHUHR))
        assertEquals("asr_3d.png", prayerIconAssetName(PrayerType.ASR))
        assertEquals("maghrib_3d.png", prayerIconAssetName(PrayerType.MAGHRIB))
        assertEquals("isha_3d.png", prayerIconAssetName(PrayerType.ISHA))
    }
}
