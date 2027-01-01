package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.MushafSurah
import com.example.domain.tafsir.AyahTafsirEntry
import com.example.domain.tafsir.TafsirWordAligner
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafsirBottomSheet(
    surah: MushafSurah,
    ayah: MushafAyah,
    pageNumber: Int,
    juzNumber: Int,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAddToDailyWird: () -> Unit,
    tafsirLoader: (suspend (Int, Int) -> AyahTafsirEntry?)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var isLoading by remember(surah.number, ayah.ayah, tafsirLoader) { mutableStateOf(tafsirLoader != null) }
    var tafsirEntry by remember(surah.number, ayah.ayah, tafsirLoader) { mutableStateOf<AyahTafsirEntry?>(null) }

    LaunchedEffect(surah.number, ayah.ayah, tafsirLoader) {
        if (tafsirLoader == null) {
            tafsirEntry = null
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        tafsirEntry = runCatching {
            tafsirLoader(surah.number, ayah.ayah)
        }.getOrNull()
        isLoading = false
    }

    val alignedWords = remember(tafsirEntry, surah.number, ayah.ayah, ayah.text) {
        val entry = tafsirEntry ?: return@remember emptyList()
        TafsirWordAligner.align(
            surah = surah.number,
            ayah = ayah.ayah,
            mushafAyahText = ayah.text,
            rawWords = entry.words,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("mushaf_tafsir_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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

            // Two tabs: «التفسير» و «معاني الكلمات» (hidden completely when tafsir file/entry is unavailable)
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = NoorGold, modifier = Modifier.size(26.dp))
                }
            } else if (tafsirEntry != null) {
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    indicator = { tabPositions ->
                        if (selectedTabIndex < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                                color = NoorGold,
                            )
                        }
                    },
                    modifier = Modifier.testTag("tafsir_tabs_row"),
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.TAFSIR_BOOK,
                                    contentDescription = null,
                                    size = 20.dp,
                                )
                                Text(
                                    text = stringResource(R.string.tafsir_tab_explanation),
                                    fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        },
                        modifier = Modifier.testTag("tafsir_tab_explanation"),
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        text = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.WORD_MEANING,
                                    contentDescription = null,
                                    size = 20.dp,
                                )
                                Text(
                                    text = stringResource(R.string.tafsir_tab_words),
                                    fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        },
                        modifier = Modifier.testTag("tafsir_tab_words"),
                    )
                }

                // Scrollable tab content
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (selectedTabIndex == 0) {
                        val explanation = tafsirEntry?.tafsirText.orEmpty()
                        if (explanation.isBlank()) {
                            Text(
                                text = stringResource(R.string.tafsir_unavailable),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                            )
                        } else {
                            Text(
                                text = explanation,
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .testTag("tafsir_explanation_text"),
                            )
                        }
                    } else {
                        if (alignedWords.isEmpty()) {
                            Text(
                                text = stringResource(R.string.tafsir_words_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("tafsir_words_list"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                alignedWords.forEachIndexed { index, wordItem ->
                                    HodaIslamicCardFrame(
                                        containerColor = MaterialTheme.colorScheme.background,
                                        elevation = HodaTheme.spacing.cardElevation,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = wordItem.displayWord,
                                                fontFamily = AmiriQuranFontFamily,
                                                fontSize = 18.sp,
                                                color = NoorGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(0.30f),
                                            )
                                            Text(
                                                text = wordItem.meaning,
                                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(0.70f),
                                            )
                                        }
                                    }
                                    if (index == alignedWords.lastIndex) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = HodaTheme.colors.MutedGold.copy(alpha = 0.25f))
            }

            // Ayah text card (always below the tabs)
            HodaIslamicCardFrame(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tafsir_ayah_text_card"),
                containerColor = MaterialTheme.colorScheme.background,
                elevation = HodaTheme.spacing.cardElevation,
            ) {
                Text(
                    text = MushafFormatting.formatAyahForDisplay(ayah.text, ayah.ayah),
                    fontFamily = AmiriQuranFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 20.sp,
                    lineHeight = 36.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }

            // Quick actions row (bookmark & daily wird)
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
                        .heightIn(min = 48.dp)
                        .testTag("tafsir_action_bookmark_button"),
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
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }

                Button(
                    onClick = {
                        onAddToDailyWird()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tafsir_action_wird_button"),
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
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}
