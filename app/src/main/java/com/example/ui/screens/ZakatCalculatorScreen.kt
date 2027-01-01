package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.zakat.ZakatCalculationResult
import com.example.domain.zakat.ZakatCalculator
import com.example.domain.zakat.ZakatInput
import com.example.domain.zakat.ZakatResultStatus
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme
import java.math.BigDecimal

/**
 * Standalone, 100% offline Zakat Calculator screen ("حاسبة الزكاة").
 *
 * Privacy guarantee: All financial inputs live strictly in transient in-memory Compose state;
 * nothing is ever persisted to Room, DataStore, or transmitted over any network.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakatCalculatorScreen(
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    // Transient UI state ONLY — zero financial persistence
    var goldPriceText by remember { mutableStateOf("") }
    var cashText by remember { mutableStateOf("") }
    var goldGramsText by remember { mutableStateOf("") }
    var silverText by remember { mutableStateOf("") }
    var debtsText by remember { mutableStateOf("") }
    var hawlCompleted by remember { mutableStateOf(true) }

    val result = remember(
        goldPriceText,
        cashText,
        goldGramsText,
        silverText,
        debtsText,
        hawlCompleted,
    ) {
        ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = ZakatCalculator.parseAmount(goldPriceText),
                cashAndSavings = ZakatCalculator.parseAmount(cashText),
                goldGrams = ZakatCalculator.parseAmount(goldGramsText),
                silverValue = ZakatCalculator.parseAmount(silverText),
                debtsDueWithinYear = ZakatCalculator.parseAmount(debtsText),
                hawlCompleted = hawlCompleted,
            ),
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.ZAKAT_SCALE,
                            contentDescription = null,
                            size = 32.dp,
                        )
                        Text(
                            text = stringResource(R.string.zakat_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("zakat_back_button"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.BACK_ARROW,
                            contentDescription = stringResource(R.string.cd_zakat_back),
                            size = 26.dp,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("zakat_screen_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Offline & zero-storage privacy notice
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        elevation = HodaTheme.spacing.cardElevation,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.LOCK,
                                contentDescription = null,
                                size = 24.dp,
                            )
                            Text(
                                text = stringResource(R.string.zakat_privacy_badge),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                // Section 1: 24K gold price & live Nisab (85g)
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        elevation = HodaTheme.spacing.cardElevation,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.COIN,
                                    contentDescription = null,
                                    size = 26.dp,
                                )
                                Text(
                                    text = stringResource(R.string.zakat_gold_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            OutlinedTextField(
                                value = goldPriceText,
                                onValueChange = { goldPriceText = sanitizeNumericInput(it) },
                                label = { Text(stringResource(R.string.zakat_gold_price_label)) },
                                placeholder = { Text(stringResource(R.string.zakat_gold_price_hint)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zakat_gold_price_input"),
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = HodaTheme.colors.PrimaryEmerald,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.zakat_nisab_formula),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NoorGoldLight.copy(alpha = 0.85f),
                                    )
                                    Text(
                                        text = if (result.nisabValue > BigDecimal.ZERO) {
                                            "النصاب الحالي: ${ZakatCalculator.formatMoney(result.nisabValue)}"
                                        } else {
                                            "النصاب الحالي: —"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = HodaTheme.colors.OnEmerald,
                                        modifier = Modifier.testTag("zakat_nisab_preview"),
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: Assets & Debts
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        elevation = HodaTheme.spacing.cardElevation,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.COIN,
                                    contentDescription = null,
                                    size = 26.dp,
                                )
                                Text(
                                    text = stringResource(R.string.zakat_wealth_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            OutlinedTextField(
                                value = cashText,
                                onValueChange = { cashText = sanitizeNumericInput(it) },
                                label = { Text(stringResource(R.string.zakat_cash_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zakat_cash_input"),
                            )
                            OutlinedTextField(
                                value = goldGramsText,
                                onValueChange = { goldGramsText = sanitizeNumericInput(it) },
                                label = { Text(stringResource(R.string.zakat_gold_grams_label)) },
                                supportingText = if (result.goldValue > BigDecimal.ZERO) {
                                    {
                                        Text(
                                            text = "القيمة المحسوبة: ${ZakatCalculator.formatMoney(result.goldValue)}",
                                        )
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zakat_gold_grams_input"),
                            )
                            OutlinedTextField(
                                value = silverText,
                                onValueChange = { silverText = sanitizeNumericInput(it) },
                                label = { Text(stringResource(R.string.zakat_silver_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zakat_silver_input"),
                            )
                            OutlinedTextField(
                                value = debtsText,
                                onValueChange = { debtsText = sanitizeNumericInput(it) },
                                label = { Text(stringResource(R.string.zakat_debts_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zakat_debts_input"),
                            )
                        }
                    }
                }

                // Section 3: Hawl Question
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        elevation = HodaTheme.spacing.cardElevation,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CRESCENT,
                                    contentDescription = null,
                                    size = 24.dp,
                                )
                                Text(
                                    text = stringResource(R.string.zakat_hawl_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = stringResource(R.string.zakat_hawl_question),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("zakat_hawl_question_text"),
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = hawlCompleted,
                                    onClick = { hawlCompleted = true },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    modifier = Modifier.testTag("zakat_hawl_yes"),
                                ) {
                                    Text(stringResource(R.string.zakat_yes))
                                }
                                SegmentedButton(
                                    selected = !hawlCompleted,
                                    onClick = { hawlCompleted = false },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    modifier = Modifier.testTag("zakat_hawl_no"),
                                ) {
                                    Text(stringResource(R.string.zakat_no))
                                }
                            }
                        }
                    }
                }

                // Section 4: Exact Step-by-Step Result Card
                item {
                    ZakatResultCard(result = result)
                }

                // Reset transient inputs button
                item {
                    OutlinedButton(
                        onClick = {
                            goldPriceText = ""
                            cashText = ""
                            goldGramsText = ""
                            silverText = ""
                            debtsText = ""
                            hawlCompleted = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("zakat_clear_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.RESET,
                            contentDescription = null,
                            size = 20.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.zakat_clear_button))
                    }
                }

                // Bottom Scholar Disclaimer (exact verbatim text)
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        elevation = HodaTheme.spacing.cardElevation,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.INFO,
                                contentDescription = null,
                                size = 22.dp,
                            )
                            Text(
                                text = stringResource(R.string.zakat_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("zakat_disclaimer_text"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZakatResultCard(
    result: ZakatCalculationResult,
) {
    val isDue = result.status == ZakatResultStatus.ZAKAT_DUE
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zakat_result_card"),
        containerColor = if (isDue) HodaTheme.colors.PrimaryEmerald else MaterialTheme.colorScheme.surface,
        isOnDarkSurface = isDue || HodaTheme.isDark,
        elevation = if (isDue) 10.dp else HodaTheme.spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HodaAssetIcon(
                    assetName = when (result.status) {
                        ZakatResultStatus.ZAKAT_DUE -> Hoda3DIcons.CHECK
                        ZakatResultStatus.HAWL_NOT_COMPLETED -> Hoda3DIcons.HISTORY_CLOCK
                        else -> Hoda3DIcons.ZAKAT_SCALE
                    },
                    contentDescription = null,
                    size = 28.dp,
                )
                Text(
                    text = stringResource(R.string.zakat_result_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isDue) HodaTheme.colors.OnEmerald else MaterialTheme.colorScheme.onSurface,
                )
            }

            when (result.status) {
                ZakatResultStatus.MISSING_GOLD_PRICE -> {
                    Text(
                        text = stringResource(R.string.zakat_enter_gold_price_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("zakat_missing_price_text"),
                    )
                }

                ZakatResultStatus.HAWL_NOT_COMPLETED -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.zakat_hawl_not_met),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(14.dp)
                                .testTag("zakat_hawl_not_met_text"),
                        )
                    }
                    ZakatBreakdownRows(result = result, onDarkSurface = false)
                }

                ZakatResultStatus.BELOW_NISAB -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.zakat_below_nisab),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(14.dp)
                                .testTag("zakat_below_nisab_text"),
                        )
                    }
                    ZakatBreakdownRows(result = result, onDarkSurface = false)
                }

                ZakatResultStatus.ZAKAT_DUE -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = HodaTheme.colors.MutedGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, HodaTheme.colors.MutedGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.zakat_due_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = NoorGoldLight,
                            )
                            Text(
                                text = ZakatCalculator.formatMoney(result.zakatDue),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = HodaTheme.colors.OnEmerald,
                                modifier = Modifier.testTag("zakat_final_amount_text"),
                            )
                        }
                    }
                    ZakatBreakdownRows(result = result, onDarkSurface = true)
                }
            }
        }
    }
}

@Composable
private fun ZakatBreakdownRows(
    result: ZakatCalculationResult,
    onDarkSurface: Boolean,
) {
    val labelColor = if (onDarkSurface) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = if (onDarkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val dividerColor = if (onDarkSurface) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = dividerColor)
        if (result.cashAndSavings > BigDecimal.ZERO) {
            BreakdownRow(
                label = stringResource(R.string.zakat_step_cash),
                value = ZakatCalculator.formatMoney(result.cashAndSavings),
                labelColor = labelColor,
                valueColor = valueColor,
            )
        }
        if (result.goldValue > BigDecimal.ZERO) {
            BreakdownRow(
                label = "${stringResource(R.string.zakat_step_gold)} (${result.goldGrams.stripTrailingZeros().toPlainString()} جم)",
                value = ZakatCalculator.formatMoney(result.goldValue),
                labelColor = labelColor,
                valueColor = valueColor,
            )
        }
        if (result.silverValue > BigDecimal.ZERO) {
            BreakdownRow(
                label = stringResource(R.string.zakat_step_silver),
                value = ZakatCalculator.formatMoney(result.silverValue),
                labelColor = labelColor,
                valueColor = valueColor,
            )
        }
        BreakdownRow(
            label = stringResource(R.string.zakat_step_total),
            value = ZakatCalculator.formatMoney(result.totalAssets),
            labelColor = labelColor,
            valueColor = valueColor,
            bold = true,
            valueTag = "zakat_total_assets_text",
        )
        BreakdownRow(
            label = stringResource(R.string.zakat_step_debts),
            value = "- ${ZakatCalculator.formatMoney(result.debtsDeducted)}",
            labelColor = labelColor,
            valueColor = valueColor,
            valueTag = "zakat_debts_text",
        )
        HorizontalDivider(color = dividerColor)
        BreakdownRow(
            label = stringResource(R.string.zakat_step_net),
            value = ZakatCalculator.formatMoney(result.netWealth),
            labelColor = if (onDarkSurface) NoorGoldLight else MaterialTheme.colorScheme.onSurface,
            valueColor = if (onDarkSurface) NoorGoldLight else MaterialTheme.colorScheme.onSurface,
            bold = true,
            valueTag = "zakat_net_wealth_text",
        )
        BreakdownRow(
            label = stringResource(R.string.zakat_step_nisab),
            value = ZakatCalculator.formatMoney(result.nisabValue),
            labelColor = labelColor,
            valueColor = valueColor,
            valueTag = "zakat_nisab_result_text",
        )
        if (result.status == ZakatResultStatus.ZAKAT_DUE) {
            HorizontalDivider(color = dividerColor)
            BreakdownRow(
                label = stringResource(R.string.zakat_step_final),
                value = ZakatCalculator.formatMoney(result.zakatDue),
                labelColor = NoorGoldLight,
                valueColor = Color.White,
                bold = true,
            )
        }
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    bold: Boolean = false,
    valueTag: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = labelColor,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
            modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier,
        )
    }
}

private fun sanitizeNumericInput(raw: String): String {
    var hasDecimalPoint = false
    return buildString(raw.length) {
        for (ch in raw) {
            when {
                ch in '0'..'9' || ch in '٠'..'٩' || ch in '۰'..'۹' -> append(ch)
                (ch == '.' || ch == '٫' || ch == ',') && !hasDecimalPoint -> {
                    hasDecimalPoint = true
                    append('.')
                }
            }
        }
    }
}
