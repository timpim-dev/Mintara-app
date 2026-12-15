package app.mintara.domain.subscriptions

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubscriptionsAndFinderTest {

    @Test
    fun recurrenceHandlesMonthEndAndDstTransitionsCleanly() {
        // Jan 31 + 1 month -> Feb 28 (non-leap 2026), no drift
        assertEquals("2026-02-28", RecurrenceEngine.nextOccurrence("2026-01-31", BillingIntervalUnit.MONTHLY))
        assertEquals("2027-03-15", RecurrenceEngine.nextOccurrence("2026-03-15", BillingIntervalUnit.ANNUAL))

        // DST spring-forward in America/New_York (2026-03-08): 09:00 local stays 09:00 local (UTC-4 vs UTC-5)
        val beforeDst = RecurrenceEngine.billingInstantUtc("2026-03-07", "America/New_York", 9, 0)
        val afterDst = RecurrenceEngine.billingInstantUtc("2026-03-09", "America/New_York", 9, 0)
        // 2 civil days minus 1 hour DST shift = 47 hours
        assertEquals(47L * 3600L * 1000L, afterDst.toEpochMilliseconds() - beforeDst.toEpochMilliseconds())
    }

    @Test
    fun calculatesMonthlyAndAnnualEquivalentsExactly() {
        val annualSub = Subscription(
            id = "s1",
            workspaceId = "ws-1",
            name = "Cloud Storage",
            providerName = "Provider",
            amount = Money.parse("120.00", CurrencyCode.USD),
            intervalUnit = BillingIntervalUnit.ANNUAL,
            nextBillingDateIso = "2027-01-01",
        )
        assertEquals("120.00 USD", RecurrenceEngine.annualEquivalent(annualSub).formatPlain())
        assertEquals("10.00 USD", RecurrenceEngine.monthlyEquivalent(annualSub).formatPlain())
    }

    @Test
    fun detectsRecurringCandidatesAndRespectsDismissedFalsePositives() {
        val dayMs = 86_400_000L
        val base = 1_700_000_000_000L
        val txs = listOf(
            LedgerTransaction(
                id = "t1",
                workspaceId = "ws-1",
                accountId = "a1",
                kind = TransactionKind.EXPENSE,
                amount = Money.parse("15.99", CurrencyCode.USD),
                occurredAtUtc = base,
                payee = "STREAMFLIX INC *AUTOPAY",
                createdAtUtc = base,
                updatedAtUtc = base,
            ),
            LedgerTransaction(
                id = "t2",
                workspaceId = "ws-1",
                accountId = "a1",
                kind = TransactionKind.EXPENSE,
                amount = Money.parse("15.99", CurrencyCode.USD),
                occurredAtUtc = base + 30 * dayMs,
                payee = "Streamflix Payment",
                createdAtUtc = base + 30 * dayMs,
                updatedAtUtc = base + 30 * dayMs,
            ),
            LedgerTransaction(
                id = "t3",
                workspaceId = "ws-1",
                accountId = "a1",
                kind = TransactionKind.EXPENSE,
                amount = Money.parse("15.99", CurrencyCode.USD),
                occurredAtUtc = base + 60 * dayMs,
                payee = "STREAMFLIX",
                createdAtUtc = base + 60 * dayMs,
                updatedAtUtc = base + 60 * dayMs,
            ),
        )

        val candidates = SubscriptionFinderEngine.detectCandidates(
            workspaceId = "ws-1",
            transactions = txs,
            existingSubscriptionProviders = emptySet(),
            dismissedMerchants = emptySet(),
        )
        assertEquals(1, candidates.size)
        assertEquals("streamflix", candidates.first().normalizedMerchant)
        assertTrue(candidates.first().confidenceScoreBps >= 8500)

        val afterDismiss = SubscriptionFinderEngine.detectCandidates(
            workspaceId = "ws-1",
            transactions = txs,
            existingSubscriptionProviders = emptySet(),
            dismissedMerchants = setOf("streamflix"),
        )
        assertTrue(afterDismiss.isEmpty(), "Dismissed false positive must not reappear")
    }
}
