package app.mintara.domain.repository

import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.RepaymentEntry
import kotlinx.coroutines.flow.Flow

interface DebtRepository {
    fun observeDebts(workspaceId: String): Flow<List<DebtRecord>>
    fun observeRepayments(workspaceId: String): Flow<List<RepaymentEntry>>

    suspend fun createDebt(debt: DebtRecord, nowUtc: Long): DebtRecord
    suspend fun recordRepayment(entry: RepaymentEntry, nowUtc: Long): RepaymentEntry
}
