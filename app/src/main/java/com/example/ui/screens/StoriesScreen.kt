package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.stories.StoriesCatalog
import com.example.domain.stories.StoryItem
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme

@Composable
fun StoriesScreen(
    catalog: StoriesCatalog?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit = {},
    onOpenVideoUrl: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedStoryId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedStory = remember(catalog, selectedStoryId) {
        val targetId = selectedStoryId ?: return@remember null
        catalog?.items?.firstOrNull { it.id == targetId }
    }

    BackHandler {
        if (selectedStory != null) {
            selectedStoryId = null
        } else {
            onBack()
        }
    }

    val openExternalVideo: (String) -> Unit = { url ->
        if (onOpenVideoUrl != null) {
            onOpenVideoUrl(url)
        } else {
            openStoryVideoExternally(context, url)
        }
    }

    if (selectedStory != null) {
        StoryDetailContent(
            story = selectedStory,
            onBack = { selectedStoryId = null },
            onWatchVideo = openExternalVideo,
        )
    } else {
        StoriesListContent(
            catalog = catalog,
            isLoading = isLoading,
            selectedTabIndex = selectedTabIndex,
            onSelectTab = { selectedTabIndex = it },
            onSelectStory = { selectedStoryId = it.id },
            onBack = onBack,
            onRetry = onRetry,
        )
    }
}

