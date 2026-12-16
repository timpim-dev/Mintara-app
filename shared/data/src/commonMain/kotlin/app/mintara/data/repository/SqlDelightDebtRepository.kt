package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
import app.mintara.domain.debts.AdjustmentMode
import app.mintara.domain.debts.CompoundingMode
import app.mintara.domain.debts.DayCountConvention
import app.mintara.domain.debts.DebtAdjustmentSchedule
import app.mintara.domain.debts.DebtCategory
import app.mintara.domain.debts.DebtDirection
import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.DebtRepaymentEngine
import app.mintara.domain.debts.DebtStatus
import app.mintara.domain.debts.RepaymentEntry
import app.mintara.domain.debts.RepaymentKind
import app.mintara.domain.repository.DebtRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SqlDelightDebtRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : DebtRepository {

    override fun observeDebts(workspaceId: String): Flow<List<DebtRecord>> =
        database.debtsQueries.selectDebts(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    DebtRecord(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        counterpartyName = it.counterparty_name,
                        direction = DebtDirection.valueOf(it.direction),
                        category = DebtCategory.valueOf(it.category),
                        principal = Money(it.principal_minor, CurrencyCode(it.currency_code)),
                        description = it.description,
                        dueDateIso = it.due_date_iso,
                        status = DebtStatus.valueOf(it.status),
                        notes = it.notes,
                    )
                }
            }

    override fun observeRepayments(workspaceId: String): Flow<List<RepaymentEntry>> =
        database.debtsQueries.selectRepayments(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    RepaymentEntry(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        debtId = it.debt_id,
                        kind = RepaymentKind.valueOf(it.kind),
                        principalAllocated = Money(it.principal_allocated_minor, currency),
                        adjustmentAllocated = Money(it.adjustment_allocated_minor, currency),
                        feeAllocated = Money(it.fee_allocated_minor, currency),
                        occurredAtUtc = it.occurred_at_utc,
                        confirmedManually = it.confirmed_manually != 0L,
                        notes = it.notes,
                    )
                }
            }

    override fun observeSchedules(workspaceId: String): Flow<Map<String, DebtAdjustmentSchedule>> =
        database.debtsQueries.selectAdjustmentSchedules(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.associate { row ->
                    val debtRow = database.debtsQueries.selectDebtById(row.debt_id, workspaceId).executeAsOneOrNull()
                    val currency = CurrencyCode(debtRow?.currency_code ?: "USD")
                    row.debt_id to DebtAdjustmentSchedule(
                        mode = AdjustmentMode.valueOf(row.mode),
                        rateOrAmount = DecimalAmount.parse(row.rate_or_amount_decimal),
                        compounding = CompoundingMode.valueOf(row.compounding),
                        dayCountConvention = DayCountConvention.valueOf(row.day_count_convention),
                        cap = row.cap_minor?.let { Money(it, currency) },
                        disclosureAcknowledged = row.disclosure_acknowledged_at_utc > 0L,
                    )
                }
            }

    override suspend fun createDebt(debt: DebtRecord, nowUtc: Long): DebtRecord =
        withContext(ioDispatcher) {
            database.debtsQueries.insertDebt(
                id = debt.id,
                workspace_id = debt.workspaceId,
                counterparty_name = debt.counterpartyName.trim(),
                direction = debt.direction.name,
                category = debt.category.name,
                principal_minor = debt.principal.minorUnits,
                currency_code = debt.principal.currency.code,
                description = debt.description,
                due_date_iso = debt.dueDateIso,
                status = debt.status.name,
                notes = debt.notes,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            debt
        }

    override suspend fun updateDebt(
        workspaceId: String,
        debtId: String,
        counterpartyName: String,
        direction: DebtDirection,
        principal: Money,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            val trimmed = counterpartyName.trim()
            require(trimmed.isNotEmpty()) { "Name must not be empty" }
            require(principal.isPositive) { "Principal must be positive" }
            database.debtsQueries.updateDebtDetails(
                counterparty_name = trimmed,
                direction = direction.name,
                principal_minor = principal.minorUnits,
                updated_at_utc = nowUtc,
                id = debtId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun deleteDebt(workspaceId: String, debtId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.transaction {
                database.debtsQueries.softDeleteSchedulesForDebt(
                    deleted_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                    debt_id = debtId,
                    workspace_id = workspaceId,
                )
                database.debtsQueries.softDeleteDebt(
                    deleted_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                    id = debtId,
                    workspace_id = workspaceId,
                )
            }
        }
    }

    override suspend fun saveAdjustmentSchedule(
        workspaceId: String,
        debtId: String,
        schedule: DebtAdjustmentSchedule,
        intervalUnit: String,
        startDateIso: String,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            database.debtsQueries.insertAdjustmentSchedule(
                id = IdGenerator.newUuid(),
                workspace_id = workspaceId,
                debt_id = debtId,
                mode = schedule.mode.name,
                rate_or_amount_decimal = schedule.rateOrAmount.toPlainString(),
                interval_unit = intervalUnit,
                interval_count = 1L,
                compounding = schedule.compounding.name,
                day_count_convention = schedule.dayCountConvention.name,
                cap_minor = schedule.cap?.minorUnits,
                start_date_iso = startDateIso,
                disclosure_acknowledged_at_utc = nowUtc,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
        }
    }

    override suspend fun recordRepayment(entry: RepaymentEntry, nowUtc: Long): RepaymentEntry =
        withContext(ioDispatcher) {
            val debtRow = requireNotNull(
                database.debtsQueries.selectDebtById(entry.debtId, entry.workspaceId).executeAsOneOrNull(),
            ) { "Debt record not found" }
            val currency = CurrencyCode(debtRow.currency_code)
            require(entry.principalAllocated.currency == currency) { "Repayment currency mismatch" }

            database.transaction {
                database.debtsQueries.insertRepayment(
                    id = entry.id,
                    workspace_id = entry.workspaceId,
                    debt_id = entry.debtId,
                    kind = entry.kind.name,
                    principal_allocated_minor = entry.principalAllocated.minorUnits,
                    adjustment_allocated_minor = entry.adjustmentAllocated.minorUnits,
                    fee_allocated_minor = entry.feeAllocated.minorUnits,
                    currency_code = currency.code,
                    occurred_at_utc = entry.occurredAtUtc,
                    confirmed_manually = if (entry.confirmedManually) 1L else 0L,
                    notes = entry.notes,
                    created_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                )
                val allEntries = database.debtsQueries.selectRepayments(entry.workspaceId).executeAsList().map {
                    val c = CurrencyCode(it.currency_code)
                    RepaymentEntry(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        debtId = it.debt_id,
                        kind = RepaymentKind.valueOf(it.kind),
                        principalAllocated = Money(it.principal_allocated_minor, c),
                        adjustmentAllocated = Money(it.adjustment_allocated_minor, c),
                        feeAllocated = Money(it.fee_allocated_minor, c),
                        occurredAtUtc = it.occurred_at_utc,
                        confirmedManually = it.confirmed_manually != 0L,
                        notes = it.notes,
                    )
                }
                val debt = DebtRecord(
                    id = debtRow.id,
                    workspaceId = debtRow.workspace_id,
                    counterpartyName = debtRow.counterparty_name,
                    direction = DebtDirection.valueOf(debtRow.direction),
                    category = DebtCategory.valueOf(debtRow.category),
                    principal = Money(debtRow.principal_minor, currency),
                    status = DebtStatus.valueOf(debtRow.status),
                )
                val nextStatus = DebtRepaymentEngine.computeBreakdown(debt, allEntries).derivedStatus
                database.debtsQueries.updateDebtStatus(
                    status = nextStatus.name,
                    updated_at_utc = nowUtc,
                    id = debt.id,
                    workspace_id = debt.workspaceId,
                )
            }
            entry
        }
}
