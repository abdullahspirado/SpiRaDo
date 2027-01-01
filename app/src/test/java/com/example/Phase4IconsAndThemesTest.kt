package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AppThemeMode
import com.example.ui.components.Hoda3DIcons
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.MoreShellScreen
import com.example.ui.screens.ZakatCalculatorScreen
import com.example.ui.theme.hoda.HodaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4IconsAndThemesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun allTenPhase4IconsExistWithExpectedDimensionsAndTransparency() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expected = mapOf(
            Hoda3DIcons.MORE_GRID to 256,
            Hoda3DIcons.PALETTE to 256,
            Hoda3DIcons.HEART_HANDS to 256,
            Hoda3DIcons.ZAKAT_SCALE to 256,
            Hoda3DIcons.ENVELOPE to 128,
            Hoda3DIcons.COIN to 128,
            Hoda3DIcons.WIDGET to 128,
            Hoda3DIcons.CRESCENT to 128,
            Hoda3DIcons.HIJRI_CALENDAR to 128,
            Hoda3DIcons.LOCATION_PIN to 128,
        )

        expected.forEach { (assetName, size) ->
            val bufferedImage = context.assets.open(assetName).use { javax.imageio.ImageIO.read(it) }
            assertNotNull("Icon asset $assetName must decode cleanly", bufferedImage)
            assertEquals("Width mismatch for $assetName", size, bufferedImage.width)
            assertEquals("Height mismatch for $assetName", size, bufferedImage.height)
            assertTrue("Icon $assetName must have alpha channel", bufferedImage.colorModel.hasAlpha())
            val cornerAlpha = (bufferedImage.getRGB(0, 0) ushr 24) and 0xFF
            assertEquals("Top-left corner of $assetName must be transparent", 0, cornerAlpha)
        }
    }

    @Test
    fun widgetLayoutUses3DDrawableIcons() {
        val candidates = listOf(
            File("src/main/res/layout/widget_prayer_times.xml"),
            File("app/src/main/res/layout/widget_prayer_times.xml"),
        )
        val xmlFile = candidates.firstOrNull { it.exists() }
        assertNotNull("widget_prayer_times.xml must exist", xmlFile)
        val content = xmlFile!!.readText()
        assertTrue(content.contains("@drawable/ic_widget_crescent_3d"))
        assertTrue(content.contains("@drawable/ic_widget_hijri_3d"))
        assertTrue(!content.contains("<View "))
    }

    @Test
    fun moreScreenRendersCleanlyUnderNewWarmCreamTheme() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HodaTheme(themeMode = AppThemeMode.WARM_CREAM) {
                    MoreShellScreen(wirdCount = 2, adhkarCount = 5)
                }
            }
        }
        composeTestRule.onNodeWithTag("more_shell_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_open_settings_button").assertIsDisplayed()
    }

    @Test
    fun appearanceScreenRendersCleanlyUnderNewCrimsonBurgundyTheme() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HodaTheme(themeMode = AppThemeMode.CRIMSON_BURGUNDY) {
                    AppearanceScreen(
                        selectedMode = AppThemeMode.CRIMSON_BURGUNDY,
                        onSelectTheme = {},
                        onBack = {},
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("appearance_screen").assertIsDisplayed()
    }

    @Test
    fun aboutScreenRendersCleanlyUnderNewTurquoiseTheme() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HodaTheme(themeMode = AppThemeMode.TURQUOISE_TERRACOTTA) {
                    AboutScreen(onBack = {})
                }
            }
        }
        composeTestRule.onNodeWithTag("about_screen").assertIsDisplayed()
    }

    @Test
    fun zakatScreenRendersCleanlyUnderNewNavyOrangeTheme() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HodaTheme(themeMode = AppThemeMode.NAVY_ORANGE) {
                    ZakatCalculatorScreen(onBack = {})
                }
            }
        }
        composeTestRule.onNodeWithTag("zakat_screen_list").assertIsDisplayed()
    }
}
