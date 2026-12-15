package app.mintara.data

import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.data.repository.SqlDelightCommissionRepository
import app.mintara.data.repository.SqlDelightFinanceLedgerRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionAccountingEngine
import app.mintara.domain.commissions.CommissionPaymentKind
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.CommissionType
import app.mintara.domain.finance.LedgerAccountingEngine
import app.mintara.domain.model.AccountType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class CommissionRepositoryIntegrationTest {

    @Test
    fun reconcilesCommissionDepositAtomicallyWithLedgerAccountBalance() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val financeRepo = SqlDelightFinanceLedgerRepository(db)
        val commRepo = SqlDelightCommissionRepository(db)

        val account = financeRepo.createAccount(
            workspaceId = ws.id,
            name = "Business Bank",
            type = AccountType.BANK,
            currency = CurrencyCode.EUR,
            openingBalance = Money.parse("100.00", CurrencyCode.EUR),
            nowUtc = 1000L,
        )

        val comm = commRepo.createCommission(
            Commission(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                clientName = "Maya",
                title = "Cosplay Helmet Print",
                type = CommissionType.PRINT_3D,
                status = CommissionStatus.QUOTED,
                quotedPrice = Money.parse("150.00", CurrencyCode.EUR),
                depositRequested = Money.parse("50.00", CurrencyCode.EUR),
            ),
            nowUtc = 1000L,
        )

        commRepo.transitionStatus(ws.id, comm.id, CommissionStatus.ACCEPTED, nowUtc = 2000L)
        val deposit = commRepo.recordPayment(
            workspaceId = ws.id,
            commissionId = comm.id,
            kind = CommissionPaymentKind.DEPOSIT,
            amount = Money.parse("50.00", CurrencyCode.EUR),
            reconcileAccountId = account.id,
            notes = "Initial 33% deposit",
            nowUtc = 3000L,
        )
        assertNotNull(deposit.linkedTransactionId)

        val txs = financeRepo.observeTransactions(ws.id).first()
        assertEquals("150.00 EUR", LedgerAccountingEngine.reconcileAccount(account, txs).currentBalance.formatPlain())

        val payments = commRepo.observePayments(ws.id).first()
        val bal = CommissionAccountingEngine.calculateBalance(comm, payments)
        assertEquals("100.00 EUR", bal.remainingBalance.formatPlain())

        // Invalid transition (ACCEPTED -> DELIVERED directly) must fail closed
        assertFailsWith<IllegalArgumentException> {
            commRepo.transitionStatus(ws.id, comm.id, CommissionStatus.DELIVERED, nowUtc = 4000L)
        }
    }

    @Test
    fun supportsRequestLinksClientChatAndDirectStatusOverrides() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val commRepo = SqlDelightCommissionRepository(db)

        val comm = commRepo.createCommission(
            Commission(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                clientName = "Alex",
                clientContact = "@alex_makes",
                title = "Resin Miniature",
                type = CommissionType.PRINT_3D,
                status = CommissionStatus.INQUIRY,
                quotedPrice = Money.parse("75.00", CurrencyCode.EUR),
            ),
            nowUtc = 1000L,
        )

        commRepo.setStatusDirect(ws.id, comm.id, CommissionStatus.ACCEPTED, nowUtc = 1500L)
        assertEquals(CommissionStatus.ACCEPTED, commRepo.observeCommissions(ws.id).first().single().status)
        assertEquals("@alex_makes", commRepo.observeCommissions(ws.id).first().single().clientContact)

        commRepo.sendMessage(ws.id, comm.id, senderRole = "MAKER", body = "Approved! Starting tomorrow.", nowUtc = 2000L)
        commRepo.sendMessage(ws.id, comm.id, senderRole = "CLIENT", body = "Awesome, thanks!", nowUtc = 2100L)
        val messages = commRepo.observeMessages(ws.id, comm.id).first()
        assertEquals(2, messages.size)
        assertEquals("MAKER", messages[0].senderRole)
        assertEquals("CLIENT", messages[1].senderRole)

        val link = commRepo.createLink(
            workspaceId = ws.id,
            title = "3D Print Requests",
            allowedTypes = "3D Print, Custom",
            nowUtc = 3000L,
        )
        assertEquals(1, commRepo.observeLinks(ws.id).first().size)
        assertEquals(true, commRepo.observeLinks(ws.id).first().single().isActive)

        commRepo.revokeLink(ws.id, link.id)
        assertEquals(false, commRepo.observeLinks(ws.id).first().single().isActive)
    }
}
