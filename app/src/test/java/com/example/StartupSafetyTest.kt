package com.example

import android.app.Notification
import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ApplicationProvider
import com.example.notifications.NextPrayerForegroundService
import com.example.ui.theme.hoda.HodaSafeResources
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.SafeDrawableImage
import com.example.ui.theme.hoda.resolveHodaTypography
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupSafetyTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun mainActivity_launchesWithoutCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    fun safeResources_fallBackSafelyOnMissingOrInvalidIds() {
        val invalidIds = listOf(0, -1, 0x7f00beef)
        invalidIds.forEach { badId ->
            assertFalse(HodaSafeResources.isFontLoadable(context, badId))
            assertEquals(
                FontFamily.Default,
                HodaSafeResources.resolveSafeFontFamily(
                    context = context,
                    resId = badId,
                    weights = listOf(FontWeight.Normal),
                    fallback = FontFamily.Default,
                ),
            )
            assertFalse(HodaSafeResources.isDrawableAvailable(context, badId))
            assertNull(HodaSafeResources.decodeSafeSampledBitmap(context, badId, maxDimensionPx = 256))
        }

        // Bundled typography resolves safely without throwing
        val resolvedTypography = resolveHodaTypography(context)
        assertNotNull(resolvedTypography.bodyLarge)

        // SafeDrawableImage renders nothing (no crash) for null or invalid resource IDs
        composeTestRule.setContent {
            HodaTheme {
                SafeDrawableImage(resId = null, contentDescription = null)
                SafeDrawableImage(resId = 0, contentDescription = null)
                SafeDrawableImage(resId = 0x7f00beef, contentDescription = null)
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun nextPrayerNotification_downsamplesLargeDomeBitmapSafely() {
        val sampled = HodaSafeResources.decodeSafeSampledBitmap(
            context = context,
            resId = R.drawable.ornament_dome_3d,
            maxDimensionPx = 96,
        )
        assertNotNull(sampled)
        assertTrue("Expected width <= 96, got ${sampled!!.width}", sampled.width <= 96)
        assertTrue("Expected height <= 96, got ${sampled.height}", sampled.height <= 96)

        val notification = NextPrayerForegroundService.buildNotification(
            context = context,
            bodyAr = "متبقي على صلاة العصر 01:15",
        )
        assertNotNull(notification)
        assertTrue((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        val largeIcon = notification.getLargeIcon()
        if (largeIcon != null) {
            val loaded = largeIcon.loadDrawable(context)
            if (loaded != null && loaded.intrinsicWidth > 0 && loaded.intrinsicHeight > 0) {
                assertTrue(loaded.intrinsicWidth <= 96)
                assertTrue(loaded.intrinsicHeight <= 96)
            }
        }
    }

    @Test
    fun allFontAndDrawableFilenames_areLowercaseAndUnderscoreOnly() {
        val validName = Regex("^[a-z0-9_]+$")
        val resourceDirs = listOf(
            "src/main/res/font",
            "src/main/res/drawable",
            "src/main/res/drawable-v26",
            "src/main/res/mipmap-anydpi-v26",
        )
        val invalidFiles = mutableListOf<String>()
        resourceDirs.forEach { relPath ->
            val dir = File(relPath).takeIf { it.exists() } ?: File("app/$relPath")
            if (dir.exists()) {
                dir.listFiles().orEmpty()
                    .filter { it.isFile }
                    .forEach { file ->
                        val baseName = file.name.substringBeforeLast('.')
                        if (!validName.matches(baseName)) {
                            invalidFiles += "${dir.path}/${file.name}"
                        }
                    }
            }
        }
        assertTrue("Invalid resource filenames: $invalidFiles", invalidFiles.isEmpty())
    }

    @Test
    fun nextPrayerNotificationLayout_containsOnlyRemoteViewAllowedTags() {
        val allowedTags = setOf(
            "LinearLayout",
            "FrameLayout",
            "RelativeLayout",
            "GridLayout",
            "TextView",
            "ImageView",
            "ImageButton",
            "Button",
            "ProgressBar",
            "Chronometer",
            "TextClock",
            "AnalogClock",
            "CheckBox",
            "RadioButton",
            "RadioGroup",
            "Switch",
            "ViewFlipper",
            "ListView",
            "GridView",
            "StackView",
            "AdapterViewFlipper",
            "ViewStub",
            "include",
            "merge",
        )
        val parser = context.resources.getLayout(R.layout.notification_next_prayer)
        val disallowedTags = mutableListOf<String>()
        var eventType = parser.eventType
        while (eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (eventType == org.xmlpull.v1.XmlPullParser.START_TAG) {
                val tag = parser.name
                if (tag !in allowedTags) {
                    disallowedTags += tag
                }
            }
            eventType = parser.next()
        }
        parser.close()
        assertTrue(
            "notification_next_prayer.xml contains disallowed RemoteViews tags: $disallowedTags",
            disallowedTags.isEmpty(),
        )
    }
}
