package com.example.domain.zakat

import java.math.BigDecimal
import java.math.RoundingMode

data class ZakatInput(
    /** Price of 1 gram of 24K gold entered by the user (offline). */
    val goldPricePerGram24k: BigDecimal,
    /** Cash and bank/liquid savings. */
    val cashAndSavings: BigDecimal = BigDecimal.ZERO,
    /** Optional saved gold weight in grams (valued at 24K gram price). */
    val goldGrams: BigDecimal = BigDecimal.ZERO,
    /** Optional monetary value of saved silver. */
    val silverValue: BigDecimal = BigDecimal.ZERO,
    /** Debts due within the year (deducted from total wealth). */
    val debtsDueWithinYear: BigDecimal = BigDecimal.ZERO,
    /** Whether a full Hijri year (Hawl) has elapsed on this wealth. */
    val hawlCompleted: Boolean = true,
)

enum class ZakatResultStatus {
    /** Waiting for a positive 24K gold gram price to compute Nisab. */
    MISSING_GOLD_PRICE,

    /** Full Hijri year (Hawl) has not yet elapsed — no Zakat due yet. */
    HAWL_NOT_COMPLETED,

    /** Net wealth (total - debts) is below the 85g 24K gold Nisab — no Zakat due. */
    BELOW_NISAB,

    /** Net wealth reached Nisab and Hawl elapsed — Zakat of exactly 2.5% (1/40) is due. */
    ZAKAT_DUE,
}

data class ZakatCalculationResult(
    val status: ZakatResultStatus,
    val goldPricePerGram24k: BigDecimal,
    val nisabValue: BigDecimal,
    val cashAndSavings: BigDecimal,
    val goldGrams: BigDecimal,
    val goldValue: BigDecimal,
    val silverValue: BigDecimal,
    val totalAssets: BigDecimal,
    val debtsDeducted: BigDecimal,
    val netWealth: BigDecimal,
    val zakatDue: BigDecimal,
)

/**
 * Offline, exact-precision Zakat calculator using BigDecimal arithmetic.
 *
 * Rules:
 * - Nisab = 85 grams of 24K gold × user-entered price per gram.
 * - Total wealth = cash/savings + (gold grams × price per gram) + silver value.
 * - Net wealth = Total wealth - debts due within the year.
 * - If Hawl (full Hijri year) is NOT completed -> Zakat = 0.
 * - If Net wealth < Nisab -> Zakat = 0.
 * - If Net wealth >= Nisab AND Hawl completed -> Zakat = 2.5% (exact quarter of a tenth = 0.025) of Net wealth.
 *
 * Performs zero storage or transmission of any financial inputs.
 */
object ZakatCalculator {
    val NISAB_GOLD_GRAMS: BigDecimal = BigDecimal("85")
    val ZAKAT_RATE: BigDecimal = BigDecimal("0.025")

