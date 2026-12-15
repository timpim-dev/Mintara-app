package app.mintara.domain.printestimator

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.core.money.RoundingMode
import kotlinx.serialization.Serializable

enum class FilamentMaterial(val label: String) {
    PLA("PLA"),
    PLA_PLUS("PLA+"),
    PETG("PETG"),
    ABS("ABS"),
    ASA("ASA"),
    TPU("TPU"),
    NYLON("Nylon"),
    PC("Polycarbonate"),
    SPECIALTY("Specialty"),
}

enum class FailureModel(val label: String) {
    /** Adds a flat percentage waste/failure allowance on top of base production cost. */
    ADDED_WASTE_PCT("Added Waste %"),

    /** Expected extra cost for failure probability p: base * (p / (1 - p)). */
    EXPECTED_PROBABILITY("Expected Failure Probability"),
}

enum class PricingMode(val label: String) {
    TARGET_MARKUP("Target Markup %"),
    TARGET_MARGIN("Target Margin %"),
}

@Serializable
data class FilamentRecord(
    val id: String,
    val workspaceId: String,
    val material: FilamentMaterial,
    val brand: String,
    val productName: String,
    val colorName: String,
    val spoolWeightGrams: DecimalAmount,
    val spoolPrice: Money,
    val region: String? = null,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = true,
    val sourceName: String? = null,
    val sourceUrl: String? = null,
    val sourceUpdatedAtUtc: Long? = null,
)

@Serializable
data class PrinterProfile(
    val id: String,
    val workspaceId: String,
    val name: String,
    val powerWatts: DecimalAmount,
    val electricityPricePerKwh: DecimalAmount,
    val currency: CurrencyCode,
    val wearCostPerHour: Money,
)

data class PrintEstimateInput(
    val title: String,
    val currency: CurrencyCode,
    val spoolWeightGrams: DecimalAmount,
    val spoolPrice: Money,
    val estimatedGrams: DecimalAmount,
    val wasteGrams: DecimalAmount = DecimalAmount.ZERO,
    val printDurationMinutes: Int,
    val powerWatts: DecimalAmount,
    val electricityPricePerKwh: DecimalAmount,
    val wearCostPerHour: Money = Money.zero(currency),
    val laborMinutes: Int = 0,
    val laborHourlyRate: Money = Money.zero(currency),
    val otherMaterialCost: Money = Money.zero(currency),
    val packagingAndShipping: Money = Money.zero(currency),
    val fixedOverhead: Money = Money.zero(currency),
    val percentOverheadBps: Long = 0L,
    val failureModel: FailureModel = FailureModel.ADDED_WASTE_PCT,
    val failureRateBps: Long = 1000L, // 10.00%
    val pricingMode: PricingMode = PricingMode.TARGET_MARKUP,
    val targetRateBps: Long = 4000L, // 40.00%
) {
    init {
        require(spoolWeightGrams.isPositive) { "Spool weight must be positive" }
        require(spoolPrice.currency == currency) { "Spool price currency mismatch" }
        require(!estimatedGrams.isNegative && !wasteGrams.isNegative) { "Grams cannot be negative" }
        require(printDurationMinutes >= 0 && laborMinutes >= 0) { "Durations cannot be negative" }
        require(failureRateBps in 0L..8500L) { "Failure rate must be 0..85% (0..8500 bps)" }
        if (pricingMode == PricingMode.TARGET_MARGIN) {
            require(targetRateBps in 0L..9500L) { "Target margin must be 0..95% (0..9500 bps)" }
        }
    }
}

data class PrintEstimateResult(
    val filamentCost: Money,
    val electricityCost: Money,
    val printerWearCost: Money,
    val laborCost: Money,
    val otherMaterialCost: Money,
    val packagingAndShippingCost: Money,
    val overheadCost: Money,
    val failureAllowance: Money,
    val totalEstimatedCost: Money,
    val suggestedSellingPrice: Money,
    val expectedProfit: Money,
    val profitMarginBps: Long,
    val assumptionsExplanation: String,
)

@Serializable
data class SavedPrintEstimate(
    val id: String,
    val workspaceId: String,
    val title: String,
    val currency: CurrencyCode,
    val estimatedGrams: DecimalAmount,
    val wasteGrams: DecimalAmount,
    val printDurationMinutes: Int,
    val failureModel: FailureModel,
    val failureRateBps: Long,
    val pricingMode: PricingMode,
    val targetRateBps: Long,
    val totalCost: Money,
    val suggestedPrice: Money,
    val expectedProfit: Money,
    val profitMarginBps: Long,
    val assumptionsText: String,
    val isPreset: Boolean = false,
)

/**
 * Permitted external filament catalog adapter interface.
 * Mintara never fabricates live prices or stock; when no provider is configured,
 * returns [CatalogSearchResult.NotConfigured] cleanly.
 */
sealed interface CatalogSearchResult {
    data class NotConfigured(val message: String) : CatalogSearchResult
    data class Results(val items: List<FilamentRecord>, val sourceAttribution: String) : CatalogSearchResult
}

interface FilamentCatalogSearchAdapter {
    suspend fun search(query: String, material: FilamentMaterial?): CatalogSearchResult
}

object UnconfiguredFilamentCatalogAdapter : FilamentCatalogSearchAdapter {
    override suspend fun search(query: String, material: FilamentMaterial?): CatalogSearchResult =
        CatalogSearchResult.NotConfigured(
            "No external filament catalog provider configured. Add manual filament spools or import a catalog file.",
        )
}

