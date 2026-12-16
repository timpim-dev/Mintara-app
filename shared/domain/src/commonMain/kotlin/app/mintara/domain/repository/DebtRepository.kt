package app.mintara.domain.repository

import app.mintara.core.money.Money
import app.mintara.domain.debts.DebtAdjustmentSchedule
import app.mintara.domain.debts.DebtDirection
import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.RepaymentEntry
import kotlinx.coroutines.flow.Flow

interface DebtRepository {
    fun observeDebts(workspaceId: String): Flow<List<DebtRecord>>
    fun observeRepayments(workspaceId: String): Flow<List<RepaymentEntry>>
    fun observeSchedules(workspaceId: String): Flow<Map<String, DebtAdjustmentSchedule>>

    suspend fun createDebt(debt: DebtRecord, nowUtc: Long): DebtRecord
    suspend fun updateDebt(
        workspaceId: String,
        debtId: String,
        counterpartyName: String,
        direction: DebtDirection,
        principal: Money,
        nowUtc: Long,
    )
    suspend fun deleteDebt(workspaceId: String, debtId: String, nowUtc: Long)
    suspend fun saveAdjustmentSchedule(
        workspaceId: String,
        debtId: String,
        schedule: DebtAdjustmentSchedule,
        intervalUnit: String,
        startDateIso: String,
        nowUtc: Long,
    )
    suspend fun recordRepayment(entry: RepaymentEntry, nowUtc: Long): RepaymentEntry
}
