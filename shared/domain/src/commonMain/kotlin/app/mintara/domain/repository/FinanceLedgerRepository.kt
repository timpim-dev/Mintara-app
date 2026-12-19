package app.mintara.domain.repository

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.domain.finance.CsvImportPreviewRow
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.Budget
import app.mintara.domain.model.Category
import app.mintara.domain.model.CategoryKind
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.IncomeRecurrenceMode
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.ScheduledIncome
import app.mintara.domain.model.TransactionKind
import kotlinx.coroutines.flow.Flow

data class NewScheduledIncomeRequest(
    val workspaceId: String,
    val accountId: String,
    val title: String,
    val sourceName: String,
    val amount: Money,
    val recurrenceMode: IncomeRecurrenceMode,
    val intervalDays: Int,
    val nextCreditAtUtc: Long,
    val autoDeposit: Boolean = true,
    val nowUtc: Long,
)

data class NewTransactionRequest(
    val workspaceId: String,
    val accountId: String,
    val categoryId: String?,
    val kind: TransactionKind,
    val amount: Money,
    val occurredAtUtc: Long,
    val payee: String?,
    val notes: String?,
    val isPending: Boolean = false,
    val nowUtc: Long,
)

@Suppress("TooManyFunctions")
interface FinanceLedgerRepository {
    fun observeAccounts(workspaceId: String): Flow<List<FinancialAccount>>
    fun observeCategories(workspaceId: String): Flow<List<Category>>
    fun observeTransactions(workspaceId: String): Flow<List<LedgerTransaction>>
    fun observeBudgets(workspaceId: String): Flow<List<Budget>>
    fun observeScheduledIncomes(workspaceId: String): Flow<List<ScheduledIncome>>

    suspend fun createAccount(
        workspaceId: String,
        name: String,
        type: AccountType,
        currency: CurrencyCode,
        openingBalance: Money,
        nowUtc: Long,
    ): FinancialAccount

    suspend fun archiveAccount(workspaceId: String, accountId: String, archived: Boolean, nowUtc: Long)

    suspend fun updateAccount(
        workspaceId: String,
        accountId: String,
        name: String,
        type: AccountType,
        openingBalance: Money,
        nowUtc: Long,
    )

    suspend fun deleteAccount(workspaceId: String, accountId: String, nowUtc: Long)

    suspend fun recordTransaction(request: NewTransactionRequest): LedgerTransaction

    suspend fun updateTransaction(
        workspaceId: String,
        transactionId: String,
        kind: TransactionKind,
        amount: Money,
        payee: String?,
        nowUtc: Long,
    )

    suspend fun deleteTransaction(workspaceId: String, transactionId: String, nowUtc: Long)

    suspend fun recordTransfer(
        workspaceId: String,
        fromAccountId: String,
        toAccountId: String,
        fromAmount: Money,
        toAmount: Money,
        exchangeRateDecimal: String?,
        occurredAtUtc: Long,
        notes: String?,
        nowUtc: Long,
    ): String

    suspend fun createCategory(
        workspaceId: String,
        name: String,
        kind: CategoryKind,
        parentId: String? = null,
        iconKey: String = "tag",
        nowUtc: Long,
    ): Category

    suspend fun mergeCategory(
        workspaceId: String,
        sourceCategoryId: String,
        targetCategoryId: String,
        nowUtc: Long,
    )

    @Suppress("LongParameterList")
    suspend fun createBudget(
        workspaceId: String,
        name: String,
        categoryId: String?,
        startDateIso: String,
        endDateIso: String,
        limit: Money,
        rolloverEnabled: Boolean,
        alertThresholdPct: Int,
        nowUtc: Long,
        periodType: String = "MONTHLY",
        recurrenceDays: Int = 30,
    ): Budget

    @Suppress("LongParameterList")
    suspend fun updateBudget(
        workspaceId: String,
        budgetId: String,
        name: String,
        limit: Money,
        nowUtc: Long,
        periodType: String = "MONTHLY",
        recurrenceDays: Int = 30,
        startDateIso: String? = null,
    )

    suspend fun deleteBudget(workspaceId: String, budgetId: String, nowUtc: Long)

    suspend fun createScheduledIncome(request: NewScheduledIncomeRequest): ScheduledIncome

    suspend fun updateScheduledIncome(incomeId: String, request: NewScheduledIncomeRequest)

    suspend fun collectScheduledIncomeNow(workspaceId: String, incomeId: String, nowUtc: Long): LedgerTransaction?

    suspend fun deleteScheduledIncome(workspaceId: String, incomeId: String, nowUtc: Long)

    suspend fun commitCsvImport(
        workspaceId: String,
        accountId: String,
        rows: List<CsvImportPreviewRow>,
        nowUtc: Long,
    ): Int
}
