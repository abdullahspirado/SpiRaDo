package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entities.AthkarProgressEntity
import com.example.domain.adhkar.HisnAlMuslimConstants
import com.example.domain.adhkar.HisnAlMuslimDocument
import com.example.domain.adhkar.HisnAlMuslimParser
import com.example.domain.adhkar.HisnCategory
import com.example.domain.adhkar.HisnDhikr
import com.example.ui.theme.hoda.HodaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full offline Hisn Al-Muslim Adhkar browser and interactive countdown reader.
 * Every dhikr text and repeat count is read exclusively from `adhkar_hisn_almuslim.json`
 * without any modification.
 */
@Composable
fun HisnAdhkarPane(
    document: HisnAlMuslimDocument?,
    loadError: String?,
    todayProgress: List<AthkarProgressEntity>,
    favoriteIds: Set<String>,
    hapticEnabled: Boolean,
    selectedCategoryKey: String?,
    onSelectCategory: (String?) -> Unit,
    onSaveDhikrProgress: (HisnDhikr, Int) -> Unit,
    onToggleFavorite: (HisnDhikr, String, Boolean) -> Unit,
    onResetCategory: (String) -> Unit,
    onRetryLoad: () -> Unit,
) {
    if (loadError != null && document == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = loadError,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onRetryLoad) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        }
        return
    }

    if (document == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("hisn_loading_state"),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = HodaTheme.colors.MutedGold)
        }
        return
    }

    val progressById = remember(todayProgress) {
        todayProgress.associateBy { it.athkarId }
    }

    val activeCategory = selectedCategoryKey?.let { document.categoriesByKey[it] }
    if (activeCategory != null) {
        HisnCategoryReader(
            category = activeCategory,
            progressById = progressById,
            favoriteIds = favoriteIds,
            hapticEnabled = hapticEnabled,
            onBack = { onSelectCategory(null) },
            onSaveDhikrProgress = onSaveDhikrProgress,
            onToggleFavorite = { dhikr, isFav ->
                onToggleFavorite(dhikr, activeCategory.nameAr, isFav)
            },
            onResetCategory = { onResetCategory(activeCategory.key) },
        )
    } else {
        HisnCategoryBrowser(
            document = document,
            progressById = progressById,
            favoriteIds = favoriteIds,
            hapticEnabled = hapticEnabled,
            onOpenCategory = { onSelectCategory(it.key) },
            onSaveDhikrProgress = onSaveDhikrProgress,
            onToggleFavorite = onToggleFavorite,
        )
    }
}

