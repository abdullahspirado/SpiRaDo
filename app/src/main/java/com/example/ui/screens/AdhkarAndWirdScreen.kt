package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.TasbeehItemEntity
import com.example.data.local.entities.TasbeehLogEntity
import com.example.data.local.entities.WirdDailyLogEntity
import com.example.domain.adhkar.CategoryCompletionStatus
import com.example.domain.adhkar.DailyMorningEveningWirdSummary
import com.example.domain.adhkar.HisnAlMuslimConstants
import com.example.domain.adhkar.HisnAlMuslimDocument
import com.example.domain.adhkar.HisnCategory
import com.example.domain.adhkar.HisnDhikr
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface

private enum class AdhkarTab(val labelAr: String) {
    ATHKAR("الأذكار"),
    WIRD("وردي اليومي"),
    TASBEEH("المسبحة"),
}

/**
 * Interactive Hisn Al-Muslim Adhkar, "وردي اليومي" (Morning & Evening Adhkar completion tracker
 * plus personal custom wirds), and Tasbih hub — 100% offline.
 */
@Composable
fun AdhkarAndWirdScreen(
    hisnDocument: HisnAlMuslimDocument?,
    hisnLoadError: String?,
    todayAthkarProgress: List<AthkarProgressEntity>,
    hisnFavoriteIds: Set<String>,
    morningEveningWirdSummary: DailyMorningEveningWirdSummary,
    todayDateIso: String,
    dailyWirdItems: List<DailyWird>,
    todayWirdLogs: List<WirdDailyLogEntity>,
    wirdStreakCount: Int,
    todayWirdCompletionPercent: Int,
    tasbeehItems: List<TasbeehItemEntity>,
    todayTasbeehTotal: Int,
    tasbeehRecentLogs: List<TasbeehLogEntity>,
    hapticEnabled: Boolean,
    onToggleHaptic: (Boolean) -> Unit,
    onSaveHisnDhikrProgress: (HisnDhikr, Int) -> Unit,
    onToggleHisnFavorite: (HisnDhikr, String, Boolean) -> Unit,
    onResetHisnCategory: (String) -> Unit,
    onRetryLoadHisn: () -> Unit,
    onUpdateWirdProgress: (Long, Int) -> Unit,
    onAddDailyWird: (String, String, Int) -> Unit,
    onDeleteDailyWird: (Long) -> Unit,
    onIncrementTasbeeh: (TasbeehItemEntity, (Boolean) -> Unit) -> Unit,
    onResetTasbeeh: (TasbeehItemEntity) -> Unit,
    onUpdateTasbeehTarget: (TasbeehItemEntity, Int) -> Unit,
    onAddCustomTasbeeh: (String, Int) -> Unit,
    onDeleteCustomTasbeeh: (Long) -> Unit,
    lastAddedTasbeehId: Long? = null,
    onClearLastAddedTasbeehId: () -> Unit = {},
    onOpenSmartTasbeeh: (() -> Unit)? = null,
    initialSegmentIndex: Int = 0,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(initialSegmentIndex.coerceIn(0, 2)) }
    var selectedCategoryKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedTab = AdhkarTab.entries[selectedTabIndex]

    fun openHisnCategoryFromWird(categoryKey: String) {
        selectedCategoryKey = categoryKey
        selectedTabIndex = AdhkarTab.ATHKAR.ordinal
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("adhkar_wird_screen"),
    ) {
        // Hide top segmented switcher when deep inside a focused category reader so user has maximum reading space
        if (!(selectedTab == AdhkarTab.ATHKAR && selectedCategoryKey != null)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                AdhkarTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        shape = SegmentedButtonDefaults.itemShape(index, AdhkarTab.entries.size),
                        modifier = Modifier.testTag("adhkar_segment_${tab.name.lowercase()}"),
                    ) {
                        Text(
                            text = tab.labelAr,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            AdhkarTab.ATHKAR -> HisnAdhkarPane(
                document = hisnDocument,
                loadError = hisnLoadError,
                todayProgress = todayAthkarProgress,
                favoriteIds = hisnFavoriteIds,
                hapticEnabled = hapticEnabled,
                selectedCategoryKey = selectedCategoryKey,
                onSelectCategory = { selectedCategoryKey = it },
                onSaveDhikrProgress = onSaveHisnDhikrProgress,
                onToggleFavorite = onToggleHisnFavorite,
                onResetCategory = onResetHisnCategory,
                onRetryLoad = onRetryLoadHisn,
            )

            AdhkarTab.WIRD -> MyDailyWirdPane(
                hisnDocument = hisnDocument,
                todayDateIso = todayDateIso,
                morningEveningSummary = morningEveningWirdSummary,
                todayAthkarProgress = todayAthkarProgress,
                wirdItems = dailyWirdItems,
                todayLogs = todayWirdLogs,
                streakCount = wirdStreakCount,
                completionPercent = todayWirdCompletionPercent,
                hapticEnabled = hapticEnabled,
                onOpenHisnCategory = ::openHisnCategoryFromWird,
                onUpdateProgress = onUpdateWirdProgress,
                onAddWird = onAddDailyWird,
                onDeleteWird = onDeleteDailyWird,
            )

            AdhkarTab.TASBEEH -> TasbeehScreen(
                items = tasbeehItems,
                todayTotalCount = todayTasbeehTotal,
                recentLogs = tasbeehRecentLogs,
                hapticEnabled = hapticEnabled,
                onToggleHaptic = onToggleHaptic,
                onIncrement = { item -> onIncrementTasbeeh(item) {} },
                onReset = onResetTasbeeh,
                onUpdateTarget = onUpdateTasbeehTarget,
                onAddCustomPhrase = onAddCustomTasbeeh,
                onDeleteCustomPhrase = onDeleteCustomTasbeeh,
                lastAddedItemId = lastAddedTasbeehId,
                onClearLastAddedItem = onClearLastAddedTasbeehId,
                onIncrementWithResult = onIncrementTasbeeh,
                onOpenSmartTasbeeh = onOpenSmartTasbeeh,
            )
        }
    }
}

