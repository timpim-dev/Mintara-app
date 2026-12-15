package app.mintara.domain.repository

import app.mintara.core.money.Money
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionPayment
import app.mintara.domain.commissions.CommissionPaymentKind
import app.mintara.domain.commissions.CommissionStatus
import kotlinx.coroutines.flow.Flow

interface CommissionRepository {
    fun observeCommissions(workspaceId: String): Flow<List<Commission>>
    fun observePayments(workspaceId: String): Flow<List<CommissionPayment>>

    suspend fun createCommission(commission: Commission, nowUtc: Long): Commission
    suspend fun transitionStatus(workspaceId: String, commissionId: String, nextStatus: CommissionStatus, nowUtc: Long)

    /**
     * Records a deposit, partial payment, installment, full payment, or refund.
     * When [reconcileAccountId] is provided, atomically creates the matching INCOME (or EXPENSE for refund)
     * entry in `financial_transaction` and links them inside one SQLite transaction.
     */
    suspend fun recordPayment(
        workspaceId: String,
        commissionId: String,
        kind: CommissionPaymentKind,
        amount: Money,
        reconcileAccountId: String?,
        notes: String?,
        nowUtc: Long,
    ): CommissionPayment

    suspend fun linkEstimate(
        workspaceId: String,
        commissionId: String,
        estimateId: String,
        newQuotedPrice: Money,
        nowUtc: Long,
    )
}
