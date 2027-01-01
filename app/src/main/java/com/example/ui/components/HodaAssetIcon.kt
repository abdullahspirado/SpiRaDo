package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.prayer.PrayerType

private object HodaAssetIconCache {
    private const val MAX_ENTRIES = 64
    private val cache = LruCache<String, ImageBitmap>(MAX_ENTRIES)

    fun load(context: Context, assetName: String): ImageBitmap? {
        cache.get(assetName)?.let { return it }
        return runCatching {
            context.assets.open(assetName).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()?.also { bitmap ->
            cache.put(assetName, bitmap)
        }
    }
}

/**
 * Renders a pre-bundled 3D PNG icon from `app/src/main/assets/<assetName>`.
 * Never draws vector/code icons and fails safely without crashing if an asset is absent.
 */
@Composable
fun HodaAssetIcon(
    assetName: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val context = LocalContext.current
    val bitmap = remember(context, assetName) {
        HodaAssetIconCache.load(context, assetName)
    }
    val sizedModifier = if (size != null) modifier.size(size) else modifier
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = sizedModifier,
            contentScale = contentScale,
        )
    } else {
        Spacer(modifier = if (size != null) sizedModifier else modifier.size(24.dp))
    }
}

/**
 * Maps each prayer/sunrise row to its matching 3D PNG filename in `assets/`.
 */
fun prayerIconAssetName(prayer: PrayerType): String = when (prayer) {
    PrayerType.FAJR -> "fajr_3d.png"
    PrayerType.SUNRISE -> "sunrise_3d.png"
    PrayerType.DHUHR -> "dhuhr_3d.png"
    PrayerType.ASR -> "asr_3d.png"
    PrayerType.MAGHRIB -> "maghrib_3d.png"
    PrayerType.ISHA -> "isha_3d.png"
}

/**
 * Shared 3D PNG asset filenames for Phase 1.
 */
object Hoda3DIcons {
    const val FAJR = "fajr_3d.png"
    const val SUNRISE = "sunrise_3d.png"
    const val DHUHR = "dhuhr_3d.png"
    const val ASR = "asr_3d.png"
    const val MAGHRIB = "maghrib_3d.png"
    const val ISHA = "isha_3d.png"
    const val ADHAN_BELL = "adhan_bell_3d.png"
    const val IQAMA_HOURGLASS = "iqama_hourglass_3d.png"
    const val IMSAKIYA_TABLE = "imsakiya_table_3d.png"
    const val BACK_ARROW = "back_arrow_3d.png"
    const val SETTINGS_GEAR = "settings_gear_3d.png"
    const val SHARE = "share_3d.png"
    const val DOWNLOAD = "download_3d.png"
    const val PLAY = "play_3d.png"
    const val PAUSE = "pause_3d.png"
    const val SEARCH = "search_3d.png"
    const val BOOKMARK = "bookmark_3d.png"
    const val BELL = "bell_3d.png"
    const val CLOSE = "close_3d.png"
    const val CHECK = "check_3d.png"

    // Phase 2 (Quran, Tafsir, Word Meanings, Recitations)
    const val TAFSIR_BOOK = "tafsir_book_3d.png"
    const val WORD_MEANING = "word_meaning_3d.png"
    const val RECITER_MIC = "reciter_mic_3d.png"
    const val FONT_SIZE = "font_size_3d.png"
    const val PAGE_TURN = "page_turn_3d.png"
    const val HEADPHONE = "headphone_3d.png"
    const val INFO = "info_3d.png"
    const val WIRD_LIST = "wird_list_3d.png"
    const val SKIP_TRACK = "skip_track_3d.png"

    // Phase 3 (Adhkar, Tasbeeh, Goals, Self-Reflection, Stories, Ruqyah)
    const val VIBRATION = "vibration_3d.png"
    const val COUNTER = "counter_3d.png"
    const val VIDEO_PLAY = "video_play_3d.png"
    const val CALENDAR_MONTH = "calendar_month_3d.png"
    const val RESET = "reset_3d.png"
    const val HEART = "heart_3d.png"
    const val STREAK_FLAME = "streak_flame_3d.png"
    const val SOUND_WAVE = "sound_wave_3d.png"
    const val HISTORY_CLOCK = "history_clock_3d.png"
    const val EDIT_PEN = "edit_pen_3d.png"
    const val LOCK = "lock_3d.png"
    const val CHEVRON_DOWN = "chevron_down_3d.png"
    const val STOP_SQUARE = "stop_square_3d.png"

    // Phase 4 (More, Settings, Appearance, About/Dedication/Contact, Zakat, Widget)
    const val MORE_GRID = "more_grid_3d.png"
    const val PALETTE = "palette_3d.png"
    const val HEART_HANDS = "heart_hands_3d.png"
    const val ENVELOPE = "envelope_3d.png"
    const val ZAKAT_SCALE = "zakat_scale_3d.png"
    const val COIN = "coin_3d.png"
    const val WIDGET = "widget_3d.png"
    const val CRESCENT = "crescent_3d.png"
    const val HIJRI_CALENDAR = "hijri_calendar_3d.png"
    const val LOCATION_PIN = "location_pin_3d.png"
}
