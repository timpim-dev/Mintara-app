package app.mintara.domain.subscriptions

import app.mintara.core.id.IdGenerator
import app.mintara.core.money.Money
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind
import kotlin.math.abs

/**
 * Local-first Subscription Finder that analyzes user-imported/local expense transactions
 * without accessing any external bank or email service without explicit consent.
 * Produces suggestions only — the user always confirms or dismisses.
 */
object SubscriptionFinderEngine {

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val MIN_OCCURRENCES = 2
    private const val MAX_AMOUNT_VARIANCE_BPS = 1500L // 15% tolerance

    fun normalizeMerchant(rawPayee: String?): String {
        if (rawPayee.isNullOrBlank()) return ""
        return rawPayee
            .lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\b(pos|card|debit|credit|payment|autopay|inc|llc|ltd|com)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun detectCandidates(
        workspaceId: String,
        transactions: List<LedgerTransaction>,
        existingSubscriptionProviders: Set<String>,
        dismissedMerchants: Set<String>,
        sourceType: CandidateSourceType = CandidateSourceType.CSV_IMPORT,
    ): List<SubscriptionCandidate> {
        val normalizedExisting = existingSubscriptionProviders.map { normalizeMerchant(it) }.toSet()
        val normalizedDismissed = dismissedMerchants.map { normalizeMerchant(it) }.toSet()

        val expenses = transactions.filter {
            it.kind == TransactionKind.EXPENSE && !it.isPending && !it.payee.isNullOrBlank()
        }

        val grouped = expenses.groupBy { normalizeMerchant(it.payee) to it.amount.currency }
        val candidates = mutableListOf<SubscriptionCandidate>()

        for ((key, txs) in grouped) {
            val (merchant, currency) = key
            if (merchant.isEmpty() || merchant in normalizedExisting || merchant in normalizedDismissed) {
                continue
            }
            val candidate = evaluateMerchantGroup(workspaceId, merchant, txs, sourceType)
            if (candidate != null) {
                candidates += candidate
            }
        }
        return candidates.sortedByDescending { it.confidenceScoreBps }
    }

    private fun evaluateMerchantGroup(
        workspaceId: String,
        merchant: String,
        txs: List<LedgerTransaction>,
        sourceType: CandidateSourceType,
    ): SubscriptionCandidate? {
        if (txs.size < MIN_OCCURRENCES) return null
        val sorted = txs.sortedBy { it.occurredAtUtc }
        val dayGaps = sorted.zipWithNext { a, b ->
            ((b.occurredAtUtc - a.occurredAtUtc) / MILLIS_PER_DAY).toInt()
        }.filter { it >= 5 }
        if (dayGaps.isEmpty()) return null

        val avgGap = dayGaps.sum() / dayGaps.size
        val maxGapDeviation = dayGaps.maxOf { abs(it - avgGap) }
        val avgAmountMinor = sorted.sumOf { it.amount.minorUnits } / sorted.size
        val maxAmountDiff = sorted.maxOf { abs(it.amount.minorUnits - avgAmountMinor) }
        val varianceBps = if (avgAmountMinor > 0L) (maxAmountDiff * 10_000L) / avgAmountMinor else 10_000L

        if (varianceBps > MAX_AMOUNT_VARIANCE_BPS || maxGapDeviation > 7) return null

        val cadenceLabel = when (avgGap) {
            in 6..8 -> "weekly"
            in 26..33 -> "monthly"
            in 85..96 -> "quarterly"
            in 355..375 -> "annual"
            else -> "every ~$avgGap days"
        }

        var confidence = 6000
        if (sorted.size >= 3) confidence += 1500
        if (varianceBps <= 100L) confidence += 1500
        if (maxGapDeviation <= 2) confidence += 1000
        confidence = confidence.coerceAtMost(9900)

        val estimatedMoney = Money(avgAmountMinor, sorted.first().amount.currency)
        val explanation = "Detected ${sorted.size} charges for '$merchant' (~${estimatedMoney.formatPlain()}) " +
            "recurring $cadenceLabel."

        return SubscriptionCandidate(
            id = IdGenerator.newUuid(),
            workspaceId = workspaceId,
            normalizedMerchant = merchant,
            estimatedAmount = estimatedMoney,
            detectedIntervalDays = avgGap,
            confidenceScoreBps = confidence,
            explanation = explanation,
            sourceType = sourceType,
            supportingTransactionIds = sorted.map { it.id },
        )
    }
}
