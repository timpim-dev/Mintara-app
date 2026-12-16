package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
import app.mintara.domain.printestimator.FailureModel
import app.mintara.domain.printestimator.FilamentMaterial
import app.mintara.domain.printestimator.FilamentRecord
import app.mintara.domain.printestimator.PricingMode
import app.mintara.domain.printestimator.PrinterProfile
import app.mintara.domain.printestimator.SavedPrintEstimate
import app.mintara.domain.repository.PrintEstimatorRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SqlDelightPrintEstimatorRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : PrintEstimatorRepository {

    override fun observeFilaments(workspaceId: String): Flow<List<FilamentRecord>> =
        database.printEstimatorQueries.selectFilaments(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    FilamentRecord(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        material = FilamentMaterial.valueOf(it.material_type),
                        brand = it.brand,
                        productName = it.product_name,
                        colorName = it.color_name,
                        spoolWeightGrams = DecimalAmount.parse(it.spool_weight_grams_decimal),
                        spoolPrice = Money(it.spool_price_minor, currency),
                        region = it.region,
                        isFavorite = it.is_favorite != 0L,
                        isCustom = it.is_custom != 0L,
                        sourceName = it.source_name,
                        sourceUrl = it.source_url,
                        sourceUpdatedAtUtc = it.source_updated_at_utc,
                    )
                }
            }

    override fun observePrinterProfiles(workspaceId: String): Flow<List<PrinterProfile>> =
        database.printEstimatorQueries.selectPrinterProfiles(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    PrinterProfile(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        name = it.name,
                        powerWatts = DecimalAmount.parse(it.power_watts_decimal),
                        electricityPricePerKwh = DecimalAmount.parse(it.electricity_price_per_kwh_decimal),
                        currency = currency,
                        wearCostPerHour = Money(it.wear_cost_per_hour_minor, currency),
                    )
                }
            }

    override fun observeEstimates(workspaceId: String): Flow<List<SavedPrintEstimate>> =
        database.printEstimatorQueries.selectPrintEstimates(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    SavedPrintEstimate(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        title = it.title,
                        currency = currency,
                        estimatedGrams = DecimalAmount.parse(it.estimated_grams_decimal),
                        wasteGrams = DecimalAmount.parse(it.waste_grams_decimal),
                        printDurationMinutes = it.print_duration_minutes.toInt(),
                        failureModel = FailureModel.valueOf(it.failure_model),
                        failureRateBps = it.failure_rate_bps,
                        pricingMode = PricingMode.valueOf(it.pricing_mode),
                        targetRateBps = it.target_rate_bps,
                        totalCost = Money(it.total_cost_minor, currency),
                        suggestedPrice = Money(it.suggested_price_minor, currency),
                        expectedProfit = Money(it.expected_profit_minor, currency),
                        profitMarginBps = it.profit_margin_bps,
                        assumptionsText = it.assumptions_text,
                        isPreset = it.is_preset != 0L,
                    )
                }
            }

    override suspend fun saveFilament(filament: FilamentRecord, nowUtc: Long): FilamentRecord =
        withContext(ioDispatcher) {
            database.printEstimatorQueries.insertFilament(
                id = filament.id,
                workspace_id = filament.workspaceId,
                material_type = filament.material.name,
                brand = filament.brand.trim(),
                product_name = filament.productName.trim(),
                color_name = filament.colorName.trim(),
                spool_weight_grams_decimal = filament.spoolWeightGrams.toPlainString(),
                spool_price_minor = filament.spoolPrice.minorUnits,
                currency_code = filament.spoolPrice.currency.code,
                region = filament.region,
                is_favorite = if (filament.isFavorite) 1L else 0L,
                is_custom = if (filament.isCustom) 1L else 0L,
                source_name = filament.sourceName,
                source_url = filament.sourceUrl,
                source_updated_at_utc = filament.sourceUpdatedAtUtc,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            filament
        }

    override suspend fun savePrinterProfile(profile: PrinterProfile, nowUtc: Long): PrinterProfile =
        withContext(ioDispatcher) {
            database.printEstimatorQueries.insertPrinterProfile(
                id = profile.id,
                workspace_id = profile.workspaceId,
                name = profile.name.trim(),
                power_watts_decimal = profile.powerWatts.toPlainString(),
                electricity_price_per_kwh_decimal = profile.electricityPricePerKwh.toPlainString(),
                currency_code = profile.currency.code,
                wear_cost_per_hour_minor = profile.wearCostPerHour.minorUnits,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            profile
        }

    override suspend fun saveEstimate(estimate: SavedPrintEstimate, nowUtc: Long): SavedPrintEstimate =
        withContext(ioDispatcher) {
            database.printEstimatorQueries.insertPrintEstimate(
                id = estimate.id,
                workspace_id = estimate.workspaceId,
                title = estimate.title.trim(),
                currency_code = estimate.currency.code,
                estimated_grams_decimal = estimate.estimatedGrams.toPlainString(),
                waste_grams_decimal = estimate.wasteGrams.toPlainString(),
                print_duration_minutes = estimate.printDurationMinutes.toLong(),
                failure_model = estimate.failureModel.name,
                failure_rate_bps = estimate.failureRateBps,
                pricing_mode = estimate.pricingMode.name,
                target_rate_bps = estimate.targetRateBps,
                total_cost_minor = estimate.totalCost.minorUnits,
                suggested_price_minor = estimate.suggestedPrice.minorUnits,
                expected_profit_minor = estimate.expectedProfit.minorUnits,
                profit_margin_bps = estimate.profitMarginBps,
                assumptions_text = estimate.assumptionsText,
                is_preset = if (estimate.isPreset) 1L else 0L,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            estimate
        }

    override suspend fun updateEstimate(estimate: SavedPrintEstimate, nowUtc: Long): SavedPrintEstimate =
        withContext(ioDispatcher) {
            database.printEstimatorQueries.updatePrintEstimate(
                title = estimate.title.trim(),
                currency_code = estimate.currency.code,
                estimated_grams_decimal = estimate.estimatedGrams.toPlainString(),
                waste_grams_decimal = estimate.wasteGrams.toPlainString(),
                print_duration_minutes = estimate.printDurationMinutes.toLong(),
                failure_model = estimate.failureModel.name,
                failure_rate_bps = estimate.failureRateBps,
                pricing_mode = estimate.pricingMode.name,
                target_rate_bps = estimate.targetRateBps,
                total_cost_minor = estimate.totalCost.minorUnits,
                suggested_price_minor = estimate.suggestedPrice.minorUnits,
                expected_profit_minor = estimate.expectedProfit.minorUnits,
                profit_margin_bps = estimate.profitMarginBps,
                assumptions_text = estimate.assumptionsText,
                updated_at_utc = nowUtc,
                id = estimate.id,
                workspace_id = estimate.workspaceId,
            )
            estimate
        }

    override suspend fun deleteEstimate(workspaceId: String, estimateId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.printEstimatorQueries.softDeletePrintEstimate(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                id = estimateId,
                workspace_id = workspaceId,
            )
        }
    }
}
