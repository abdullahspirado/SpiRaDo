package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.navigation.NoorTab
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaTheme

/**
 * Slim cream 5-item bottom navigation bar styled strictly with [HodaTheme]:
 * - Thin calm gold hairline along the top edge.
 * - Selected icon uses calm gold (#C5A45D) inside a delicate gold-tinted pill; label adapts for contrast.
 * - Inactive items use calm muted gray ink.
 * - Respects [WindowInsets.navigationBars] and keeps >= 48.dp touch targets on every tab.
 */
@Composable
fun HodaBottomNavigationBar(
    isTabSelected: (NoorTab) -> Boolean,
    onSelectTab: (NoorTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HodaTheme.spacing
    val isDark = HodaTheme.isDark
    val selectedIconColor = HodaTheme.colors.MutedGold
    val selectedLabelColor = if (isDark) HodaTheme.colors.MutedGoldSoft else HodaTheme.colors.MutedGoldDeep
    val unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hoda_bottom_nav_bar"),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = spacing.none,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            HodaGoldHairline(
                color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f),
                thickness = spacing.hairline,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spacing.bottomBarHeight)
                    .padding(horizontal = spacing.xs, vertical = spacing.xs),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoorTab.entries.forEach { tab ->
                    val selected = isTabSelected(tab)
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconTint = if (selected) selectedIconColor else unselectedColor
                    val labelColor = if (selected) selectedLabelColor else unselectedColor

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(HodaTheme.shapes.capsule)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                role = Role.Tab,
                                onClick = { onSelectTab(tab) },
                            )
                            .padding(vertical = spacing.xs)
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(HodaTheme.shapes.capsule)
                                .background(
                                    if (selected) {
                                        HodaTheme.colors.MutedGold.copy(alpha = if (isDark) 0.16f else 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.background
                                    },
                                )
                                .padding(horizontal = spacing.lg, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = iconTint,
                                modifier = Modifier.size(spacing.xl),
                            )
                        }
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}
