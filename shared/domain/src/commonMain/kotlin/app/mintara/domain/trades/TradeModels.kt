package app.mintara.domain.trades

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.core.money.RoundingMode
import kotlinx.serialization.Serializable

enum class TradeSide { OFFERED, RECEIVED }

enum class ItemCondition(val label: String) {
    NEW("New"),
    LIKE_NEW("Like New"),
    GOOD("Good"),
    FAIR("Fair"),
    POOR("Poor"),
    PARTS("For Parts"),
}

enum class ValuationConfidence(val label: String) {
    HIGH("High confidence"),
    MEDIUM("Medium confidence"),
    LOW("Low confidence"),
}

enum class TradeVerdict(val label: String) {
    FAVORABLE("Favorable to you"),
    SLIGHTLY_FAVORABLE("Slightly favorable"),
    BALANCED("Approximately balanced"),
    SLIGHTLY_UNFAVORABLE("Slightly unfavorable"),
    UNFAVORABLE("Unfavorable"),
}

@Serializable
data class TradeItemInput(
    val name: String,
    val side: TradeSide,
    val condition: ItemCondition = ItemCondition.GOOD,
    val estimatedValue: Money,
    val valueLow: Money? = null,
    val valueHigh: Money? = null,
    val confidence: ValuationConfidence = ValuationConfidence.MEDIUM,
    val brandModel: String? = null,
    val notes: String? = null,
)

@Serializable
data class SavedTradeEvaluation(
    val id: String,
    val workspaceId: String,
    val title: String,
    val currency: CurrencyCode,
    val totalOffered: Money,
    val totalReceived: Money,
    val difference: Money,
    val percentageDifferenceBps: Long,
    val valueRatioBps: Long,
    val fairnessToleranceBps: Long,
    val verdict: TradeVerdict,
    val uncertaintyDisclosure: String,
)

object TradeEvaluatorEngine {
    private const val BPS = 10_000L

    const val MARKET_UNCERTAINTY_DISCLOSURE =
        "Estimates reflect user-entered valuations and comparables only—not guaranteed resale value. " +
            "Condition, local demand, authenticity, shipping, platform fees, and liquidity affect real-world value."

    fun evaluate(
        id: String,
        workspaceId: String,
        title: String,
        currency: CurrencyCode,
        items: List<TradeItemInput>,
        additionalCashOffered: Money = Money.zero(currency),
        additionalCashReceived: Money = Money.zero(currency),
        fairnessToleranceBps: Long = 500L, // +/- 5% balanced band
    ): SavedTradeEvaluation {
        require(fairnessToleranceBps in 0L..5000L) { "fairnessToleranceBps must be 0..5000" }
        require(additionalCashOffered.currency == currency && additionalCashReceived.currency == currency) {
            "Cash currency mismatch"
        }

        var offered = additionalCashOffered
        var received = additionalCashReceived
        var lowConfidenceCount = 0

        for (item in items) {
            require(item.estimatedValue.currency == currency) {
                "Trade item '${item.name}' currency mismatch (${item.estimatedValue.currency.code} != ${currency.code})"
            }
            if (item.confidence == ValuationConfidence.LOW) lowConfidenceCount++
            if (item.side == TradeSide.OFFERED) {
                offered += item.estimatedValue
            } else {
                received += item.estimatedValue
            }
        }

        // Positive difference means user receives MORE value than they offer
        val difference = received - offered
        val pctDiffBps = if (offered.isPositive) {
            Money.divideWithRounding(difference.minorUnits * BPS, offered.minorUnits, RoundingMode.HALF_EVEN)
        } else if (received.isPositive) {
            BPS
        } else {
            0L
        }
        val ratioBps = if (offered.isPositive) {
            Money.divideWithRounding(received.minorUnits * BPS, offered.minorUnits, RoundingMode.HALF_EVEN)
        } else {
            BPS
        }

        val strongBand = (fairnessToleranceBps * 3L).coerceAtLeast(1500L)
        val verdict = when {
            pctDiffBps >= strongBand -> TradeVerdict.FAVORABLE
            pctDiffBps > fairnessToleranceBps -> TradeVerdict.SLIGHTLY_FAVORABLE
            pctDiffBps >= -fairnessToleranceBps -> TradeVerdict.BALANCED
            pctDiffBps > -strongBand -> TradeVerdict.SLIGHTLY_UNFAVORABLE
            else -> TradeVerdict.UNFAVORABLE
        }

        val confidenceNote = if (lowConfidenceCount > 0) {
            "$lowConfidenceCount item(s) marked Low Confidence. "
        } else {
            ""
        }

        return SavedTradeEvaluation(
            id = id,
            workspaceId = workspaceId,
            title = title.ifBlank { "Trade Evaluation" },
            currency = currency,
            totalOffered = offered,
            totalReceived = received,
            difference = difference,
            percentageDifferenceBps = pctDiffBps,
            valueRatioBps = ratioBps,
            fairnessToleranceBps = fairnessToleranceBps,
            verdict = verdict,
            uncertaintyDisclosure = "$confidenceNote$MARKET_UNCERTAINTY_DISCLOSURE",
        )
    }
}