    fun calculate(input: ZakatInput): ZakatCalculationResult {
        val goldPrice = input.goldPricePerGram24k.coerceAtLeastZero()
        val cash = input.cashAndSavings.coerceAtLeastZero()
        val goldGrams = input.goldGrams.coerceAtLeastZero()
        val silver = input.silverValue.coerceAtLeastZero()
        val debts = input.debtsDueWithinYear.coerceAtLeastZero()

        val nisab = goldPrice.multiply(NISAB_GOLD_GRAMS).setScale(2, RoundingMode.HALF_UP)
        val goldValue = goldGrams.multiply(goldPrice).setScale(2, RoundingMode.HALF_UP)
        val totalAssets = cash.add(goldValue).add(silver).setScale(2, RoundingMode.HALF_UP)
        val netWealth = totalAssets.subtract(debts).setScale(2, RoundingMode.HALF_UP)

        if (goldPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return ZakatCalculationResult(
                status = ZakatResultStatus.MISSING_GOLD_PRICE,
                goldPricePerGram24k = goldPrice.setScale(2, RoundingMode.HALF_UP),
                nisabValue = BigDecimal.ZERO.setScale(2),
                cashAndSavings = cash.setScale(2, RoundingMode.HALF_UP),
                goldGrams = goldGrams,
                goldValue = BigDecimal.ZERO.setScale(2),
                silverValue = silver.setScale(2, RoundingMode.HALF_UP),
                totalAssets = totalAssets,
                debtsDeducted = debts.setScale(2, RoundingMode.HALF_UP),
                netWealth = netWealth,
                zakatDue = BigDecimal.ZERO.setScale(2),
            )
        }

        if (!input.hawlCompleted) {
            return ZakatCalculationResult(
                status = ZakatResultStatus.HAWL_NOT_COMPLETED,
                goldPricePerGram24k = goldPrice.setScale(2, RoundingMode.HALF_UP),
                nisabValue = nisab,
                cashAndSavings = cash.setScale(2, RoundingMode.HALF_UP),
                goldGrams = goldGrams,
                goldValue = goldValue,
                silverValue = silver.setScale(2, RoundingMode.HALF_UP),
                totalAssets = totalAssets,
                debtsDeducted = debts.setScale(2, RoundingMode.HALF_UP),
                netWealth = netWealth,
                zakatDue = BigDecimal.ZERO.setScale(2),
            )
        }

        if (netWealth.compareTo(nisab) < 0) {
            return ZakatCalculationResult(
                status = ZakatResultStatus.BELOW_NISAB,
                goldPricePerGram24k = goldPrice.setScale(2, RoundingMode.HALF_UP),
                nisabValue = nisab,
                cashAndSavings = cash.setScale(2, RoundingMode.HALF_UP),
                goldGrams = goldGrams,
                goldValue = goldValue,
                silverValue = silver.setScale(2, RoundingMode.HALF_UP),
                totalAssets = totalAssets,
                debtsDeducted = debts.setScale(2, RoundingMode.HALF_UP),
                netWealth = netWealth,
                zakatDue = BigDecimal.ZERO.setScale(2),
            )
        }

        val zakatDue = netWealth.multiply(ZAKAT_RATE).setScale(2, RoundingMode.HALF_UP)
        return ZakatCalculationResult(
            status = ZakatResultStatus.ZAKAT_DUE,
            goldPricePerGram24k = goldPrice.setScale(2, RoundingMode.HALF_UP),
            nisabValue = nisab,
            cashAndSavings = cash.setScale(2, RoundingMode.HALF_UP),
            goldGrams = goldGrams,
            goldValue = goldValue,
            silverValue = silver.setScale(2, RoundingMode.HALF_UP),
            totalAssets = totalAssets,
            debtsDeducted = debts.setScale(2, RoundingMode.HALF_UP),
            netWealth = netWealth,
            zakatDue = zakatDue,
        )
    }

    /**
     * Parses Western or Arabic-Indic decimal numbers safely into a non-negative BigDecimal.
     */
    fun parseAmount(raw: String): BigDecimal {
        if (raw.isBlank()) return BigDecimal.ZERO
        val normalized = buildString(raw.length) {
            for (ch in raw.trim()) {
                when (ch) {
                    in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                    in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                    '٫', ',' -> append('.')
                    in '0'..'9', '.' -> append(ch)
                }
            }
        }
        return runCatching { BigDecimal(normalized) }
            .getOrDefault(BigDecimal.ZERO)
            .coerceAtLeastZero()
    }

    fun formatMoney(amount: BigDecimal): String {
        val scaled = amount.setScale(2, RoundingMode.HALF_UP)
        val isWhole = scaled.stripTrailingZeros().scale() <= 0
        val pattern = if (isWhole) "%,.0f" else "%,.2f"
        return String.format(java.util.Locale.US, pattern, scaled.toDouble())
    }

    private fun BigDecimal.coerceAtLeastZero(): BigDecimal =
        if (this.compareTo(BigDecimal.ZERO) < 0) BigDecimal.ZERO else this
}
