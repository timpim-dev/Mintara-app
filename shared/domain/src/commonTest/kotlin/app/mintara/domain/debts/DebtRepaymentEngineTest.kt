package app.mintara.domain.debts

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DebtRepaymentEngineTest {

    @Test
    fun separatesPrincipalRepaymentsAndReversalsWithoutMutatingOriginalPrincipal() {
        val debt = DebtRecord(
            id = "d1",
            workspaceId = "ws-1",
            counterpartyName = "Jordan",
            direction = DebtDirection.THEY_OWE_ME,
            category = DebtCategory.LENT,
            principal = Money.parse("500.00", CurrencyCode.USD),
        )
        val entries = listOf(
            RepaymentEntry(
                id = "r1",
                workspaceId = "ws-1",
                debtId = "d1",
                kind = RepaymentKind.REPAYMENT,
                principalAllocated = Money.parse("200.00", CurrencyCode.USD),
                adjustmentAllocated = Money.zero(CurrencyCode.USD),
                feeAllocated = Money.zero(CurrencyCode.USD),
                occurredAtUtc = 1000L,
            ),
            RepaymentEntry(
                id = "r2",
                workspaceId = "ws-1",
                debtId = "d1",
                kind = RepaymentKind.REFUND_REVERSAL,
                principalAllocated = Money.parse("50.00", CurrencyCode.USD),
                adjustmentAllocated = Money.zero(CurrencyCode.USD),
                feeAllocated = Money.zero(CurrencyCode.USD),
                occurredAtUtc = 2000L,
            ),
        )
        val breakdown = DebtRepaymentEngine.computeBreakdown(debt, entries)
        assertEquals("500.00 USD", breakdown.originalPrincipal.formatPlain())
        assertEquals("150.00 USD", breakdown.principalRepaid.formatPlain())
        assertEquals("350.00 USD", breakdown.remainingPrincipal.formatPlain())
        assertEquals(DebtStatus.PARTIALLY_SETTLED, breakdown.derivedStatus)
        assertTrue(breakdown.legalDisclosure.contains("does not provide legal advice"))
    }

    @Test
    fun calculatesSimpleCompoundAndCappedPeriodicAdjustmentsDeterministically() {
        val principal = Money.parse("1000.00", CurrencyCode.EUR)

        // Requires explicit disclosure acknowledgment
        assertFailsWith<IllegalArgumentException> {
            DebtAdjustmentSchedule(
                mode = AdjustmentMode.PERCENTAGE,
                rateOrAmount = DecimalAmount.parse("5"),
                compounding = CompoundingMode.SIMPLE,
                disclosureAcknowledged = false,
            )
        }

        val simple = DebtAdjustmentSchedule(
            mode = AdjustmentMode.PERCENTAGE,
            rateOrAmount = DecimalAmount.parse("5"),
            compounding = CompoundingMode.SIMPLE,
            disclosureAcknowledged = true,
        )
        // 1000 * 5% * 2 = 100.00 EUR
        assertEquals("100.00 EUR", DebtRepaymentEngine.calculatePeriodicAccrual(principal, simple, 2).formatPlain())

        val compound = simple.copy(compounding = CompoundingMode.COMPOUND)
        // 1000 * 1.05^2 - 1000 = 102.50 EUR
        assertEquals("102.50 EUR", DebtRepaymentEngine.calculatePeriodicAccrual(principal, compound, 2).formatPlain())

        val capped = compound.copy(cap = Money.parse("80.00", CurrencyCode.EUR))
        assertEquals("80.00 EUR", DebtRepaymentEngine.calculatePeriodicAccrual(principal, capped, 2).formatPlain())
    }
}
