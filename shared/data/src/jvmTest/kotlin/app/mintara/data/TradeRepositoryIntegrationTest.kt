package app.mintara.data

import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.data.repository.SqlDelightTradeRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.trades.ItemCondition
import app.mintara.domain.trades.TradeEvaluatorEngine
import app.mintara.domain.trades.TradeItemInput
import app.mintara.domain.trades.TradeSide
import app.mintara.domain.trades.TradeVerdict
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TradeRepositoryIntegrationTest {

    @Test
    fun persistsTradeEvaluationWithItems() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightTradeRepository(db)

        val items = listOf(
            TradeItemInput("Keyboard", TradeSide.OFFERED, ItemCondition.GOOD, Money.parse("150.00", CurrencyCode.USD)),
            TradeItemInput("Monitor", TradeSide.RECEIVED, ItemCondition.LIKE_NEW, Money.parse("185.00", CurrencyCode.USD)),
        )
        val eval = TradeEvaluatorEngine.evaluate(
            id = IdGenerator.newUuid(),
            workspaceId = ws.id,
            title = "Desk Gear Swap",
            currency = CurrencyCode.USD,
            items = items,
        )
        repo.saveTrade(eval, items, nowUtc = 2000L)

        val saved = repo.observeTrades(ws.id).first()
        assertEquals(1, saved.size)
        assertEquals(TradeVerdict.FAVORABLE, saved.first().verdict)
        assertEquals("35.00 USD", saved.first().difference.formatPlain())
    }
}
