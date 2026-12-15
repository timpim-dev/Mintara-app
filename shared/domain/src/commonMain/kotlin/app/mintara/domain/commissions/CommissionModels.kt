package app.mintara.domain.commissions

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import kotlinx.serialization.Serializable

enum class CommissionType(val label: String) {
    ART("Art"),
    PRINT_3D("3D Print"),
    DESIGN("Design"),
    WRITING("Writing"),
    REPAIR("Repair"),
    CUSTOM("Custom"),
}

enum class CommissionStatus(val label: String) {
    INQUIRY("Inquiry"),
    REQUESTED("Requested"),
    QUOTED("Quoted"),
    ACCEPTED("Accepted"),
    IN_PROGRESS("In Progress"),
    AWAITING_APPROVAL("Awaiting Approval"),
    REVISION("Revision"),
    COMPLETED("Completed"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled"),
}

enum class CommissionPaymentKind(val label: String) {
    DEPOSIT("Deposit"),
    PARTIAL("Partial"),
    INSTALLMENT("Installment"),
    FULL("Full"),
    REFUND("Refund"),
}

@Serializable
data class Commission(
    val id: String,
    val workspaceId: String,
    val clientId: String? = null,
    val clientName: String,
    val clientContact: String? = null,
    val title: String,
    val description: String? = null,
    val type: CommissionType,
    val status: CommissionStatus = CommissionStatus.INQUIRY,
    val quotedPrice: Money,
    val acceptedPrice: Money? = null,
    val depositRequested: Money = Money.zero(quotedPrice.currency),
    val dueDateIso: String? = null,
    val deliveredAtUtc: Long? = null,
    val revisionCount: Int = 0,
    val internalNotes: String? = null,
    val clientVisibleNotes: String? = null,
    val linkedEstimateId: String? = null,
) {
    init {
        require(clientName.isNotBlank()) { "Client name must not be blank" }
        require(title.isNotBlank()) { "Commission title must not be blank" }
        require(quotedPrice.minorUnits >= 0L) { "Quoted price cannot be negative" }
        acceptedPrice?.let { require(it.currency == quotedPrice.currency) { "Accepted price currency mismatch" } }
        require(depositRequested.currency == quotedPrice.currency) { "Deposit currency mismatch" }
    }

    val effectivePrice: Money get() = acceptedPrice ?: quotedPrice
}

@Serializable
data class CommissionMessage(
    val id: String,
    val workspaceId: String,
    val commissionId: String,
    val senderRole: String, // "MAKER" or "CLIENT"
    val body: String,
    val sentAtUtc: Long,
)

@Serializable
data class LocalCommissionLink(
    val id: String,
    val workspaceId: String,
    val token: String,
    val title: String,
    val allowedTypes: String,
    val isActive: Boolean,
    val createdAtUtc: Long,
)

@Serializable
data class CommissionPayment(
    val id: String,
    val workspaceId: String,
    val commissionId: String,
    val kind: CommissionPaymentKind,
    val amount: Money,
    val paidAtUtc: Long,
    val linkedTransactionId: String? = null,
    val notes: String? = null,
) {
    init {
        require(amount.isPositive) { "Commission payment amount must be positive" }
    }
}

data class CommissionBalanceSummary(
    val commission: Commission,
    val totalReceived: Money,
    val totalRefunded: Money,
    val netPaid: Money,
    val remainingBalance: Money,
    val isDepositSatisfied: Boolean,
    val isFullyPaid: Boolean,
)

data class CommissionRevenueOverview(
    val currency: CurrencyCode,
    val collectedNetRevenue: Money,
    val outstandingBalance: Money,
    val activeCommissionCount: Int,
)

object CommissionAccountingEngine {

    private val TERMINAL_STATUSES = setOf(CommissionStatus.DELIVERED, CommissionStatus.CANCELLED)

    fun isValidTransition(from: CommissionStatus, to: CommissionStatus): Boolean {
        if (from == to) return true
        if (from == CommissionStatus.CANCELLED) return false
        if (to == CommissionStatus.CANCELLED) return from != CommissionStatus.DELIVERED
        return when (from) {
            CommissionStatus.INQUIRY -> to in setOf(CommissionStatus.REQUESTED, CommissionStatus.QUOTED)
            CommissionStatus.REQUESTED -> to in setOf(CommissionStatus.QUOTED, CommissionStatus.ACCEPTED)
            CommissionStatus.QUOTED -> to in setOf(CommissionStatus.ACCEPTED, CommissionStatus.IN_PROGRESS)
            CommissionStatus.ACCEPTED -> to in setOf(CommissionStatus.IN_PROGRESS)
            CommissionStatus.IN_PROGRESS -> to in setOf(CommissionStatus.AWAITING_APPROVAL, CommissionStatus.COMPLETED)
            CommissionStatus.AWAITING_APPROVAL -> to in setOf(CommissionStatus.REVISION, CommissionStatus.COMPLETED)
            CommissionStatus.REVISION -> to in setOf(CommissionStatus.AWAITING_APPROVAL, CommissionStatus.COMPLETED)
            CommissionStatus.COMPLETED -> to in setOf(CommissionStatus.DELIVERED, CommissionStatus.REVISION)
            CommissionStatus.DELIVERED, CommissionStatus.CANCELLED -> false
        }
    }

    fun calculateBalance(
        commission: Commission,
        payments: List<CommissionPayment>,
    ): CommissionBalanceSummary {
        val currency = commission.quotedPrice.currency
        var received = Money.zero(currency)
        var refunded = Money.zero(currency)

        for (payment in payments.filter { it.commissionId == commission.id }) {
            require(payment.amount.currency == currency) {
                "Payment currency ${payment.amount.currency.code} does not match commission ${currency.code}"
            }
            if (payment.kind == CommissionPaymentKind.REFUND) {
                refunded += payment.amount
            } else {
                received += payment.amount
            }
        }

        val netPaid = received - refunded
        val remaining = commission.effectivePrice - netPaid
        val clampedRemaining = if (remaining.isNegative) Money.zero(currency) else remaining
        return CommissionBalanceSummary(
            commission = commission,
            totalReceived = received,
            totalRefunded = refunded,
            netPaid = netPaid,
            remainingBalance = clampedRemaining,
            isDepositSatisfied = netPaid.minorUnits >= commission.depositRequested.minorUnits,
            isFullyPaid = commission.effectivePrice.isPositive && remaining.minorUnits <= 0L,
        )
    }

    fun summarizeRevenueByCurrency(
        commissions: List<Commission>,
        payments: List<CommissionPayment>,
    ): Map<CurrencyCode, CommissionRevenueOverview> {
        val result = linkedMapOf<CurrencyCode, CommissionRevenueOverview>()
        for ((currency, group) in commissions.groupBy { it.quotedPrice.currency }) {
            var collected = Money.zero(currency)
            var outstanding = Money.zero(currency)
            var activeCount = 0
            for (comm in group) {
                val bal = calculateBalance(comm, payments)
                collected += bal.netPaid
                if (comm.status != CommissionStatus.CANCELLED) {
                    outstanding += bal.remainingBalance
                }
                if (comm.status !in TERMINAL_STATUSES) {
                    activeCount++
                }
            }
            result[currency] = CommissionRevenueOverview(
                currency = currency,
                collectedNetRevenue = collected,
                outstandingBalance = outstanding,
                activeCommissionCount = activeCount,
            )
        }
        return result
    }
}
