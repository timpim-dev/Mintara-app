package app.mintara.domain.printestimator

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PrintCostCalculatorTest {

    @Test
    fun workedExampleCalculatesEveryCostComponentMarkupAndMarginDeterministically() {
        // Worked example:
        // - Spool: 1000g @ 25.00 USD -> 0.025 USD/g
        // - Used: 100g + 20g waste = 120g -> Filament = 3.00 USD
        // - Print: 240 min (4h) @ 250W = 1.0 kWh @ 0.20 USD/kWh -> Electricity = 0.20 USD
        // - Wear: 0.50 USD/h * 4h = 2.00 USD
        // - Labor: 30 min (0.5h) @ 20.00 USD/h = 10.00 USD
        // - Other material: 1.80 USD -> Production base = 17.00 USD
        // - Failure (ADDED_WASTE_PCT 10%) = 1.70 USD
        // - Packaging/shipping: 1.30 USD -> Total cost = 20.00 USD
        // - Target markup 50% -> Suggested price = 30.00 USD, Profit = 10.00 USD, Margin = 33.33% (3333 bps)
        val input = PrintEstimateInput(
            title = "Cosplay Gauntlet",
            currency = CurrencyCode.USD,
            spoolWeightGrams = DecimalAmount.parse("1000"),
            spoolPrice = Money.parse("25.00", CurrencyCode.USD),
            estimatedGrams = DecimalAmount.parse("100"),
            wasteGrams = DecimalAmount.parse("20"),
            printDurationMinutes = 240,
            powerWatts = DecimalAmount.parse("250"),
            electricityPricePerKwh = DecimalAmount.parse("0.20"),
            wearCostPerHour = Money.parse("0.50", CurrencyCode.USD),
            laborMinutes = 30,
            laborHourlyRate = Money.parse("20.00", CurrencyCode.USD),
            otherMaterialCost = Money.parse("1.80", CurrencyCode.USD),
            packagingAndShipping = Money.parse("1.30", CurrencyCode.USD),
            failureModel = FailureModel.ADDED_WASTE_PCT,
            failureRateBps = 1000L,
            pricingMode = PricingMode.TARGET_MARKUP,
            targetRateBps = 5000L,
        )

        val result = PrintCostCalculator.calculate(input)
        assertEquals("3.00 USD", result.filamentCost.formatPlain())
        assertEquals("0.20 USD", result.electricityCost.formatPlain())
        assertEquals("2.00 USD", result.printerWearCost.formatPlain())
        assertEquals("10.00 USD", result.laborCost.formatPlain())
        assertEquals("1.70 USD", result.failureAllowance.formatPlain())
        assertEquals("20.00 USD", result.totalEstimatedCost.formatPlain())
        assertEquals("30.00 USD", result.suggestedSellingPrice.formatPlain())
        assertEquals("10.00 USD", result.expectedProfit.formatPlain())
        assertEquals(3333L, result.profitMarginBps)
    }

    @Test
    fun expectedProbabilityFailureModelAndTargetMarginWorkWithoutDoubleCounting() {
        // Production base = 10.00 EUR, p = 20% -> expected extra = 10 * 0.20 / 0.80 = 2.50 EUR -> total = 12.50 EUR
        // Target margin 50% -> suggested price = 12.50 / 0.50 = 25.00 EUR
        val input = PrintEstimateInput(
            title = "Functional Bracket",
            currency = CurrencyCode.EUR,
            spoolWeightGrams = DecimalAmount.parse("1000"),
            spoolPrice = Money.parse("20.00", CurrencyCode.EUR),
            estimatedGrams = DecimalAmount.parse("500"),
            printDurationMinutes = 0,
            powerWatts = DecimalAmount.ZERO,
            electricityPricePerKwh = DecimalAmount.ZERO,
            failureModel = FailureModel.EXPECTED_PROBABILITY,
            failureRateBps = 2000L,
            pricingMode = PricingMode.TARGET_MARGIN,
            targetRateBps = 5000L,
        )
        val result = PrintCostCalculator.calculate(input)
        assertEquals("10.00 EUR", result.filamentCost.formatPlain())
        assertEquals("2.50 EUR", result.failureAllowance.formatPlain())
        assertEquals("12.50 EUR", result.totalEstimatedCost.formatPlain())
        assertEquals("25.00 EUR", result.suggestedSellingPrice.formatPlain())
        assertEquals(5000L, result.profitMarginBps)
        assertTrue(result.assumptionsExplanation.contains("p/(1-p)"))
    }
}