object PrintCostCalculator {
    private const val BPS = 10_000L

    fun calculate(
        input: PrintEstimateInput,
        roundingMode: RoundingMode = RoundingMode.HALF_EVEN,
    ): PrintEstimateResult {
        val c = input.currency
        val totalGrams = input.estimatedGrams + input.wasteGrams
        val pricePerGramMinor = DecimalAmount(input.spoolPrice.minorUnits, 0)
            .divide(input.spoolWeightGrams, resultScale = 4, roundingMode)
        val filamentMinor = pricePerGramMinor.multiply(totalGrams, resultScale = 0, roundingMode).unscaled
        val filamentCost = Money(filamentMinor, c)

        val printHours = DecimalAmount.ofLong(input.printDurationMinutes.toLong())
            .divide(DecimalAmount.ofLong(60L), resultScale = 4, roundingMode)
        val kwh = input.powerWatts
            .divide(DecimalAmount.ofLong(1000L), resultScale = 4, roundingMode)
            .multiply(printHours, resultScale = 4, roundingMode)
        val electricityCost = kwh
            .multiply(input.electricityPricePerKwh, resultScale = 4, roundingMode)
            .toMoney(c, roundingMode)

        val wearMinor = DecimalAmount(input.wearCostPerHour.minorUnits, 0)
            .multiply(printHours, resultScale = 0, roundingMode).unscaled
        val wearCost = Money(wearMinor, c)

        val laborHours = DecimalAmount.ofLong(input.laborMinutes.toLong())
            .divide(DecimalAmount.ofLong(60L), resultScale = 4, roundingMode)
        val laborMinor = DecimalAmount(input.laborHourlyRate.minorUnits, 0)
            .multiply(laborHours, resultScale = 0, roundingMode).unscaled
        val laborCost = Money(laborMinor, c)

        val productionBase = filamentCost + electricityCost + wearCost + laborCost + input.otherMaterialCost
        val failureAllowance = calculateFailureAllowance(productionBase, input.failureModel, input.failureRateBps, roundingMode)

        val preOverhead = productionBase + failureAllowance + input.packagingAndShipping
        val pctOverhead = preOverhead.multiplyBasisPoints(input.percentOverheadBps, roundingMode)
        val overheadCost = input.fixedOverhead + pctOverhead

        val totalCost = preOverhead + overheadCost
        val suggestedPrice = calculateSuggestedPrice(totalCost, input.pricingMode, input.targetRateBps, roundingMode)
        val profit = suggestedPrice - totalCost
        val marginBps = if (suggestedPrice.isPositive) {
            Money.divideWithRounding(profit.minorUnits * BPS, suggestedPrice.minorUnits, roundingMode)
        } else {
            0L
        }

        val failureDesc = when (input.failureModel) {
            FailureModel.ADDED_WASTE_PCT ->
                "Added waste ${input.failureRateBps / 100.0}% on production base (non-compounding)."
            FailureModel.EXPECTED_PROBABILITY ->
                "Expected failure cost p/(1-p) at p=${input.failureRateBps / 100.0}% on production base."
        }
        val assumptions = "Grams: ${totalGrams.toPlainString()}g (${input.estimatedGrams.toPlainString()}g + " +
            "${input.wasteGrams.toPlainString()}g waste); $failureDesc Rounding: ${roundingMode.name}."

        return PrintEstimateResult(
            filamentCost = filamentCost,
            electricityCost = electricityCost,
            printerWearCost = wearCost,
            laborCost = laborCost,
            otherMaterialCost = input.otherMaterialCost,
            packagingAndShippingCost = input.packagingAndShipping,
            overheadCost = overheadCost,
            failureAllowance = failureAllowance,
            totalEstimatedCost = totalCost,
            suggestedSellingPrice = suggestedPrice,
            expectedProfit = profit,
            profitMarginBps = marginBps,
            assumptionsExplanation = assumptions,
        )
    }

    private fun calculateFailureAllowance(
        base: Money,
        model: FailureModel,
        rateBps: Long,
        roundingMode: RoundingMode,
    ): Money {
        if (rateBps == 0L || base.isZero) return Money.zero(base.currency)
        return when (model) {
            FailureModel.ADDED_WASTE_PCT -> base.multiplyBasisPoints(rateBps, roundingMode)
            FailureModel.EXPECTED_PROBABILITY -> {
                // Expected extra cost = base * p / (1 - p) = base * rateBps / (10_000 - rateBps)
                val denom = BPS - rateBps
                val minor = Money.divideWithRounding(base.minorUnits * rateBps, denom, roundingMode)
                Money(minor, base.currency)
            }
        }
    }

    private fun calculateSuggestedPrice(
        totalCost: Money,
        mode: PricingMode,
        rateBps: Long,
        roundingMode: RoundingMode,
    ): Money = when (mode) {
        PricingMode.TARGET_MARKUP -> totalCost + totalCost.multiplyBasisPoints(rateBps, roundingMode)
        PricingMode.TARGET_MARGIN -> {
            val denom = BPS - rateBps
            val minor = Money.divideWithRounding(totalCost.minorUnits * BPS, denom, roundingMode)
            Money(minor, totalCost.currency)
        }
    }
}
