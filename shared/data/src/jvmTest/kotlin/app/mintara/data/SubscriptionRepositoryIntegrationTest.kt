package app.mintara.data

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.data.repository.SqlDelightFinanceLedgerRepository
import app.mintara.data.repository.SqlDelightSubscriptionRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.repository.NewTransactionRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubscriptionRepositoryIntegrationTest {

    @Test
    fun localFinderDetectsConfirmsAndDismissesCandidatesCleanly() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val financeRepo = SqlDelightFinanceLedgerRepository(db)
        val subRepo = SqlDelightSubscriptionRepository(db)

        val acc = financeRepo.createAccount(
            workspaceId = ws.id,
            name = "Card",
            type = AccountType.BANK,
            currency = CurrencyCode.USD,
            openingBalance = Money.parse("500.00", CurrencyCode.USD),
            nowUtc = 1000L,
        )

        val dayMs = 86_400_000L
        val base = 1_700_000_000_000L
        listOf(0, 30, 60).forEach { offset ->
            financeRepo.recordTransaction(
                NewTransactionRequest(
                    workspaceId = ws.id,
                    accountId = acc.id,
                    categoryId = null,
                    kind = TransactionKind.EXPENSE,
                    amount = Money.parse("9.99", CurrencyCode.USD),
                    occurredAtUtc = base + offset * dayMs,
                    payee = "MusicBox Autopay",
                    notes = null,
                    nowUtc = base + offset * dayMs,
                ),
            )
        }

        val found = subRepo.runLocalFinderScan(ws.id, nowUtc = base + 65 * dayMs)
        assertEquals(1, found.size)
        val candidate = found.first()
        assertEquals("musicbox", candidate.normalizedMerchant)

        val confirmed = subRepo.confirmCandidate(ws.id, candidate.id, "2027-01-15", nowUtc = base + 66 * dayMs)
        assertEquals("9.99 USD", confirmed.amount.formatPlain())

        val subs = subRepo.observeSubscriptions(ws.id).first()
        assertEquals(1, subs.size)
        assertTrue(subRepo.observePendingCandidates(ws.id).first().isEmpty())
    }
}