@Composable
private fun HisnCategoryBrowser(
    document: HisnAlMuslimDocument,
    progressById: Map<String, AthkarProgressEntity>,
    favoriteIds: Set<String>,
    hapticEnabled: Boolean,
    onOpenCategory: (HisnCategory) -> Unit,
    onSaveDhikrProgress: (HisnDhikr, Int) -> Unit,
    onToggleFavorite: (HisnDhikr, String, Boolean) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFavoritesOnly by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val normalizedQuery = remember(searchQuery) {
        HisnAlMuslimParser.normalizeArabicForMatching(searchQuery)
    }

    val filteredCategories = remember(document, normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            document.categories
        } else {
            document.categories.filter { cat ->
                HisnAlMuslimParser.normalizeArabicForMatching(cat.nameAr).contains(normalizedQuery)
            }
        }
    }

    val favoriteEntries = remember(document, favoriteIds) {
        if (favoriteIds.isEmpty()) {
            emptyList()
        } else {
            document.categories.flatMap { cat ->
                cat.adhkar.filter { it.uniqueId in favoriteIds }.map { cat to it }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("hisn_categories_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Filter pills: All Categories vs Favorites
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !showFavoritesOnly,
                        onClick = { showFavoritesOnly = false },
                        label = { Text("جميع الأقسام (${document.categories.size})") },
                        modifier = Modifier.testTag("hisn_filter_all"),
                    )
                    FilterChip(
                        selected = showFavoritesOnly,
                        onClick = { showFavoritesOnly = true },
                        label = { Text("المفضلة (${favoriteEntries.size})") },
                        modifier = Modifier.testTag("hisn_filter_favorites"),
                    )
                }
            }

            if (showFavoritesOnly) {
                if (favoriteEntries.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Text(
                                text = "لم تضف أي ذكر إلى المفضلة بعد. افتح أي قسم واضغط على رمز القلب بجانب الذكر لحفظه هنا.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(favoriteEntries, key = { (_, dhikr) -> dhikr.uniqueId }) { (cat, dhikr) ->
                        val completed = progressById[dhikr.uniqueId]?.completedCount ?: 0
                        val remaining = (dhikr.count - completed).coerceAtLeast(0)
                        val isDone = remaining == 0

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    if (!isDone) {
                                        if (hapticEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSaveDhikrProgress(dhikr, completed + 1)
                                    }
                                }
                                .testTag("hisn_fav_card_${dhikr.uniqueId}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDone) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = cat.nameAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HodaTheme.colors.MutedGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onToggleFavorite(dhikr, cat.nameAr, false) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Favorite,
                                            contentDescription = "إزالة من المفضلة",
                                            tint = HodaTheme.colors.MutedGold,
                                        )
                                    }
                                }
                                Text(
                                    text = dhikr.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = 30.sp,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDone) {
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                                        } else {
                                            HodaTheme.colors.MutedGold.copy(alpha = 0.16f)
                                        },
                                    ) {
                                        Text(
                                            text = if (isDone) "تم (${dhikr.count} / ${dhikr.count})" else "العداد: $completed / ${dhikr.count}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDone) HodaTheme.colors.PrimaryEmerald else HodaTheme.colors.MutedGold,
                                            modifier = Modifier.padding(horizontal = HodaTheme.spacing.md, vertical = HodaTheme.spacing.xs),
                                        )
                                    }
                                    if (completed > 0) {
                                        IconButton(onClick = { onSaveDhikrProgress(dhikr, 0) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = "إعادة العداد",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Quick-Access Morning & Evening Hero Cards
                val morningCat = document.morningCategory
                val eveningCat = document.eveningCategory
                if (morningCat != null && eveningCat != null && searchQuery.isBlank()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MorningEveningQuickCard(
                                category = morningCat,
                                progressById = progressById,
                                isMorning = true,
                                onClick = { onOpenCategory(morningCat) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hisn_quick_morning"),
                            )
                            MorningEveningQuickCard(
                                category = eveningCat,
                                progressById = progressById,
                                isMorning = false,
                                onClick = { onOpenCategory(eveningCat) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hisn_quick_evening"),
                            )
                        }
                    }
                }

                // Offline Search across all 133 categories
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hisn_category_search"),
                        placeholder = { Text("ابحث في أقسام حصن المسلم (صباح، نوم، سفر…)") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )
                }

                if (filteredCategories.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Text(
                                text = "لا يوجد قسم مطابق لبحثك.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(filteredCategories, key = { it.key }) { category ->
                        val completedCount = category.adhkar.count { dhikr ->
                            (progressById[dhikr.uniqueId]?.completedCount ?: 0) >= dhikr.count
                        }
                        val isAllDone = category.adhkar.isNotEmpty() && completedCount >= category.adhkar.size

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenCategory(category) }
                                .testTag("hisn_category_${category.key}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAllDone) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isAllDone) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isAllDone) {
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                                    } else {
                                        HodaTheme.colors.MutedGold.copy(alpha = 0.15f)
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isAllDone) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "مكتمل",
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        } else {
                                            Text(
                                                text = "${category.displayOrder}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = HodaTheme.colors.MutedGold,
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = category.nameAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (completedCount > 0) {
                                            "أُنجز $completedCount من ${category.adhkar.size} • ${category.adhkar.size} ذكر"
                                        } else {
                                            "${category.adhkar.size} ${if (category.adhkar.size == 1) "ذكر" else "أذكار"}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isAllDone) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "فتح القسم",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MorningEveningQuickCard(
    category: HisnCategory,
    progressById: Map<String, AthkarProgressEntity>,
    isMorning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = category.adhkar.size
    val completed = category.adhkar.count { dhikr ->
        (progressById[dhikr.uniqueId]?.completedCount ?: 0) >= dhikr.count
    }
    val progress = if (total > 0) completed.toFloat() / total else 0f
    val isDone = total > 0 && completed >= total

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = HodaTheme.colors.PrimaryEmerald),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) MaterialTheme.colorScheme.tertiary else HodaTheme.colors.MutedGold.copy(alpha = 0.55f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isMorning) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                    modifier = Modifier.size(22.dp),
                )
                if (isDone) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "مكتمل",
                        tint = HodaTheme.colors.OnEmerald,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = category.nameAr,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = HodaTheme.colors.OnEmerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$completed / $total مكتمل اليوم",
                style = MaterialTheme.typography.labelSmall,
                color = HodaTheme.colors.OnEmeraldMuted,
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (isDone) HodaTheme.colors.OnEmerald else HodaTheme.colors.MutedGold,
                trackColor = HodaTheme.colors.OnEmerald.copy(alpha = 0.22f),
            )
        }
    }
}

/**
 * Interactive focused reader for a single Hisn Al-Muslim category.
 * Displays each dhikr's full verbatim text with a countdown counter starting from `dhikr.count`.
 * Each tap decrements by 1; when the counter reaches 0, it smoothly advances to the next dhikr.
 */
