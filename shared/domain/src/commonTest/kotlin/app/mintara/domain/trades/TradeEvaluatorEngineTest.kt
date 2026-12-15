package app.mintara.domain.trades

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TradeEvaluatorEngineTest {

    @Test
    fun classifiesAllFiveFairnessVerdictsAndDisclosesUncertainty() {
        val balanced = TradeEvaluatorEngine.evaluate(
            id = "t1",
            workspaceId = "ws-1",
            title = "Camera Lens Swap",
            currency = CurrencyCode.USD,
            items = listOf(
                TradeItemInput("50mm Lens", TradeSide.OFFERED, ItemCondition.GOOD, Money.parse("200.00", CurrencyCode.USD)),
                TradeItemInput("35mm Lens", TradeSide.RECEIVED, ItemCondition.GOOD, Money.parse("205.00", CurrencyCode.USD)),
            ),
            fairnessToleranceBps = 500L, // +/- 5%
        )
        assertEquals(TradeVerdict.BALANCED, balanced.verdict)
        assertEquals("5.00 USD", balanced.difference.formatPlain())
        assertEquals(250L, balanced.percentageDifferenceBps)
        assertTrue(balanced.uncertaintyDisclosure.contains("not guaranteed resale value"))

        val favorable = TradeEvaluatorEngine.evaluate(
            id = "t2",
            workspaceId = "ws-1",
            title = "Console + Cash",
            currency = CurrencyCode.USD,
            items = listOf(
                TradeItemInput("Old GPU", TradeSide.OFFERED, ItemCondition.FAIR, Money.parse("200.00", CurrencyCode.USD)),
                TradeItemInput("Switch OLED", TradeSide.RECEIVED, ItemCondition.LIKE_NEW, Money.parse("220.00", CurrencyCode.USD)),
            ),
            additionalCashReceived = Money.parse("50.00", CurrencyCode.USD),
        )
        // Received 270 vs Offered 200 -> +35% -> FAVORABLE
        assertEquals(TradeVerdict.FAVORABLE, favorable.verdict)
        assertEquals("70.00 USD", favorable.difference.formatPlain())

        val unfavorable = TradeEvaluatorEngine.evaluate(
            id = "t3",
            workspaceId = "ws-1",
            title = "Unfavorable Swap",
            currency = CurrencyCode.EUR,
            items = listOf(
                TradeItemInput("Printer", TradeSide.OFFERED, ItemCondition.GOOD, Money.parse("400.00", CurrencyCode.EUR)),
                TradeItemInput("Toolkit", TradeSide.RECEIVED, ItemCondition.GOOD, Money.parse("250.00", CurrencyCode.EUR)),
            ),
        )
        assertEquals(TradeVerdict.UNFAVORABLE, unfavorable.verdict)
    }
}
