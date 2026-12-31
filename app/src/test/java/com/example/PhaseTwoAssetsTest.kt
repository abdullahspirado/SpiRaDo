package com.example

import com.example.ui.components.Hoda3DIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class PhaseTwoAssetsTest {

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
        val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        for (i in signature.indices) {
            assertEquals("${file.name} invalid PNG signature byte $i", signature[i], bytes[i])
        }
        val width = ByteBuffer.wrap(bytes, 16, 4).int
        val height = ByteBuffer.wrap(bytes, 20, 4).int
        return width to height
    }

    @Test
    fun allNinePhaseTwoIconsExistWithExpectedPngDimensions() {
        val assetsDir = resolveAssetsDir()
        val expected256 = listOf(
            Hoda3DIcons.TAFSIR_BOOK,
            Hoda3DIcons.RECITER_MIC,
            Hoda3DIcons.HEADPHONE,
        )
        val expected128 = listOf(
            Hoda3DIcons.WORD_MEANING,
            Hoda3DIcons.FONT_SIZE,
            Hoda3DIcons.PAGE_TURN,
            Hoda3DIcons.INFO,
            Hoda3DIcons.WIRD_LIST,
            Hoda3DIcons.SKIP_TRACK,
        )

        expected256.forEach { name ->
            val file = File(assetsDir, name)
            assertTrue("Missing Phase 2 256x256 asset: $name", file.exists())
            val (w, h) = readPngDimensions(file)
            assertEquals("$name width", 256, w)
            assertEquals("$name height", 256, h)
        }

        expected128.forEach { name ->
            val file = File(assetsDir, name)
            assertTrue("Missing Phase 2 128x128 asset: $name", file.exists())
            val (w, h) = readPngDimensions(file)
            assertEquals("$name width", 128, w)
            assertEquals("$name height", 128, h)
        }
    }
}