@Composable
fun HisnCategoryReader(
    category: HisnCategory,
    progressById: Map<String, AthkarProgressEntity>,
    favoriteIds: Set<String>,
    hapticEnabled: Boolean,
    onBack: () -> Unit,
    onSaveDhikrProgress: (HisnDhikr, Int) -> Unit,
    onToggleFavorite: (HisnDhikr, Boolean) -> Unit,
    onResetCategory: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var showResetDialog by remember { mutableStateOf(false) }

    val initialPage = remember(category.key) {
        val firstIncomplete = category.adhkar.indexOfFirst { dhikr ->
            (progressById[dhikr.uniqueId]?.completedCount ?: 0) < dhikr.count
        }
        if (firstIncomplete >= 0) firstIncomplete else 0
    }

    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (category.adhkar.size - 1).coerceAtLeast(0)),
        pageCount = { category.adhkar.size },
    )

    val completedInCategory = category.adhkar.count { dhikr ->
        (progressById[dhikr.uniqueId]?.completedCount ?: 0) >= dhikr.count
    }
    val allDone = category.adhkar.isNotEmpty() && completedInCategory >= category.adhkar.size
    val categoryProgress = if (category.adhkar.isNotEmpty()) {
        completedInCategory.toFloat() / category.adhkar.size
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hisn_category_reader_${category.key}"),
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("hisn_reader_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "العودة إلى أقسام الأذكار",
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.nameAr,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "أُنجز $completedInCategory من ${category.adhkar.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (allDone) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (completedInCategory > 0 || progressById.any { it.value.category == category.key && it.value.completedCount > 0 }) {
                IconButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.testTag("hisn_reader_reset_category_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "إعادة القسم",
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { categoryProgress },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (allDone) MaterialTheme.colorScheme.tertiary else HodaTheme.colors.MutedGold,
        )

        AnimatedVisibility(visible = allDone) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("hisn_category_completed_banner"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        text = "أتممت جميع أذكار هذا القسم اليوم بحمد الله.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onBack) {
                        Text("الأقسام")
                    }
                }
            }
        }

        // Focused Pager of Adhkar (1 dhikr per screen with full verbatim text + countdown circle)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("hisn_reader_pager"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            pageSpacing = 12.dp,
        ) { pageIndex ->
            val dhikr = category.adhkar[pageIndex]
            val targetCount = dhikr.count.coerceAtLeast(1)
            val persistedCompleted = (progressById[dhikr.uniqueId]?.completedCount ?: 0)
                .coerceIn(0, targetCount)
            var localCompleted by remember(dhikr.uniqueId) {
                mutableIntStateOf(persistedCompleted)
            }
            LaunchedEffect(persistedCompleted) {
                if (persistedCompleted == 0 || persistedCompleted > localCompleted) {
                    localCompleted = persistedCompleted
                }
            }
            val effectiveCompleted = localCompleted.coerceIn(0, targetCount)
            val isCompleted = effectiveCompleted >= targetCount
            val isFavorite = dhikr.uniqueId in favoriteIds
            val spacing = HodaTheme.spacing
            val goldAccent = HodaTheme.colors.MutedGold
            val primaryAccent = if (HodaTheme.isDark) HodaTheme.colors.MutedGold else HodaTheme.colors.PrimaryEmerald

            fun handleCountTap() {
                if (localCompleted >= targetCount) return
                val nextCompleted = (localCompleted + 1).coerceAtMost(targetCount)
                localCompleted = nextCompleted
                val completedNow = nextCompleted >= targetCount
                if (hapticEnabled) {
                    haptic.performHapticFeedback(
                        if (completedNow) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                    )
                }
                onSaveDhikrProgress(dhikr, nextCompleted)

                // Automatically advance to the next dhikr only when counter reaches exact target
                if (completedNow && pageIndex + 1 < category.adhkar.size) {
                    val nextPage = pageIndex + 1
                    scope.launch {
                        delay(420L)
                        if (pagerState.currentPage == pageIndex) {
                            pagerState.animateScrollToPage(nextPage)
                        }
                    }
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hisn_dhikr_page_$pageIndex"),
                shape = HodaTheme.shapes.card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = spacing.hairline,
                    color = if (isCompleted) {
                        primaryAccent.copy(alpha = 0.5f)
                    } else {
                        goldAccent.copy(alpha = 0.35f)
                    },
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle Islamic geometric double-hairline frame with tiny corner diamonds
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(spacing.sm),
                    ) {
                        val inset = 2.dp.toPx()
                        val frameW = (size.width - inset * 2f).coerceAtLeast(0f)
                        val frameH = (size.height - inset * 2f).coerceAtLeast(0f)
                        val cornerR = 14.dp.toPx()
                        drawRoundRect(
                            color = goldAccent.copy(alpha = 0.2f),
                            topLeft = Offset(inset, inset),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(cornerR, cornerR),
                            style = Stroke(width = 1.dp.toPx()),
                        )

                        // Delicate 4-point corner diamond accents
                        val d = 4.dp.toPx()
                        val corners = listOf(
                            Offset(inset + cornerR * 0.65f, inset + cornerR * 0.65f),
                            Offset(size.width - inset - cornerR * 0.65f, inset + cornerR * 0.65f),
                            Offset(inset + cornerR * 0.65f, size.height - inset - cornerR * 0.65f),
                            Offset(size.width - inset - cornerR * 0.65f, size.height - inset - cornerR * 0.65f),
                        )
                        val diamondColor = goldAccent.copy(alpha = 0.32f)
                        corners.forEach { c ->
                            val path = Path().apply {
                                moveTo(c.x, c.y - d)
                                lineTo(c.x + d, c.y)
                                lineTo(c.x, c.y + d)
                                lineTo(c.x - d, c.y)
                                close()
                            }
                            drawPath(path = path, color = diamondColor)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(spacing.xl),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Card top metadata row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = HodaTheme.shapes.iconBox,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "الذكر ${pageIndex + 1} من ${category.adhkar.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (effectiveCompleted > 0) {
                                    IconButton(
                                        onClick = {
                                            localCompleted = 0
                                            onSaveDhikrProgress(dhikr, 0)
                                        },
                                        modifier = Modifier.testTag("hisn_dhikr_reset_$pageIndex"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "إعادة عداد هذا الذكر",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(dhikr, !isFavorite) },
                                    modifier = Modifier.testTag("hisn_dhikr_fav_$pageIndex"),
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة إلى المفضلة",
                                        tint = if (isFavorite) goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // Dhikr text alone centered with generous breathing room
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = spacing.sm, vertical = spacing.lg)
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dhikr.text,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    lineHeight = 36.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hisn_dhikr_text_$pageIndex"),
                            )
                        }

                        // Clear spacing separating the text from the repeat badge and counter
                        Spacer(modifier = Modifier.height(spacing.xl))

                        // Subtle divider + Repeat count & Count-Up Tap Circle
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Surface(
                                shape = HodaTheme.shapes.capsule,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = "عدد التكرار المطلوب: $targetCount",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
                                )
                            }

                            val ringColor = if (isCompleted) primaryAccent else goldAccent
                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            val sweepFraction = (effectiveCompleted.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)

                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(HodaTheme.shapes.circle)
                                    .clickable(enabled = !isCompleted) { handleCountTap() }
                                    .testTag("hisn_countdown_button_$pageIndex"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokePx = 8.dp.toPx()
                                    drawCircle(
                                        color = trackColor,
                                        style = Stroke(width = strokePx),
                                    )
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = if (isCompleted) 360f else 360f * sweepFraction,
                                        useCenter = false,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (isCompleted) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "تم",
                                            tint = primaryAccent,
                                            modifier = Modifier.size(30.dp),
                                        )
                                        Text(
                                            text = "تم",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryAccent,
                                            modifier = Modifier.testTag("hisn_countdown_value_$pageIndex"),
                                        )
                                    } else {
                                        Text(
                                            text = "$effectiveCompleted",
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.testTag("hisn_countdown_value_$pageIndex"),
                                        )
                                        Text(
                                            text = "من $targetCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = if (isCompleted) {
                                    "تم ($targetCount / $targetCount)"
                                } else {
                                    "اضغط للعد: $effectiveCompleted / $targetCount"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCompleted) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Bottom Manual Prev / Next Navigation Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    if (pagerState.currentPage > 0) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    }
                },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier.testTag("hisn_reader_prev_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                Spacer(Modifier.size(4.dp))
                Text("السابق")
            }

            Text(
                text = "${pagerState.currentPage + 1} / ${category.adhkar.size}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = {
                    if (pagerState.currentPage + 1 < category.adhkar.size) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                enabled = pagerState.currentPage + 1 < category.adhkar.size,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HodaTheme.colors.PrimaryEmerald,
                    contentColor = HodaTheme.colors.OnEmerald,
                ),
                modifier = Modifier.testTag("hisn_reader_next_button"),
            ) {
                Text("التالي")
                Spacer(Modifier.size(4.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("إعادة عداد القسم؟") },
            text = { Text("سيتم تصفير تقدم اليوم لقسم «${category.nameAr}» لتتمكن من قراءته من جديد.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetCategory()
                        showResetDialog = false
                        scope.launch { pagerState.scrollToPage(0) }
                    },
                ) {
                    Text("إعادة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}