/**
 * "وردي اليومي" screen:
 * Displays what the user has completed today from Morning & Evening Adhkar (Hisn Al-Muslim),
 * allows expanding the detailed list of completed/remaining adhkar and jumping directly to continue,
 * and preserves the user's existing personal custom daily wird items below.
 */
@Composable
fun MyDailyWirdPane(
    hisnDocument: HisnAlMuslimDocument?,
    todayDateIso: String,
    morningEveningSummary: DailyMorningEveningWirdSummary,
    todayAthkarProgress: List<AthkarProgressEntity>,
    wirdItems: List<DailyWird>,
    todayLogs: List<WirdDailyLogEntity>,
    streakCount: Int,
    completionPercent: Int,
    hapticEnabled: Boolean,
    onOpenHisnCategory: (String) -> Unit,
    onUpdateProgress: (Long, Int) -> Unit,
    onAddWird: (String, String, Int) -> Unit,
    onDeleteWird: (Long) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }
    var expandMorningDetails by rememberSaveable { mutableStateOf(false) }
    var expandEveningDetails by rememberSaveable { mutableStateOf(false) }
    val logsByItemId = remember(todayLogs) { todayLogs.associateBy { it.wirdItemId } }
    val athkarProgressById = remember(todayAthkarProgress) { todayAthkarProgress.associateBy { it.athkarId } }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("daily_wird_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero Card: Today's Morning & Evening Adhkar Wird Overview
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wird_morning_evening_hero"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = NoorNavySurface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "وردي اليومي من الأذكار",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NoorGoldLight,
                                )
                                Text(
                                    text = "تاريخ اليوم: $todayDateIso • أذكار الصباح والمساء",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NoorGoldLight.copy(alpha = 0.8f),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NoorGold.copy(alpha = 0.22f),
                            ) {
                                Text(
                                    text = "${morningEveningSummary.overallPercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NoorGoldLight,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("wird_overall_percent"),
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (morningEveningSummary.overallPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (morningEveningSummary.overallPercent >= 100) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                NoorGold
                            },
                            trackColor = NoorGoldLight.copy(alpha = 0.2f),
                        )

                        Text(
                            text = "أكملت اليوم ${morningEveningSummary.completedMorningAndEvening} من أصل ${morningEveningSummary.totalMorningAndEvening} ذكرًا من أذكار الصباح والمساء.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NoorGoldLight.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            // Morning Adhkar Completion Card
            item {
                MorningEveningWirdCard(
                    titleAr = "أذكار الصباح",
                    isMorning = true,
                    status = morningEveningSummary.morning,
                    category = hisnDocument?.morningCategory,
                    progressById = athkarProgressById,
                    expanded = expandMorningDetails,
                    onToggleExpand = { expandMorningDetails = !expandMorningDetails },
                    onOpenCategory = { onOpenHisnCategory(HisnAlMuslimConstants.CATEGORY_MORNING) },
                    testTagPrefix = "wird_morning",
                )
            }

            // Evening Adhkar Completion Card
            item {
                MorningEveningWirdCard(
                    titleAr = "أذكار المساء",
                    isMorning = false,
                    status = morningEveningSummary.evening,
                    category = hisnDocument?.eveningCategory,
                    progressById = athkarProgressById,
                    expanded = expandEveningDetails,
                    onToggleExpand = { expandEveningDetails = !expandEveningDetails },
                    onOpenCategory = { onOpenHisnCategory(HisnAlMuslimConstants.CATEGORY_EVENING) },
                    testTagPrefix = "wird_evening",
                )
            }

            // Other Hisn Al-Muslim categories progressed today
            if (morningEveningSummary.otherCompletedCategories.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "أقسام أخرى أنجزت منها اليوم",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            morningEveningSummary.otherCompletedCategories.forEach { status ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenHisnCategory(status.categoryKey) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = status.categoryNameAr,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${status.completedCount} / ${status.totalCount}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (status.isFullyCompleted) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            NoorGold
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Personal Custom Daily Wird Section (preserved for existing user data & Quran bookmarks)
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "أورادك المخصصة وسلسلة المداومة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "النسبة: $completionPercent% • سلسلة المداومة: $streakCount يوم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NoorGold.copy(alpha = 0.16f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = NoorGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "$streakCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_daily_wird_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("إضافة")
                        }
                    }
                }
            }

            items(wirdItems, key = { it.id }) { item ->
                val current = logsByItemId[item.id]?.completedCount ?: 0
                val progress = (current.toFloat() / item.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f)
                val completed = current >= item.targetCount

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wird_card_${item.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (completed) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.titleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (item.sourceNote.isNotBlank()) {
                                    Text(
                                        text = item.sourceNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!item.isDefault) {
                                IconButton(
                                    onClick = { onDeleteWird(item.id) },
                                    modifier = Modifier.testTag("delete_wird_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "حذف الورد",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (completed) MaterialTheme.colorScheme.tertiary else NoorGold,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$current / ${item.targetCount}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (current > 0) {
                                    IconButton(onClick = { onUpdateProgress(item.id, 0) }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "تصفير الورد")
                                    }
                                }
                                val stepAmount = if (item.targetCount >= 50) 10 else 1
                                if (stepAmount > 1 && current < item.targetCount) {
                                    OutlinedButton(
                                        onClick = {
                                            if (hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onUpdateProgress(item.id, (current + stepAmount).coerceAtMost(item.targetCount))
                                        },
                                    ) {
                                        Text("+$stepAmount")
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (hapticEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        val next = if (completed) 0 else (current + 1)
                                        onUpdateProgress(item.id, next)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("wird_increment_${item.id}"),
                                ) {
                                    Text(if (completed) "تم ✓" else "+1")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddDailyWirdDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, note, target ->
                onAddWird(title, note, target)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun MorningEveningWirdCard(
    titleAr: String,
    isMorning: Boolean,
    status: CategoryCompletionStatus,
    category: HisnCategory?,
    progressById: Map<String, AthkarProgressEntity>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenCategory: () -> Unit,
    testTagPrefix: String,
) {
    val isDone = status.isFullyCompleted
    val statusBadge = when {
        isDone -> "مكتمل اليوم ✓"
        status.completedCount > 0 -> "قيد الإكمال (${status.percent}%)"
        else -> "لم يبدأ بعد"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (isMorning) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
                        contentDescription = null,
                        tint = if (isDone) MaterialTheme.colorScheme.tertiary else NoorGold,
                        modifier = Modifier.size(24.dp),
                    )
                    Column {
                        Text(
                            text = titleAr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "أكملت ${status.completedCount} من ${status.totalCount} ذِكرًا",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("${testTagPrefix}_count_text"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDone) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                    } else {
                        NoorGold.copy(alpha = 0.15f)
                    },
                ) {
                    Text(
                        text = statusBadge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDone) MaterialTheme.colorScheme.tertiary else NoorGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (status.percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isDone) MaterialTheme.colorScheme.tertiary else NoorGold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("${testTagPrefix}_toggle_details"),
                ) {
                    Text(if (expanded) "إخفاء التفاصيل" else "عرض الأذكار المكتملة")
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Button(
                    onClick = onOpenCategory,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDone) MaterialTheme.colorScheme.tertiary else NoorNavySurface,
                        contentColor = if (isDone) MaterialTheme.colorScheme.onTertiary else NoorGoldLight,
                    ),
                    modifier = Modifier.testTag("${testTagPrefix}_open_button"),
                ) {
                    Text(
                        when {
                            isDone -> "مراجعة"
                            status.completedCount > 0 -> "متابعة"
                            else -> "ابدأ الآن"
                        },
                    )
                }
            }

            AnimatedVisibility(visible = expanded && category != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    category?.adhkar?.forEachIndexed { idx, dhikr ->
                        val done = (progressById[dhikr.uniqueId]?.completedCount ?: 0).coerceIn(0, dhikr.count)
                        val dhikrDone = done >= dhikr.count
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (dhikrDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (dhikrDone) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${idx + 1}. ${dhikr.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (dhikrDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$done/${dhikr.count}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (dhikrDone) MaterialTheme.colorScheme.tertiary else NoorGold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddDailyWirdDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("33") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة ورد يومي جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("نص الورد أو الذكر") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة أو مصدر (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter(Char::isDigit).take(4) },
                    label = { Text("العدد المستهدف يوميًا") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val target = targetText.toIntOrNull()?.coerceIn(1, 10000) ?: 33
                    if (cleanTitle.isNotEmpty()) {
                        onConfirm(cleanTitle, note.trim(), target)
                    }
                },
                enabled = title.trim().isNotEmpty(),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
