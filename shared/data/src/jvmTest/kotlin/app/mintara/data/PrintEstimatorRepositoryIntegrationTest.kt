package app.mintara.data

import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.data.repository.SqlDelightPrintEstimatorRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.printestimator.FailureModel
import app.mintara.domain.printestimator.FilamentMaterial
import app.mintara.domain.printestimator.FilamentRecord
import app.mintara.domain.printestimator.PricingMode
import app.mintara.domain.printestimator.PrintCostCalculator
import app.mintara.domain.printestimator.PrintEstimateInput
import app.mintara.domain.printestimator.SavedPrintEstimate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PrintEstimatorRepositoryIntegrationTest {

    @Test
    fun persistsCustomFilamentsAndCalculatedPrintEstimates() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightPrintEstimatorRepository(db)

        repo.saveFilament(
            FilamentRecord(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                material = FilamentMaterial.PLA_PLUS,
                brand = "Prusament",
                productName = "Galaxy Black",
                colorName = "Black",
                spoolWeightGrams = DecimalAmount.parse("1000"),
                spoolPrice = Money.parse("29.99", CurrencyCode.EUR),
                sourceName = "Manual Entry",
                sourceUpdatedAtUtc = 1000L,
            ),
            nowUtc = 1000L,
        )

        val input = PrintEstimateInput(
            title = "Desk Stand",
            currency = CurrencyCode.EUR,
            spoolWeightGrams = DecimalAmount.parse("1000"),
            spoolPrice = Money.parse("29.99", CurrencyCode.EUR),
            estimatedGrams = DecimalAmount.parse("120"),
            printDurationMinutes = 180,
            powerWatts = DecimalAmount.parse("200"),
            electricityPricePerKwh = DecimalAmount.parse("0.30"),
            failureModel = FailureModel.ADDED_WASTE_PCT,
            failureRateBps = 1000L,
            pricingMode = PricingMode.TARGET_MARKUP,
            targetRateBps = 5000L,
        )
        val calc = PrintCostCalculator.calculate(input)
        repo.saveEstimate(
            SavedPrintEstimate(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                title = input.title,
                currency = input.currency,
                estimatedGrams = input.estimatedGrams,
                wasteGrams = input.wasteGrams,
                printDurationMinutes = input.printDurationMinutes,
                failureModel = input.failureModel,
                failureRateBps = input.failureRateBps,
                pricingMode = input.pricingMode,
                targetRateBps = input.targetRateBps,
                totalCost = calc.totalEstimatedCost,
                suggestedPrice = calc.suggestedSellingPrice,
                expectedProfit = calc.expectedProfit,
                profitMarginBps = calc.profitMarginBps,
                assumptionsText = calc.assumptionsExplanation,
            ),
            nowUtc = 2000L,
        )

        assertEquals(1, repo.observeFilaments(ws.id).first().size)
        val saved = repo.observeEstimates(ws.id).first()
        assertEquals(1, saved.size)
        assertEquals("Desk Stand", saved.first().title)
        assertEquals(calc.suggestedSellingPrice, saved.first().suggestedPrice)
    }
}
