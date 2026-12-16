package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
import app.mintara.domain.repository.TradeRepository
import app.mintara.domain.trades.SavedTradeEvaluation
import app.mintara.domain.trades.TradeItemInput
import app.mintara.domain.trades.TradeVerdict
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SqlDelightTradeRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : TradeRepository {

    override fun observeTrades(workspaceId: String): Flow<List<SavedTradeEvaluation>> =
        database.tradesQueries.selectTrades(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    val pctDiff = if (it.total_offered_minor > 0L) {
                        (it.difference_minor * 10_000L) / it.total_offered_minor
                    } else {
                        0L
                    }
                    SavedTradeEvaluation(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        title = it.title,
                        currency = currency,
                        totalOffered = Money(it.total_offered_minor, currency),
                        totalReceived = Money(it.total_received_minor, currency),
                        difference = Money(it.difference_minor, currency),
                        percentageDifferenceBps = pctDiff,
                        valueRatioBps = it.ratio_bps,
                        fairnessToleranceBps = it.fairness_tolerance_bps,
                        verdict = TradeVerdict.valueOf(it.verdict),
                        uncertaintyDisclosure = it.uncertainty_notes,
                    )
                }
            }

    override suspend fun saveTrade(
        evaluation: SavedTradeEvaluation,
        items: List<TradeItemInput>,
        additionalCashOfferedMinor: Long,
        additionalCashReceivedMinor: Long,
        nowUtc: Long,
    ): SavedTradeEvaluation = withContext(ioDispatcher) {
        database.transaction {
            database.tradesQueries.insertTrade(
                id = evaluation.id,
                workspace_id = evaluation.workspaceId,
                title = evaluation.title.trim(),
                currency_code = evaluation.currency.code,
                additional_cash_offered_minor = additionalCashOfferedMinor,
                additional_cash_received_minor = additionalCashReceivedMinor,
                fairness_tolerance_bps = evaluation.fairnessToleranceBps,
                total_offered_minor = evaluation.totalOffered.minorUnits,
                total_received_minor = evaluation.totalReceived.minorUnits,
                difference_minor = evaluation.difference.minorUnits,
                ratio_bps = evaluation.valueRatioBps,
                verdict = evaluation.verdict.name,
                uncertainty_notes = evaluation.uncertaintyDisclosure,
                notes = null,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            items.forEach { item ->
                database.tradesQueries.insertTradeItem(
                    id = IdGenerator.newUuid(),
                    workspace_id = evaluation.workspaceId,
                    trade_id = evaluation.id,
                    side = item.side.name,
                    name = item.name.trim(),
                    brand_model = item.brandModel,
                    condition = item.condition.name,
                    estimated_value_minor = item.estimatedValue.minorUnits,
                    value_low_minor = item.valueLow?.minorUnits,
                    value_high_minor = item.valueHigh?.minorUnits,
                    currency_code = item.estimatedValue.currency.code,
                    confidence = item.confidence.name,
                    notes = item.notes,
                    created_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                )
            }
        }
        evaluation
    }

    override suspend fun updateTrade(
        evaluation: SavedTradeEvaluation,
        items: List<TradeItemInput>,
        nowUtc: Long,
    ): SavedTradeEvaluation = withContext(ioDispatcher) {
        database.transaction {
            database.tradesQueries.updateTrade(
                title = evaluation.title.trim(),
                currency_code = evaluation.currency.code,
                total_offered_minor = evaluation.totalOffered.minorUnits,
                total_received_minor = evaluation.totalReceived.minorUnits,
                difference_minor = evaluation.difference.minorUnits,
                ratio_bps = evaluation.valueRatioBps,
                verdict = evaluation.verdict.name,
                uncertainty_notes = evaluation.uncertaintyDisclosure,
                updated_at_utc = nowUtc,
                id = evaluation.id,
                workspace_id = evaluation.workspaceId,
            )
            database.tradesQueries.softDeleteTradeItemsForTrade(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                trade_id = evaluation.id,
                workspace_id = evaluation.workspaceId,
            )
            items.forEach { item ->
                database.tradesQueries.insertTradeItem(
                    id = IdGenerator.newUuid(),
                    workspace_id = evaluation.workspaceId,
                    trade_id = evaluation.id,
                    side = item.side.name,
                    name = item.name.trim(),
                    brand_model = item.brandModel,
                    condition = item.condition.name,
                    estimated_value_minor = item.estimatedValue.minorUnits,
                    value_low_minor = item.valueLow?.minorUnits,
                    value_high_minor = item.valueHigh?.minorUnits,
                    currency_code = item.estimatedValue.currency.code,
                    confidence = item.confidence.name,
                    notes = item.notes,
                    created_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                )
            }
        }
        evaluation
    }

    override suspend fun deleteTrade(workspaceId: String, tradeId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.transaction {
                database.tradesQueries.softDeleteTradeItemsForTrade(
                    deleted_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                    trade_id = tradeId,
                    workspace_id = workspaceId,
                )
                database.tradesQueries.softDeleteTrade(
                    deleted_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                    id = tradeId,
                    workspace_id = workspaceId,
                )
            }
        }
    }
}
