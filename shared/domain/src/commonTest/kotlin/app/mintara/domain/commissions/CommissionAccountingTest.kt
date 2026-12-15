package app.mintara.domain.commissions

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommissionAccountingTest {

    @Test
    fun calculatesDepositsPartialsRefundsAndRemainingBalanceExactly() {
        val comm = Commission(
            id = "c1",
            workspaceId = "ws-1",
            clientName = "Alex",
            title = "Custom Resin Statue",
            type = CommissionType.PRINT_3D,
            status = CommissionStatus.IN_PROGRESS,
            quotedPrice = Money.parse("200.00", CurrencyCode.USD),
            acceptedPrice = Money.parse("180.00", CurrencyCode.USD),
            depositRequested = Money.parse("50.00", CurrencyCode.USD),
        )
        val payments = listOf(
            CommissionPayment("p1", "ws-1", "c1", CommissionPaymentKind.DEPOSIT, Money.parse("50.00", CurrencyCode.USD), 1000L),
            CommissionPayment("p2", "ws-1", "c1", CommissionPaymentKind.PARTIAL, Money.parse("60.00", CurrencyCode.USD), 2000L),
            CommissionPayment("p3", "ws-1", "c1", CommissionPaymentKind.REFUND, Money.parse("10.00", CurrencyCode.USD), 3000L),
        )
        val bal = CommissionAccountingEngine.calculateBalance(comm, payments)
        assertEquals("110.00 USD", bal.totalReceived.formatPlain())
        assertEquals("10.00 USD", bal.totalRefunded.formatPlain())
        assertEquals("100.00 USD", bal.netPaid.formatPlain())
        assertEquals("80.00 USD", bal.remainingBalance.formatPlain())
        assertTrue(bal.isDepositSatisfied)
        assertFalse(bal.isFullyPaid)
    }

    @Test
    fun enforcesValidWorkflowStateTransitions() {
        assertTrue(CommissionAccountingEngine.isValidTransition(CommissionStatus.INQUIRY, CommissionStatus.QUOTED))
        assertTrue(CommissionAccountingEngine.isValidTransition(CommissionStatus.AWAITING_APPROVAL, CommissionStatus.REVISION))
        assertFalse(CommissionAccountingEngine.isValidTransition(CommissionStatus.DELIVERED, CommissionStatus.CANCELLED))
        assertFalse(CommissionAccountingEngine.isValidTransition(CommissionStatus.CANCELLED, CommissionStatus.IN_PROGRESS))
    }
}
