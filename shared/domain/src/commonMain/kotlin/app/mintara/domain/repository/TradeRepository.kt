package app.mintara.domain.repository

import app.mintara.domain.trades.SavedTradeEvaluation
import app.mintara.domain.trades.TradeItemInput
import kotlinx.coroutines.flow.Flow

interface TradeRepository {
    fun observeTrades(workspaceId: String): Flow<List<SavedTradeEvaluation>>
    suspend fun saveTrade(
        evaluation: SavedTradeEvaluation,
        items: List<TradeItemInput>,
        additionalCashOfferedMinor: Long = 0L,
        additionalCashReceivedMinor: Long = 0L,
        nowUtc: Long,
    ): SavedTradeEvaluation

    suspend fun updateTrade(
        evaluation: SavedTradeEvaluation,
        items: List<TradeItemInput>,
        nowUtc: Long,
    ): SavedTradeEvaluation

    suspend fun deleteTrade(workspaceId: String, tradeId: String, nowUtc: Long)
}
