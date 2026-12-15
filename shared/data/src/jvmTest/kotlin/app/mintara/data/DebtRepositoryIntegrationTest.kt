package app.mintara.data

import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.data.repository.SqlDelightDebtRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.debts.AdjustmentMode
import app.mintara.domain.debts.CompoundingMode
import app.mintara.domain.debts.DebtAdjustmentSchedule
import app.mintara.domain.debts.DebtCategory
import app.mintara.domain.debts.DebtDirection
import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.DebtStatus
import app.mintara.domain.debts.RepaymentEntry
import app.mintara.domain.debts.RepaymentKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DebtRepositoryIntegrationTest {

    @Test
    fun tracksPartialAndFullSettlementWithoutMutatingOriginalPrincipal() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightDebtRepository(db)

        val debt = repo.createDebt(
            DebtRecord(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                counterpartyName = "Sam",
                direction = DebtDirection.THEY_OWE_ME,
                category = DebtCategory.SHARED_PURCHASE,
                principal = Money.parse("120.00", CurrencyCode.USD),
            ),
            nowUtc = 1000L,
        )

        repo.recordRepayment(
            RepaymentEntry(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                debtId = debt.id,
                kind = RepaymentKind.REPAYMENT,
                principalAllocated = Money.parse("50.00", CurrencyCode.USD),
                adjustmentAllocated = Money.zero(CurrencyCode.USD),
                feeAllocated = Money.zero(CurrencyCode.USD),
                occurredAtUtc = 2000L,
            ),
            nowUtc = 2000L,
        )
        assertEquals(DebtStatus.PARTIALLY_SETTLED, repo.observeDebts(ws.id).first().first().status)

        repo.recordRepayment(
            RepaymentEntry(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                debtId = debt.id,
                kind = RepaymentKind.REPAYMENT,
                principalAllocated = Money.parse("70.00", CurrencyCode.USD),
                adjustmentAllocated = Money.zero(CurrencyCode.USD),
                feeAllocated = Money.zero(CurrencyCode.USD),
                occurredAtUtc = 3000L,
            ),
            nowUtc = 3000L,
        )
        val settled = repo.observeDebts(ws.id).first().first()
        assertEquals(DebtStatus.SETTLED, settled.status)
        assertEquals("120.00 USD", settled.principal.formatPlain())
    }

    @Test
    fun persistsOptionalPeriodicInterestScheduleWithDisclosure() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightDebtRepository(db)

        val debt = repo.createDebt(
            DebtRecord(
                id = IdGenerator.newUuid(),
                workspaceId = ws.id,
                counterpartyName = "Jordan",
                direction = DebtDirection.THEY_OWE_ME,
                category = DebtCategory.LENT,
                principal = Money.parse("500.00", CurrencyCode.EUR),
            ),
            nowUtc = 1000L,
        )

        val schedule = DebtAdjustmentSchedule(
            mode = AdjustmentMode.PERCENTAGE,
            rateOrAmount = DecimalAmount.parse("5.0"),
            compounding = CompoundingMode.SIMPLE,
            disclosureAcknowledged = true,
        )
        repo.saveAdjustmentSchedule(
            workspaceId = ws.id,
            debtId = debt.id,
            schedule = schedule,
            intervalUnit = "MONTHLY",
            startDateIso = "2026-12-15",
            nowUtc = 1500L,
        )

        val loaded = repo.observeSchedules(ws.id).first()[debt.id]!!
        assertEquals("5.0", loaded.rateOrAmount.toPlainString())
        assertEquals(AdjustmentMode.PERCENTAGE, loaded.mode)
        assertEquals(true, loaded.disclosureAcknowledged)
    }
}
