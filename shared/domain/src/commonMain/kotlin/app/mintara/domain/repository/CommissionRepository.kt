package app.mintara.domain.repository

import app.mintara.core.money.Money
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionMessage
import app.mintara.domain.commissions.CommissionPayment
import app.mintara.domain.commissions.CommissionPaymentKind
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.LocalCommissionLink
import kotlinx.coroutines.flow.Flow

interface CommissionRepository {
    fun observeCommissions(workspaceId: String): Flow<List<Commission>>
    fun observePayments(workspaceId: String): Flow<List<CommissionPayment>>
    fun observeMessages(workspaceId: String, commissionId: String): Flow<List<CommissionMessage>>
    fun observeLinks(workspaceId: String): Flow<List<LocalCommissionLink>>

    suspend fun createCommission(commission: Commission, nowUtc: Long): Commission
    suspend fun transitionStatus(workspaceId: String, commissionId: String, nextStatus: CommissionStatus, nowUtc: Long)
    suspend fun setStatusDirect(workspaceId: String, commissionId: String, status: CommissionStatus, nowUtc: Long)
    suspend fun sendMessage(
        workspaceId: String,
        commissionId: String,
        senderRole: String,
        body: String,
        nowUtc: Long,
    ): CommissionMessage

    suspend fun createLink(
        workspaceId: String,
        title: String,
        allowedTypes: String,
        nowUtc: Long,
    ): LocalCommissionLink

    suspend fun revokeLink(workspaceId: String, linkId: String)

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
