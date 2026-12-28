package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.quran.HighlightRange
import com.example.domain.quran.MushafDocument
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.QuranSearchIndex
import com.example.domain.quran.QuranSearchMatch
import com.example.domain.quran.QuranSearchResponse
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldDeep
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Full-screen 100% Arabic offline Quran search screen:
 * - Search box at top, live debounced results below
 * - Normalizes Tashkeel, Alef variants (أ إ آ ٱ -> ا), and Ta Marbuta (ة -> ه) for matching
 * - Displays original Quranic text with Tashkeel and highlights matching words
 * - Clicking any result navigates directly to that ayah's page in the Mushaf
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuranSearchScreen(
    mushaf: MushafDocument,
    isNightMode: Boolean,
    initialQuery: String = "",
    precomputedIndex: QuranSearchIndex? = null,
    onSelectResult: (QuranSearchMatch) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val focusManager = LocalFocusManager.current

    val searchIndex by produceState(initialValue = precomputedIndex, key1 = mushaf, key2 = precomputedIndex) {
        if (precomputedIndex != null) {
            value = precomputedIndex
        } else {
            value = withContext(Dispatchers.Default) {
                QuranSearchIndex.buildFrom(mushaf)
            }
        }
    }

    var searchResponse by remember {
        mutableStateOf(
            QuranSearchResponse(
                normalizedQuery = "",
                totalMatchesCount = 0,
                results = emptyList(),
            ),
        )
    }

    LaunchedEffect(query, searchIndex) {
        val activeIndex = searchIndex ?: return@LaunchedEffect
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchResponse = QuranSearchResponse("", 0, emptyList())
            return@LaunchedEffect
        }
        delay(160L)
        searchResponse = withContext(Dispatchers.Default) {
            activeIndex.search(trimmed)
        }
    }

    val outerBg = if (isNightMode) NoorNavyDeep else Color(0xFFF3EBDA)
    val barBg = if (isNightMode) NoorNavySurface else Color(0xFFFAF3E3)
    val cardBg = if (isNightMode) Color(0xFF0F1929) else Color(0xFFFDF8EB)
    val primaryText = if (isNightMode) Color(0xFFF5EFE2) else Color(0xFF231C12)
    val secondaryText = if (isNightMode) Color(0xFFC5CEE0) else Color(0xFF5D4C34)
    val accentGold = if (isNightMode) NoorGoldLight else NoorGoldDeep
    val borderColor = accentGold.copy(alpha = 0.42f)
    val highlightBg = if (isNightMode) NoorGold.copy(alpha = 0.34f) else NoorGold.copy(alpha = 0.38f)
    val highlightFg = if (isNightMode) NoorGoldLight else Color(0xFF4A330B)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(outerBg)
            .testTag("quran_search_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top Header Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = barBg,
                shadowElevation = 2.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quran_search_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_quran_search_back),
                                tint = primaryText,
                            )
                        }
                        Text(
                            text = stringResource(R.string.quran_search_screen_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quran_search_title"),
                        )
                    }

                    // Search Input at Top
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("quran_search_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = primaryText,
                            textDirection = TextDirection.Rtl,
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.quran_search_input_placeholder),
                                color = secondaryText.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = accentGold,
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier.testTag("quran_search_clear_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.cd_search_clear),
                                        tint = secondaryText,
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = cardBg,
                            unfocusedContainerColor = cardBg,
                            focusedBorderColor = accentGold,
                            unfocusedBorderColor = borderColor,
                            cursorColor = accentGold,
                        ),
                    )
                    HorizontalDivider(color = borderColor)
                }
            }

            // Results Area Below
            if (query.trim().isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                        .testTag("quran_search_initial_state"),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = accentGold,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = stringResource(R.string.quran_search_initial_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = secondaryText,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.quran_search_quick_suggestions),
                        style = MaterialTheme.typography.labelLarge,
                        color = accentGold,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("الرحمن", "الصبر", "الهدى", "المتقين", "الجنة", "اذكروني").forEach { suggestion ->
                            AssistChip(
                                onClick = { query = suggestion },
                                modifier = Modifier.testTag("quran_search_suggestion_$suggestion"),
                                label = {
                                    Text(
                                        text = suggestion,
                                        color = primaryText,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                            )
                        }
                    }
                }
            } else if (searchIndex == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "جارٍ تجهيز فهرس الآيات…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = secondaryText,
                    )
                }
            } else if (searchResponse.normalizedQuery.isNotEmpty() && searchResponse.results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp)
                        .testTag("quran_search_empty_state"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = accentGold.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = stringResource(R.string.quran_search_empty_results),
                            style = MaterialTheme.typography.bodyLarge,
                            color = secondaryText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else if (searchResponse.results.isNotEmpty()) {
                val countLabel = if (searchResponse.totalMatchesCount > searchResponse.results.size) {
                    "عرض ${MushafFormatting.toArabicIndicDigits(searchResponse.results.size)} من أصل ${MushafFormatting.toArabicIndicDigits(searchResponse.totalMatchesCount)} آية"
                } else {
                    "عدد النتائج: ${MushafFormatting.toArabicIndicDigits(searchResponse.totalMatchesCount)} آية"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = accentGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("quran_search_results_count"),
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("quran_search_results_list"),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = searchResponse.results,
                        key = { "${it.surahNumber}:${it.ayahNumber}:${it.pageNumber}" },
                    ) { match ->
                        QuranSearchResultCard(
                            match = match,
                            cardBg = cardBg,
                            borderColor = borderColor,
                            primaryText = primaryText,
                            accentGold = accentGold,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                            onClick = { onSelectResult(match) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuranSearchResultCard(
    match: QuranSearchMatch,
    cardBg: Color,
    borderColor: Color,
    primaryText: Color,
    accentGold: Color,
    highlightBg: Color,
    highlightFg: Color,
    onClick: () -> Unit,
) {
    val highlightedText = remember(match.snippetText, match.snippetHighlights, match.ayahNumber, primaryText, highlightBg, highlightFg) {
        val appendEndMarker = !match.snippetText.endsWith("…")
        buildHighlightedSnippet(
            snippet = match.snippetText,
            ranges = match.snippetHighlights,
            baseColor = primaryText,
            highlightBg = highlightBg,
            highlightFg = highlightFg,
            ayahNumberSuffix = if (appendEndMarker) MushafFormatting.ayahEndMarker(match.ayahNumber) else null,
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag("quran_search_result_${match.surahNumber}_${match.ayahNumber}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "سورة ${match.surahNameAr} • الآية ${MushafFormatting.toArabicIndicDigits(match.ayahNumber)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = accentGold,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Text(
                        text = "صفحة ${MushafFormatting.toArabicIndicDigits(match.pageNumber)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = highlightedText,
                fontFamily = AmiriQuranFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 20.sp,
                lineHeight = 38.sp,
                style = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = TextDirection.Rtl,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quran_search_result_text_${match.surahNumber}_${match.ayahNumber}"),
            )
        }
    }
}

private fun buildHighlightedSnippet(
    snippet: String,
    ranges: List<HighlightRange>,
    baseColor: Color,
    highlightBg: Color,
    highlightFg: Color,
    ayahNumberSuffix: String? = null,
) = buildAnnotatedString {
    if (ranges.isEmpty()) {
        withStyle(SpanStyle(color = baseColor)) {
            append(snippet)
            if (ayahNumberSuffix != null) {
                append(' ')
                append(ayahNumberSuffix)
            }
        }
        return@buildAnnotatedString
    }
    var cursor = 0
    for (range in ranges) {
        val start = range.start.coerceIn(cursor, snippet.length)
        val end = range.endExclusive.coerceIn(start, snippet.length)
        if (start > cursor) {
            withStyle(SpanStyle(color = baseColor)) {
                append(snippet.substring(cursor, start))
            }
        }
        if (end > start) {
            withStyle(
                SpanStyle(
                    color = highlightFg,
                    background = highlightBg,
                    fontWeight = FontWeight.Bold,
                ),
            ) {
                append(snippet.substring(start, end))
            }
        }
        cursor = end
    }
    if (cursor < snippet.length) {
        withStyle(SpanStyle(color = baseColor)) {
            append(snippet.substring(cursor))
        }
    }
    if (ayahNumberSuffix != null) {
        withStyle(SpanStyle(color = baseColor)) {
            append(' ')
            append(ayahNumberSuffix)
        }
    }
}
