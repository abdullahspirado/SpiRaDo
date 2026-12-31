package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafDocument
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.MushafSurah
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MushafIndexSheet(
    mushaf: MushafDocument,
    currentPage: Int,
    bookmarks: List<QuranBookmarkEntity>,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onRemoveBookmark: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var surahSearch by rememberSaveable { mutableStateOf("") }
    var pageInput by rememberSaveable { mutableStateOf(currentPage.toString()) }
    var pageError by remember { mutableStateOf<String?>(null) }

    val filteredSurahs = remember(mushaf, surahSearch) {
        mushaf.searchSurahs(surahSearch)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("mushaf_index_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.TAFSIR_BOOK,
                        contentDescription = null,
                        size = 26.dp,
                    )
                    Text(
                        text = stringResource(R.string.mushaf_index_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "صفحة ${MushafFormatting.toArabicIndicDigits(currentPage)} / ${MushafFormatting.toArabicIndicDigits(MushafFormatting.TOTAL_PAGES)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = NoorGold,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    0 to stringResource(R.string.mushaf_tab_surahs),
                    1 to stringResource(R.string.mushaf_tab_juz),
                    2 to stringResource(R.string.mushaf_tab_page),
                    3 to "${stringResource(R.string.mushaf_tab_bookmarks)} (${bookmarks.size})",
                )
                tabs.forEachIndexed { idx, (tabId, label) ->
                    SegmentedButton(
                        selected = selectedTab == tabId,
                        onClick = { selectedTab = tabId },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("mushaf_index_tab_$tabId"),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    OutlinedTextField(
                        value = surahSearch,
                        onValueChange = { surahSearch = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mushaf_surah_search_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = {
                            Text(text = stringResource(R.string.quran_search_hint))
                        },
                        leadingIcon = {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.SEARCH,
                                contentDescription = null,
                                size = 20.dp,
                            )
                        },
                        trailingIcon = {
                            if (surahSearch.isNotEmpty()) {
                                IconButton(onClick = { surahSearch = "" }) {
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.CLOSE,
                                        contentDescription = stringResource(R.string.cd_search_clear),
                                        size = 20.dp,
                                    )
                                }
                            }
                        },
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("mushaf_index_surah_list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredSurahs, key = { it.number }) { surah ->
                            HodaIslamicCardFrame(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mushaf_index_surah_${surah.number}"),
                                containerColor = MaterialTheme.colorScheme.background,
                                elevation = HodaTheme.spacing.cardElevation,
                                onClick = {
                                    onJumpToPage(surah.startPage)
                                    onDismiss()
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(NoorNavySurface),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = MushafFormatting.toArabicIndicDigits(surah.number),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NoorGoldLight,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "سورة ${surah.nameAr}",
                                            fontFamily = AmiriQuranFontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Normal,
                                        )
                                        Text(
                                            text = "${surah.revelationTypeAr} • ${MushafFormatting.toArabicIndicDigits(surah.ayahCount)} آية • ${surah.nameEn}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "ص ${MushafFormatting.toArabicIndicDigits(surah.startPage)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NoorGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("mushaf_index_juz_list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(mushaf.juzEntries, key = { it.juz }) { entry ->
                            HodaIslamicCardFrame(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mushaf_index_juz_${entry.juz}"),
                                containerColor = MaterialTheme.colorScheme.background,
                                elevation = HodaTheme.spacing.cardElevation,
                                onClick = {
                                    onJumpToPage(entry.startPage)
                                    onDismiss()
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(NoorNavySurface),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = MushafFormatting.toArabicIndicDigits(entry.juz),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NoorGoldLight,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "الجزء ${MushafFormatting.toArabicIndicDigits(entry.juz)}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "يبدأ من سورة ${entry.startSurahNameAr} — آية ${MushafFormatting.toArabicIndicDigits(entry.startAyah)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "ص ${MushafFormatting.toArabicIndicDigits(entry.startPage)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NoorGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val tryJump = {
                        val parsed = MushafFormatting.normalizeDigits(pageInput.trim()).toIntOrNull()
                        if (parsed != null && parsed in 1..MushafFormatting.TOTAL_PAGES) {
                            pageError = null
                            onJumpToPage(parsed)
                            onDismiss()
                        } else {
                            pageError = "أدخل رقم صفحة صحيحًا بين ١ و ٦٠٤"
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.mushaf_jump_page_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = pageInput,
                            onValueChange = {
                                pageInput = it
                                pageError = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mushaf_page_number_input"),
                            singleLine = true,
                            isError = pageError != null,
                            supportingText = pageError?.let { err -> { Text(err) } },
                            label = { Text(stringResource(R.string.mushaf_page_input_label)) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(onGo = { tryJump() }),
                            shape = RoundedCornerShape(14.dp),
                        )
                        Button(
                            onClick = tryJump,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("mushaf_jump_page_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NoorNavySurface,
                                contentColor = NoorGoldLight,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.mushaf_jump_button),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        HorizontalDivider()

                        Text(
                            text = stringResource(R.string.mushaf_quick_pages_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(1, 2, 50, 100, 200, 293, 300, 400, 500, 582, 604).forEach { quickPage ->
                                AssistChip(
                                    onClick = {
                                        onJumpToPage(quickPage)
                                        onDismiss()
                                    },
                                    modifier = Modifier.testTag("mushaf_quick_page_$quickPage"),
                                    label = {
                                        Text("ص ${MushafFormatting.toArabicIndicDigits(quickPage)}")
                                    },
                                )
                            }
                        }
                    }
                }

                3 -> {
                    if (bookmarks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.mushaf_empty_bookmarks),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("mushaf_index_bookmarks_list"),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(bookmarks, key = { it.id }) { bookmark ->
                                val surahName = mushaf.surahByNumber(bookmark.surahNumber)?.nameAr
                                    ?: "سورة ${bookmark.surahNumber}"
                                HodaIslamicCardFrame(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mushaf_bookmark_item_${bookmark.surahNumber}_${bookmark.ayahNumber}"),
                                    containerColor = MaterialTheme.colorScheme.background,
                                    elevation = HodaTheme.spacing.cardElevation,
                                    onClick = {
                                        onJumpToPage(bookmark.pageNumber.coerceIn(1, MushafFormatting.TOTAL_PAGES))
                                        onDismiss()
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "سورة $surahName — آية ${MushafFormatting.toArabicIndicDigits(bookmark.ayahNumber)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "صفحة ${MushafFormatting.toArabicIndicDigits(bookmark.pageNumber)} • الجزء ${MushafFormatting.toArabicIndicDigits(bookmark.juzNumber)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NoorGold,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveBookmark(bookmark.id) },
                                            modifier = Modifier.testTag("mushaf_delete_bookmark_${bookmark.id}"),
                                        ) {
                                            HodaAssetIcon(
                                                assetName = Hoda3DIcons.CLOSE,
                                                contentDescription = stringResource(R.string.quran_remove_bookmark),
                                                size = 20.dp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafAyahActionSheet(
    surah: MushafSurah,
    ayah: MushafAyah,
    pageNumber: Int,
    juzNumber: Int,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAddToDailyWird: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("mushaf_ayah_action_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "سورة ${surah.nameAr} • آية ${MushafFormatting.toArabicIndicDigits(ayah.ayah)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = NoorGold,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "ص ${MushafFormatting.toArabicIndicDigits(pageNumber)} • ج ${MushafFormatting.toArabicIndicDigits(juzNumber)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HodaIslamicCardFrame(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.background,
                elevation = HodaTheme.spacing.cardElevation,
            ) {
                Text(
                    text = MushafFormatting.formatAyahForDisplay(ayah.text, ayah.ayah),
                    fontFamily = AmiriQuranFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 21.sp,
                    lineHeight = 38.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onToggleBookmark()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("mushaf_action_bookmark_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NoorGold),
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.BOOKMARK,
                        contentDescription = null,
                        size = 20.dp,
                        modifier = Modifier.alpha(if (isBookmarked) 1f else 0.72f),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(
                            if (isBookmarked) R.string.quran_remove_bookmark else R.string.quran_bookmark_verse,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = {
                        onAddToDailyWird()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("mushaf_action_wird_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.WIRD_LIST,
                        contentDescription = null,
                        size = 20.dp,
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.mushaf_add_to_my_wird),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
