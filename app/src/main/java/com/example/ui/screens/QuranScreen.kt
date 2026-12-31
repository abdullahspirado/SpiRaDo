package com.example.ui.screens

import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.domain.model.AppThemeMode
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafDocument
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.MushafPage
import com.example.domain.quran.MushafSurah
import com.example.domain.quran.QuranSearchIndex
import com.example.ui.components.MushafPageMarginHeader
import com.example.ui.components.MushafPrintedPageFrame
import com.example.ui.components.MushafSurahHeaderBanner
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldDeep
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.HodaColors
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaOrnamentDivider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class SelectedMushafAyah(
    val surah: MushafSurah,
    val ayah: MushafAyah,
    val pageNumber: Int,
    val juzNumber: Int,
)

private data class PageSurahSegment(
    val surahNumber: Int,
    val ayahs: List<MushafAyah>,
)

@Composable
fun QuranScreen(
    mushaf: MushafDocument?,
    lastQuranPage: Int,
    bookmarks: List<QuranBookmarkEntity>,
    fontSizeSp: Float,
    themeMode: AppThemeMode,
    actionFeedback: String?,
    onClearFeedback: () -> Unit,
    onLastPageChanged: (Int) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleAyahBookmark: (MushafSurah, MushafAyah, Int, Int) -> Unit,
    onAddAyahToDailyWird: (MushafSurah, MushafAyah, Int, Int) -> Unit,
    onRemoveBookmark: (Long) -> Unit,
    onOpenAbout: () -> Unit,
    mushafNightModeOverride: Boolean? = null,
    loadError: String? = null,
    onRetryLoad: () -> Unit = {},
    precomputedSearchIndex: QuranSearchIndex? = null,
    onPlayCurrentSurah: ((Int) -> Unit)? = null,
    playingSurahNumber: Int? = null,
) {
    // Keep the Mushaf reading surface cream across all 5 app themes for comfortable reading,
    // unless the user explicitly toggles the Mushaf-only night mode button.
    val isNightMode = mushafNightModeOverride ?: false

    LaunchedEffect(actionFeedback) {
        if (actionFeedback != null) {
            delay(3_200L)
            onClearFeedback()
        }
    }

    if (mushaf == null || mushaf.pages.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag(if (loadError != null) "mushaf_error_state" else "mushaf_loading_state"),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (loadError != null) {
                    Text(
                        text = loadError,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onRetryLoad,
                        modifier = Modifier.testTag("mushaf_retry_button"),
                    ) {
                        Text(stringResource(R.string.quran_retry))
                    }
                } else {
                    CircularProgressIndicator(color = NoorGold)
                    Text(
                        text = stringResource(R.string.mushaf_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    val initialIndex = (lastQuranPage - 1).coerceIn(0, mushaf.pages.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { mushaf.pages.size },
    )

    var showIndexSheet by rememberSaveable { mutableStateOf(false) }
    var showSearchScreen by rememberSaveable { mutableStateOf(false) }
    var pendingJumpPage by rememberSaveable { mutableStateOf<Int?>(null) }
    var highlightedSearchAyahKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var selectedAyah by remember { mutableStateOf<SelectedMushafAyah?>(null) }
    var tafsirAyah by remember { mutableStateOf<SelectedMushafAyah?>(null) }

    LaunchedEffect(showSearchScreen, pendingJumpPage) {
        val target = pendingJumpPage
        if (!showSearchScreen && target != null) {
            val targetIdx = (target - 1).coerceIn(0, mushaf.pages.lastIndex)
            pagerState.scrollToPage(targetIdx)
            pendingJumpPage = null
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val settledPageNumber = pagerState.settledPage + 1
        if (settledPageNumber != lastQuranPage && pendingJumpPage == null) {
            onLastPageChanged(settledPageNumber)
        }
    }

    if (showSearchScreen) {
        QuranSearchScreen(
            mushaf = mushaf,
            isNightMode = isNightMode,
            precomputedIndex = precomputedSearchIndex,
            onSelectResult = { match ->
                highlightedSearchAyahKey = match.surahNumber to match.ayahNumber
                pendingJumpPage = match.pageNumber
                onLastPageChanged(match.pageNumber)
                showSearchScreen = false
            },
            onBack = { showSearchScreen = false },
        )
        return
    }

    val currentPageObj = mushaf.pages[pagerState.currentPage.coerceIn(0, mushaf.pages.lastIndex)]
    val surahsOnCurrentPage = remember(mushaf, currentPageObj.page) {
        mushaf.surahsOnPage(currentPageObj)
    }
    val headerSurahTitle = remember(surahsOnCurrentPage) {
        when (surahsOnCurrentPage.size) {
            0 -> ""
            1 -> "سورة ${surahsOnCurrentPage.first().nameAr}"
            else -> surahsOnCurrentPage.joinToString(" • ") { it.nameAr }
        }
    }
    val bookmarkedKeys = remember(bookmarks) {
        bookmarks.map { it.surahNumber to it.ayahNumber }.toSet()
    }

    val outerBg = if (isNightMode) HodaColors.DarkBackground else HodaColors.MushafOuterBgLight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(outerBg)
            .testTag("mushaf_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top Mushaf Header + Compact Reader Controls
            MushafTopBar(
                surahTitle = headerSurahTitle,
                juzNumber = currentPageObj.juz,
                pageNumber = currentPageObj.page,
                bookmarkCount = bookmarks.size,
                fontSizeSp = fontSizeSp,
                isNightMode = isNightMode,
                onOpenSearch = { showSearchScreen = true },
                onOpenIndex = { showIndexSheet = true },
                onDecreaseFont = { onFontSizeChange((fontSizeSp - 2f).coerceAtLeast(16f)) },
                onIncreaseFont = { onFontSizeChange((fontSizeSp + 2f).coerceAtMost(36f)) },
                onToggleNightMode = { onToggleNightMode(!isNightMode) },
                onOpenAbout = onOpenAbout,
                onPlaySurah = onPlayCurrentSurah?.let { playFn ->
                    val activeSurahNum = surahsOnCurrentPage.firstOrNull()?.number
                    if (activeSurahNum != null) {
                        { playFn(activeSurahNum) }
                    } else null
                },
                isCurrentSurahPlaying = playingSurahNumber != null &&
                    playingSurahNumber == surahsOnCurrentPage.firstOrNull()?.number,
            )

            if (actionFeedback != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("mushaf_feedback_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = NoorNavySurface,
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = actionFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = NoorGoldLight,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // 604-Page RTL HorizontalPager (flipping right-to-left under LayoutDirection.Rtl)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("mushaf_horizontal_pager"),
                beyondViewportPageCount = 1,
            ) { pageIndex ->
                val page = mushaf.pages[pageIndex]
                MushafPageView(
                    mushaf = mushaf,
                    page = page,
                    fontSizeSp = fontSizeSp,
                    isNightMode = isNightMode,
                    bookmarkedKeys = bookmarkedKeys,
                    selectedAyahKey = tafsirAyah?.let { it.surah.number to it.ayah.ayah }
                        ?: selectedAyah?.let { it.surah.number to it.ayah.ayah }
                        ?: highlightedSearchAyahKey,
                    onAyahTap = { ayah ->
                        highlightedSearchAyahKey = null
                        val surah = mushaf.surahByNumber(ayah.surah) ?: return@MushafPageView
                        tafsirAyah = SelectedMushafAyah(
                            surah = surah,
                            ayah = ayah,
                            pageNumber = page.page,
                            juzNumber = page.juz,
                        )
                    },
                    onAyahLongPress = { ayah ->
                        highlightedSearchAyahKey = null
                        val surah = mushaf.surahByNumber(ayah.surah) ?: return@MushafPageView
                        selectedAyah = SelectedMushafAyah(
                            surah = surah,
                            ayah = ayah,
                            pageNumber = page.page,
                            juzNumber = page.juz,
                        )
                    },
                )
            }
        }
    }

    if (showIndexSheet) {
        MushafIndexSheet(
            mushaf = mushaf,
            currentPage = currentPageObj.page,
            bookmarks = bookmarks,
            onDismiss = { showIndexSheet = false },
            onJumpToPage = { targetPage ->
                highlightedSearchAyahKey = null
                val targetIdx = (targetPage - 1).coerceIn(0, mushaf.pages.lastIndex)
                scope.launch {
                    pagerState.scrollToPage(targetIdx)
                }
                onLastPageChanged(targetPage)
            },
            onRemoveBookmark = onRemoveBookmark,
        )
    }

    selectedAyah?.let { chosen ->
        MushafAyahActionSheet(
            surah = chosen.surah,
            ayah = chosen.ayah,
            pageNumber = chosen.pageNumber,
            juzNumber = chosen.juzNumber,
            isBookmarked = (chosen.surah.number to chosen.ayah.ayah) in bookmarkedKeys,
            onDismiss = { selectedAyah = null },
            onToggleBookmark = {
                onToggleAyahBookmark(
                    chosen.surah,
                    chosen.ayah,
                    chosen.pageNumber,
                    chosen.juzNumber,
                )
            },
            onAddToDailyWird = {
                onAddAyahToDailyWird(
                    chosen.surah,
                    chosen.ayah,
                    chosen.pageNumber,
                    chosen.juzNumber,
                )
            },
        )
    }

    tafsirAyah?.let { chosen ->
        TafsirBottomSheet(
            surah = chosen.surah,
            ayah = chosen.ayah,
            pageNumber = chosen.pageNumber,
            juzNumber = chosen.juzNumber,
            isBookmarked = (chosen.surah.number to chosen.ayah.ayah) in bookmarkedKeys,
            onDismiss = { tafsirAyah = null },
            onToggleBookmark = {
                onToggleAyahBookmark(
                    chosen.surah,
                    chosen.ayah,
                    chosen.pageNumber,
                    chosen.juzNumber,
                )
            },
            onAddToDailyWird = {
                onAddAyahToDailyWird(
                    chosen.surah,
                    chosen.ayah,
                    chosen.pageNumber,
                    chosen.juzNumber,
                )
            },
        )
    }
}

@Composable
private fun MushafTopBar(
    surahTitle: String,
    juzNumber: Int,
    pageNumber: Int,
    bookmarkCount: Int,
    fontSizeSp: Float,
    isNightMode: Boolean,
    onOpenSearch: () -> Unit,
    onOpenIndex: () -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onToggleNightMode: () -> Unit,
    onOpenAbout: () -> Unit,
    onPlaySurah: (() -> Unit)? = null,
    isCurrentSurahPlaying: Boolean = false,
) {
    val barBg = if (isNightMode) HodaColors.DarkCard else HodaColors.MushafTopBarLight
    val accentGold = if (isNightMode) HodaColors.MutedGoldSoft else HodaColors.MutedGoldDeep
    val primaryText = if (isNightMode) HodaColors.DarkPrimaryText else HodaColors.MushafInkLight
    val borderColor = if (isNightMode) HodaColors.MutedGold.copy(alpha = 0.35f) else HodaColors.MutedGold.copy(alpha = 0.45f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = barBg,
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Mushaf Header Row: Surah Name(s) + Play button + Prominent Search Button + Juz Number
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = surahTitle,
                    fontFamily = AmiriQuranFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = primaryText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mushaf_header_surah"),
                )
                if (onPlaySurah != null) {
                    IconButton(
                        onClick = onPlaySurah,
                        modifier = Modifier.testTag("mushaf_play_surah_button"),
                    ) {
                        Icon(
                            imageVector = if (isCurrentSurahPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_mushaf_play_surah),
                            tint = accentGold,
                        )
                    }
                }
                Surface(
                    onClick = onOpenSearch,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mushaf_search_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = accentGold.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, accentGold),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_quran_search_button),
                            tint = accentGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.quran_search_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Text(
                        text = "الجزء ${MushafFormatting.toArabicIndicDigits(juzNumber)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accentGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("mushaf_header_juz"),
                    )
                }
            }

            HodaGoldHairline(color = HodaColors.MutedGold.copy(alpha = 0.40f))

            // Reader Action Controls: Index, Font A-/A+, Night Mode, About
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onOpenIndex,
                    modifier = Modifier.testTag("mushaf_index_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isNightMode) Color(0xFF1A2A47) else Color(0xFFEFE4CB),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = accentGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.mushaf_index_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText,
                            fontWeight = FontWeight.Bold,
                        )
                        if (bookmarkCount > 0) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                tint = accentGold,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDecreaseFont,
                        modifier = Modifier.testTag("mushaf_font_decrease"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TextDecrease,
                            contentDescription = stringResource(R.string.cd_decrease_font),
                            tint = primaryText,
                        )
                    }
                    Text(
                        text = MushafFormatting.toArabicIndicDigits(fontSizeSp.toInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("mushaf_font_size_value"),
                    )
                    IconButton(
                        onClick = onIncreaseFont,
                        modifier = Modifier.testTag("mushaf_font_increase"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TextIncrease,
                            contentDescription = stringResource(R.string.cd_increase_font),
                            tint = primaryText,
                        )
                    }
                    IconButton(
                        onClick = onToggleNightMode,
                        modifier = Modifier.testTag("mushaf_night_mode_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isNightMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = stringResource(R.string.cd_mushaf_night_mode),
                            tint = accentGold,
                        )
                    }
                    IconButton(
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("mushaf_about_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = stringResource(R.string.about_title),
                            tint = primaryText.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // Unified thin calm gold hairline directly below the Mushaf top bar
            HodaGoldHairline(
                color = HodaColors.MutedGold.copy(alpha = 0.60f),
                thickness = 1.dp,
            )
        }
    }
}

@Composable
private fun MushafPageView(
    mushaf: MushafDocument,
    page: MushafPage,
    fontSizeSp: Float,
    isNightMode: Boolean,
    bookmarkedKeys: Set<Pair<Int, Int>>,
    selectedAyahKey: Pair<Int, Int>?,
    onAyahTap: (MushafAyah) -> Unit,
    onAyahLongPress: (MushafAyah) -> Unit,
) {
    val frameGold = HodaColors.MutedGold
    val inkColor = if (isNightMode) HodaColors.MushafInkDark else HodaColors.MushafInkLight
    val ayahMarkerColor = if (isNightMode) HodaColors.MutedGoldSoft else HodaColors.MushafRosetteTextLight
    val bookmarkHighlight = HodaColors.MutedGold.copy(alpha = if (isNightMode) 0.24f else 0.24f)
    val selectedHighlight = HodaColors.MutedGold.copy(alpha = if (isNightMode) 0.34f else 0.36f)

    val segments = remember(page) {
        pageSegmentsCache.get(page.page) ?: groupPageAyahsBySurah(page.ayahs).also {
            pageSegmentsCache.put(page.page, it)
        }
    }
    val surahsOnPage = remember(mushaf, page.page) {
        mushaf.surahsOnPage(page)
    }
    val surahSummaryAr = remember(surahsOnPage) {
        when (surahsOnPage.size) {
            0 -> ""
            1 -> "سورة ${surahsOnPage.first().nameAr}"
            else -> surahsOnPage.joinToString(" • ") { it.nameAr }
        }
    }
    val isJuzStartPage = remember(mushaf, page.page, page.juz) {
        mushaf.juzEntries.any { it.juz == page.juz && it.startPage == page.page }
    }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("mushaf_page_${page.page}"),
    ) {
        MushafPrintedPageFrame(
            pageNumber = page.page,
            isNightMode = isNightMode,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                // Printed Mushaf alternating margin header with Juz badge & current Surah
                MushafPageMarginHeader(
                    pageNumber = page.page,
                    juzNumber = page.juz,
                    surahSummaryAr = surahSummaryAr,
                    isOddPage = (page.page % 2) == 1,
                    isJuzStartPage = isJuzStartPage,
                    isNightMode = isNightMode,
                    modifier = Modifier.padding(bottom = 6.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (page.page <= 2) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    segments.forEachIndexed { segIdx, segment ->
                        val surahInfo = mushaf.surahByNumber(segment.surahNumber)
                        val startsSurah = segment.ayahs.firstOrNull()?.ayah == 1

                        if (startsSurah && surahInfo != null) {
                            MushafSurahHeaderBanner(
                                surah = surahInfo,
                                isNightMode = isNightMode,
                            )
                            if (MushafFormatting.shouldShowStaticBasmalah(surahInfo.number, 1)) {
                                Text(
                                    text = MushafFormatting.STATIC_BASMALAH,
                                    fontFamily = AmiriQuranFontFamily,
                                    fontSize = (fontSizeSp * 1.02f).sp,
                                    lineHeight = (fontSizeSp * 1.80f).sp,
                                    fontWeight = FontWeight.Normal,
                                    color = ayahMarkerColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .testTag("mushaf_basmalah_${surahInfo.number}"),
                                )
                            }
                        }

                        MushafContinuousAyahParagraph(
                            pageNumber = page.page,
                            segmentIndex = segIdx,
                            segment = segment,
                            fontSizeSp = fontSizeSp,
                            isNightMode = isNightMode,
                            inkColor = inkColor,
                            bookmarkHighlight = bookmarkHighlight,
                            selectedHighlight = selectedHighlight,
                            bookmarkedKeys = bookmarkedKeys,
                            selectedAyahKey = selectedAyahKey,
                            centeredLayout = page.page <= 2,
                            onAyahTap = onAyahTap,
                            onAyahLongPress = onAyahLongPress,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                HodaOrnamentDivider(
                    color = frameGold.copy(alpha = 0.45f),
                    diamondColor = frameGold.copy(alpha = 0.85f),
                )
                Spacer(modifier = Modifier.height(4.dp))

                // Page Footer: Hint + Ornate Page Number
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.mushaf_long_press_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = inkColor.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = frameGold.copy(alpha = 0.14f),
                        border = BorderStroke(0.85.dp, frameGold.copy(alpha = 0.65f)),
                    ) {
                        Text(
                            text = MushafFormatting.toArabicIndicDigits(page.page),
                            fontFamily = AmiriQuranFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            color = ayahMarkerColor,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("mushaf_page_number_${page.page}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafContinuousAyahParagraph(
    pageNumber: Int,
    segmentIndex: Int,
    segment: PageSurahSegment,
    fontSizeSp: Float,
    isNightMode: Boolean,
    inkColor: Color,
    bookmarkHighlight: Color,
    selectedHighlight: Color,
    bookmarkedKeys: Set<Pair<Int, Int>>,
    selectedAyahKey: Pair<Int, Int>?,
    centeredLayout: Boolean,
    onAyahTap: (MushafAyah) -> Unit,
    onAyahLongPress: (MushafAyah) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val annotatedParagraph = remember(
        segment,
        inkColor,
        bookmarkHighlight,
        selectedHighlight,
        bookmarkedKeys,
        selectedAyahKey,
    ) {
        buildAnnotatedString {
            segment.ayahs.forEachIndexed { index, ayah ->
                val key = ayah.surah to ayah.ayah
                val isSelected = selectedAyahKey == key
                val isBookmarked = key in bookmarkedKeys
                val highlightBg = when {
                    isSelected -> selectedHighlight
                    isBookmarked -> bookmarkHighlight
                    else -> Color.Unspecified
                }

                pushStringAnnotation(
                    tag = AYAH_ANNOTATION_TAG,
                    annotation = "${ayah.surah}:${ayah.ayah}",
                )
                withStyle(SpanStyle(color = inkColor, background = highlightBg)) {
                    append(MushafFormatting.formatAyahForDisplay(ayah.text, ayah.ayah))
                }
                pop()

                if (index < segment.ayahs.lastIndex) {
                    append(" ")
                }
            }
        }
    }

    val ayahsByKey = remember(segment) {
        segment.ayahs.associateBy { "${it.surah}:${it.ayah}" }
    }

    BasicText(
        text = annotatedParagraph,
        style = TextStyle(
            fontFamily = AmiriQuranFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 2.05f).sp,
            color = inkColor,
            textDirection = TextDirection.Rtl,
            textAlign = if (centeredLayout) TextAlign.Center else TextAlign.Justify,
        ),
        onTextLayout = { textLayoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(annotatedParagraph, segment) {
                fun findAyahAtOffset(offset: androidx.compose.ui.geometry.Offset): MushafAyah? {
                    val layout = textLayoutResult ?: return null
                    val rawOffset = layout.getOffsetForPosition(offset)
                    val maxIdx = (annotatedParagraph.length - 1).coerceAtLeast(0)
                    val clamped = rawOffset.coerceIn(0, maxIdx)
                    var hitAnnotation = annotatedParagraph
                        .getStringAnnotations(AYAH_ANNOTATION_TAG, clamped, clamped)
                        .firstOrNull()
                    if (hitAnnotation == null) {
                        for (delta in 1..8) {
                            val back = (clamped - delta).coerceAtLeast(0)
                            val fwd = (clamped + delta).coerceAtMost(maxIdx)
                            hitAnnotation = annotatedParagraph
                                .getStringAnnotations(AYAH_ANNOTATION_TAG, back, back)
                                .firstOrNull()
                                ?: annotatedParagraph
                                    .getStringAnnotations(AYAH_ANNOTATION_TAG, fwd, fwd)
                                    .firstOrNull()
                            if (hitAnnotation != null) break
                        }
                    }
                    return hitAnnotation?.let { ayahsByKey[it.item] }
                }

                detectTapGestures(
                    onTap = { offset ->
                        val targetAyah = findAyahAtOffset(offset)
                        if (targetAyah != null) {
                            onAyahTap(targetAyah)
                        }
                    },
                    onLongPress = { offset ->
                        val targetAyah = findAyahAtOffset(offset)
                        if (targetAyah != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAyahLongPress(targetAyah)
                        }
                    },
                )
            }
            .testTag("mushaf_paragraph_${pageNumber}_${segment.surahNumber}_$segmentIndex"),
    )
}

private fun groupPageAyahsBySurah(ayahs: List<MushafAyah>): List<PageSurahSegment> {
    if (ayahs.isEmpty()) return emptyList()
    val result = ArrayList<PageSurahSegment>()
    var currentSurah = ayahs.first().surah
    var currentList = ArrayList<MushafAyah>()

    for (ayah in ayahs) {
        if (ayah.surah != currentSurah) {
            result.add(PageSurahSegment(currentSurah, currentList))
            currentSurah = ayah.surah
            currentList = ArrayList()
        }
        currentList.add(ayah)
    }
    if (currentList.isNotEmpty()) {
        result.add(PageSurahSegment(currentSurah, currentList))
    }
    return result
}

private const val AYAH_ANNOTATION_TAG = "AYAH"
private val pageSegmentsCache = LruCache<Int, List<PageSurahSegment>>(20)