@Composable
private fun StoriesListContent(
    catalog: StoriesCatalog?,
    isLoading: Boolean,
    selectedTabIndex: Int,
    onSelectTab: (Int) -> Unit,
    onSelectStory: (StoryItem) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val prophets = remember(catalog) { catalog?.prophets().orEmpty() }
    val companionGroups = remember(catalog) { catalog?.companionsByGroup().orEmpty() }

    val tabTitles = listOf(
        stringResource(R.string.stories_tab_prophets),
        stringResource(R.string.stories_tab_companions),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("stories_screen"),
    ) {
        StoriesTopHeader(
            title = stringResource(R.string.stories_screen_title),
            onBack = onBack,
        )

        TabRow(
            selectedTabIndex = selectedTabIndex.coerceIn(0, 1),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                val index = selectedTabIndex.coerceIn(0, tabPositions.lastIndex)
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[index]),
                    color = HodaTheme.colors.MutedGold,
                    height = 2.5.dp,
                )
            },
            divider = {
                HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.35f))
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            tabTitles.forEachIndexed { index, title ->
                val isSelected = selectedTabIndex == index
                Tab(
                    selected = isSelected,
                    onClick = { onSelectTab(index) },
                    modifier = Modifier.testTag(
                        if (index == 0) "stories_tab_prophets" else "stories_tab_companions",
                    ),
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(spacing.xl),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = HodaTheme.colors.MutedGold)
                        Spacer(modifier = Modifier.height(spacing.md))
                        Text(
                            text = stringResource(R.string.stories_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                catalog == null || catalog.items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(spacing.xl),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.stories_empty_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(spacing.md))
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HodaTheme.colors.PrimaryEmerald,
                                contentColor = HodaTheme.colors.OnEmerald,
                            ),
                        ) {
                            Text(text = stringResource(R.string.stories_retry_button))
                        }
                    }
                }

                selectedTabIndex == 0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = spacing.xxl * 28)
                            .testTag("stories_prophets_list"),
                        contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        items(prophets, key = { it.id }) { story ->
                            StoryListCard(
                                story = story,
                                onClick = { onSelectStory(story) },
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = spacing.xxl * 28)
                            .testTag("stories_companions_list"),
                        contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        companionGroups.forEach { (groupName, groupStories) ->
                            item(key = "group_header_$groupName") {
                                StoryGroupHeader(title = groupName)
                            }
                            items(groupStories, key = { it.id }) { story ->
                                StoryListCard(
                                    story = story,
                                    onClick = { onSelectStory(story) },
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
private fun StoriesTopHeader(
    title: String,
    onBack: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("stories_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.cd_stories_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.45f))
        }
    }
}

@Composable
private fun StoryGroupHeader(title: String) {
    val spacing = HodaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.sm, bottom = spacing.xs)
            .testTag("stories_group_header_$title"),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        HodaOrnamentDivider(
            color = HodaTheme.colors.MutedGold.copy(alpha = 0.45f),
            diamondColor = HodaTheme.colors.MutedGold,
        )
    }
}

@Composable
private fun StoryListCard(
    story: StoryItem,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("story_card_${story.id}"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(HodaTheme.shapes.iconBox)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = story.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (story.title.isNotBlank()) {
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = HodaTheme.colors.MutedGoldDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (story.summary.isNotBlank()) {
                    Text(
                        text = story.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StoryDetailContent(
    story: StoryItem,
    onBack: () -> Unit,
    onWatchVideo: (String) -> Unit,
) {
    val spacing = HodaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("story_detail_screen"),
    ) {
        StoriesTopHeader(
            title = story.name,
            onBack = onBack,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = spacing.xxl * 28)
                    .testTag("story_detail_list"),
                contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                item(key = "detail_hero") {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = HodaTheme.colors.PrimaryEmerald,
                        isOnDarkSurface = true,
                        elevation = spacing.heroElevation,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = story.name,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = HodaTheme.colors.OnEmerald,
                                textAlign = TextAlign.Center,
                            )
                            if (story.title.isNotBlank()) {
                                HodaOrnamentDivider(
                                    color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f),
                                    diamondColor = HodaTheme.colors.MutedGold,
                                    horizontalPadding = spacing.xxl,
                                )
                                Text(
                                    text = story.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = HodaTheme.colors.HeroCountdownGold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                if (story.paragraphs.isNotEmpty()) {
                    item(key = "detail_paragraphs") {
                        HodaIslamicCardFrame(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            elevation = spacing.cardElevation,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                story.paragraphs.forEach { paragraph ->
                                    Text(
                                        text = paragraph,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            lineHeight = 28.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                if (story.hasQuranSection) {
                    item(key = "detail_quran") {
                        StoryReferenceSectionCard(
                            title = stringResource(R.string.stories_section_quran),
                            testTag = "story_section_quran",
                        ) {
                            if (story.quranSurahs.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.stories_quran_surahs_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = story.quranSurahs.joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (story.ayahs.isNotEmpty()) {
                                if (story.quranSurahs.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(spacing.xs))
                                }
                                Text(
                                    text = stringResource(R.string.stories_quran_ayahs_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                story.ayahs.forEach { ayahRef ->
                                    StoryBulletRow(text = ayahRef)
                                }
                            }
                        }
                    }
                }

                if (story.hasHadithSection) {
                    item(key = "detail_hadith") {
                        StoryReferenceSectionCard(
                            title = stringResource(R.string.stories_section_hadith),
                            testTag = "story_section_hadith",
                        ) {
                            story.hadith.forEach { ref ->
                                StoryBulletRow(text = ref)
                            }
                        }
                    }
                }

                if (story.hasSiraSection) {
                    item(key = "detail_sira") {
                        StoryReferenceSectionCard(
                            title = stringResource(R.string.stories_section_sira),
                            testTag = "story_section_sira",
                        ) {
                            story.sira.forEach { ref ->
                                StoryBulletRow(text = ref)
                            }
                        }
                    }
                }

                if (story.hasLessonsSection) {
                    item(key = "detail_lessons") {
                        StoryReferenceSectionCard(
                            title = stringResource(R.string.stories_section_lessons),
                            testTag = "story_section_lessons",
                        ) {
                            story.lessons.forEach { lesson ->
                                StoryBulletRow(text = lesson)
                            }
                        }
                    }
                }

                if (story.hasDeathSection) {
                    item(key = "detail_death") {
                        StoryReferenceSectionCard(
                            title = stringResource(R.string.stories_section_death),
                            testTag = "story_section_death",
                        ) {
                            Text(
                                text = story.death.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                if (story.hasVideoUrl) {
                    item(key = "detail_video_button") {
                        Button(
                            onClick = { onWatchVideo(story.video!!.url) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("story_watch_video_button"),
                            shape = HodaTheme.shapes.card,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HodaTheme.colors.PrimaryEmerald,
                                contentColor = HodaTheme.colors.OnEmerald,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = HodaTheme.colors.HeroCountdownGold,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.size(spacing.sm))
                            Text(
                                text = stringResource(R.string.stories_watch_video_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                item(key = "detail_bottom_spacer") {
                    Spacer(modifier = Modifier.height(spacing.md))
                }
            }
        }
    }
}

@Composable
private fun StoryReferenceSectionCard(
    title: String,
    testTag: String,
    content: @Composable () -> Unit,
) {
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.35f))
            content()
        }
    }
}

@Composable
private fun StoryBulletRow(text: String) {
    val spacing = HodaTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 9.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(HodaTheme.colors.MutedGold),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun openStoryVideoExternally(
    context: Context,
    url: String,
) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(
            context,
            context.getString(R.string.stories_video_open_error),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
