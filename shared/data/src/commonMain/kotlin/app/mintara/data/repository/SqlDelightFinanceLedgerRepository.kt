package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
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
import app.mintara.domain.repository.FinanceLedgerRepository
import app.mintara.domain.repository.NewScheduledIncomeRequest
import app.mintara.domain.repository.NewTransactionRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

@Suppress("LargeClass")
class SqlDelightFinanceLedgerRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : FinanceLedgerRepository {

    override fun observeAccounts(workspaceId: String): Flow<List<FinancialAccount>> =
        database.mintaraQueries.selectActiveAccounts(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    FinancialAccount(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        name = it.name,
                        type = AccountType.valueOf(it.type),
                        currency = currency,
                        openingBalance = Money(it.opening_balance_minor, currency),
                        isArchived = it.is_archived != 0L,
                        sortOrder = it.sort_order.toInt(),
                        createdAtUtc = it.created_at_utc,
                        updatedAtUtc = it.updated_at_utc,
                    )
                }
            }

    override fun observeCategories(workspaceId: String): Flow<List<Category>> =
        database.mintaraQueries.selectCategories(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    Category(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        parentId = it.parent_id,
                        name = it.name,
                        kind = CategoryKind.valueOf(it.kind),
                        iconKey = it.icon_key,
                        colorHex = it.color_hex,
                        isBuiltin = it.is_builtin != 0L,
                    )
                }
            }

    override fun observeTransactions(workspaceId: String): Flow<List<LedgerTransaction>> =
        database.mintaraQueries.selectTransactionsByWorkspace(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    LedgerTransaction(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        accountId = it.account_id,
                        categoryId = it.category_id,
                        kind = TransactionKind.valueOf(it.kind),
                        amount = Money(it.amount_minor, currency),
                        occurredAtUtc = it.occurred_at_utc,
                        payee = it.payee,
                        notes = it.notes,
                        tags = emptyList(),
                        transferId = it.transfer_id,
                        importDedupeHash = it.import_dedupe_hash,
                        isPending = it.is_pending != 0L,
                        createdAtUtc = it.created_at_utc,
                        updatedAtUtc = it.updated_at_utc,
                    )
                }
            }

    override fun observeBudgets(workspaceId: String): Flow<List<Budget>> =
        database.mintaraQueries.selectBudgets(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    Budget(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        name = it.name,
                        categoryId = it.category_id,
                        periodType = it.period_type,
                        startDateIso = it.start_date_iso,
                        endDateIso = it.end_date_iso,
                        limit = Money(it.limit_minor, currency),
                        rolloverEnabled = it.rollover_enabled != 0L,
                        alertThresholdPct = it.alert_threshold_pct.toInt(),
                        isTemplate = it.is_template != 0L,
                        recurrenceDays = it.recurrence_days.toInt().coerceAtLeast(1),
                        anchorUtc = it.anchor_utc,
                    )
                }
            }

    override fun observeScheduledIncomes(workspaceId: String): Flow<List<ScheduledIncome>> =
        database.mintaraQueries.selectScheduledIncomes(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    val mode = runCatching { IncomeRecurrenceMode.valueOf(it.recurrence_mode) }
                        .getOrDefault(IncomeRecurrenceMode.MONTHLY)
                    ScheduledIncome(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        accountId = it.account_id,
                        title = it.title,
                        sourceName = it.source_name,
                        amount = Money(it.amount_minor, currency),
                        recurrenceMode = mode,
                        intervalDays = it.interval_days.toInt().coerceAtLeast(1),
                        nextCreditAtUtc = it.next_credit_at_utc,
                        autoDeposit = it.auto_deposit != 0L,
                        isActive = it.is_active != 0L,
                    )
                }
            }

    override suspend fun createAccount(
        workspaceId: String,
        name: String,
        type: AccountType,
        currency: CurrencyCode,
        openingBalance: Money,
        nowUtc: Long,
    ): FinancialAccount = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Account name must not be empty" }
        require(openingBalance.currency == currency) { "Opening balance currency must match account currency" }
        val id = IdGenerator.newUuid()
        database.mintaraQueries.insertAccount(
            id = id,
            workspace_id = workspaceId,
            name = trimmedName,
            type = type.name,
            currency_code = currency.code,
            opening_balance_minor = openingBalance.minorUnits,
            is_archived = 0L,
            sort_order = 0L,
            created_at_utc = nowUtc,
            updated_at_utc = nowUtc,
        )
        FinancialAccount(
            id = id,
            workspaceId = workspaceId,
            name = trimmedName,
            type = type,
            currency = currency,
            openingBalance = openingBalance,
            createdAtUtc = nowUtc,
            updatedAtUtc = nowUtc,
        )
    }

    override suspend fun archiveAccount(
        workspaceId: String,
        accountId: String,
        archived: Boolean,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            database.mintaraQueries.archiveAccount(
                is_archived = if (archived) 1L else 0L,
                updated_at_utc = nowUtc,
                id = accountId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun updateAccount(
        workspaceId: String,
        accountId: String,
        name: String,
        type: AccountType,
        openingBalance: Money,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Account name must not be empty" }
            val existing = requireNotNull(
                database.mintaraQueries.selectAccountById(accountId, workspaceId).executeAsOneOrNull(),
            ) { "Account not found" }
            require(existing.currency_code == openingBalance.currency.code) { "Account currency mismatch" }
            database.mintaraQueries.updateAccount(
                name = trimmed,
                type = type.name,
                opening_balance_minor = openingBalance.minorUnits,
                updated_at_utc = nowUtc,
                id = accountId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun deleteAccount(workspaceId: String, accountId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.mintaraQueries.softDeleteAccount(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                id = accountId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun recordTransaction(request: NewTransactionRequest): LedgerTransaction =
        withContext(ioDispatcher) {
            require(request.kind != TransactionKind.TRANSFER_IN && request.kind != TransactionKind.TRANSFER_OUT) {
                "Use recordTransfer() for transfers so both legs remain atomic"
            }
            require(request.amount.isPositive) { "Transaction amount must be positive" }
            val account = requireNotNull(
                database.mintaraQueries.selectAccountById(request.accountId, request.workspaceId).executeAsOneOrNull(),
            ) { "Account not found in workspace" }
            require(account.currency_code == request.amount.currency.code) {
                "Transaction currency ${request.amount.currency.code} does not match account currency ${account.currency_code}"
            }
            val id = IdGenerator.newUuid()
            database.mintaraQueries.insertTransaction(
                id = id,
                workspace_id = request.workspaceId,
                account_id = request.accountId,
                category_id = request.categoryId,
                kind = request.kind.name,
                amount_minor = request.amount.minorUnits,
                currency_code = request.amount.currency.code,
                occurred_at_utc = request.occurredAtUtc,
                payee = request.payee?.trim()?.ifEmpty { null },
                notes = request.notes?.trim()?.ifEmpty { null },
                tags_json = "[]",
                receipt_file_id = null,
                transfer_id = null,
                import_dedupe_hash = null,
                is_pending = if (request.isPending) 1L else 0L,
                created_at_utc = request.nowUtc,
                updated_at_utc = request.nowUtc,
            )
            LedgerTransaction(
                id = id,
                workspaceId = request.workspaceId,
                accountId = request.accountId,
                categoryId = request.categoryId,
                kind = request.kind,
                amount = request.amount,
                occurredAtUtc = request.occurredAtUtc,
                payee = request.payee?.trim()?.ifEmpty { null },
                notes = request.notes?.trim()?.ifEmpty { null },
                isPending = request.isPending,
                createdAtUtc = request.nowUtc,
                updatedAtUtc = request.nowUtc,
            )
        }

    override suspend fun updateTransaction(
        workspaceId: String,
        transactionId: String,
        kind: TransactionKind,
        amount: Money,
        payee: String?,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            require(amount.isPositive) { "Transaction amount must be positive" }
            database.mintaraQueries.updateTransaction(
                kind = kind.name,
                amount_minor = amount.minorUnits,
                payee = payee?.trim()?.ifEmpty { null },
                updated_at_utc = nowUtc,
                id = transactionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun deleteTransaction(workspaceId: String, transactionId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.mintaraQueries.softDeleteTransaction(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                id = transactionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun recordTransfer(
        workspaceId: String,
        fromAccountId: String,
        toAccountId: String,
        fromAmount: Money,
        toAmount: Money,
        exchangeRateDecimal: String?,
        occurredAtUtc: Long,
        notes: String?,
        nowUtc: Long,
    ): String = withContext(ioDispatcher) {
        require(fromAccountId != toAccountId) { "Transfer source and destination accounts must differ" }
        require(fromAmount.isPositive && toAmount.isPositive) { "Transfer amounts must be positive" }
        val fromAcc = requireNotNull(
            database.mintaraQueries.selectAccountById(fromAccountId, workspaceId).executeAsOneOrNull(),
        ) { "Source account not found" }
        val toAcc = requireNotNull(
            database.mintaraQueries.selectAccountById(toAccountId, workspaceId).executeAsOneOrNull(),
        ) { "Destination account not found" }
        require(fromAcc.currency_code == fromAmount.currency.code) { "Source currency mismatch" }
        require(toAcc.currency_code == toAmount.currency.code) { "Destination currency mismatch" }
        if (fromAmount.currency != toAmount.currency) {
            require(!exchangeRateDecimal.isNullOrBlank()) {
                "Cross-currency transfer requires an explicit exchange rate"
            }
        }
        val transferId = IdGenerator.newUuid()
        val outTxId = IdGenerator.newUuid()
        val inTxId = IdGenerator.newUuid()
        database.transaction {
            database.mintaraQueries.insertTransfer(
                id = transferId,
                workspace_id = workspaceId,
                from_account_id = fromAccountId,
                to_account_id = toAccountId,
                from_amount_minor = fromAmount.minorUnits,
                from_currency_code = fromAmount.currency.code,
                to_amount_minor = toAmount.minorUnits,
                to_currency_code = toAmount.currency.code,
                exchange_rate_decimal = exchangeRateDecimal,
                occurred_at_utc = occurredAtUtc,
                notes = notes?.trim()?.ifEmpty { null },
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            database.mintaraQueries.insertTransaction(
                id = outTxId,
                workspace_id = workspaceId,
                account_id = fromAccountId,
                category_id = null,
                kind = TransactionKind.TRANSFER_OUT.name,
                amount_minor = fromAmount.minorUnits,
                currency_code = fromAmount.currency.code,
                occurred_at_utc = occurredAtUtc,
                payee = "Transfer to ${toAcc.name}",
                notes = notes?.trim()?.ifEmpty { null },
                tags_json = "[]",
                receipt_file_id = null,
                transfer_id = transferId,
                import_dedupe_hash = null,
                is_pending = 0L,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            database.mintaraQueries.insertTransaction(
                id = inTxId,
                workspace_id = workspaceId,
                account_id = toAccountId,
                category_id = null,
                kind = TransactionKind.TRANSFER_IN.name,
                amount_minor = toAmount.minorUnits,
                currency_code = toAmount.currency.code,
                occurred_at_utc = occurredAtUtc,
                payee = "Transfer from ${fromAcc.name}",
                notes = notes?.trim()?.ifEmpty { null },
                tags_json = "[]",
                receipt_file_id = null,
                transfer_id = transferId,
                import_dedupe_hash = null,
                is_pending = 0L,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
        }
        transferId
    }

    override suspend fun createCategory(
        workspaceId: String,
        name: String,
        kind: CategoryKind,
        parentId: String?,
        iconKey: String,
        nowUtc: Long,
    ): Category = withContext(ioDispatcher) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Category name must not be empty" }
        val id = IdGenerator.newUuid()
        database.mintaraQueries.insertCategory(
            id = id,
            workspace_id = workspaceId,
            parent_id = parentId,
            name = trimmed,
            kind = kind.name,
            icon_key = iconKey,
            color_hex = null,
            is_builtin = 0L,
            created_at_utc = nowUtc,
            updated_at_utc = nowUtc,
        )
        Category(
            id = id,
            workspaceId = workspaceId,
            parentId = parentId,
            name = trimmed,
            kind = kind,
            iconKey = iconKey,
        )
    }

    override suspend fun mergeCategory(
        workspaceId: String,
        sourceCategoryId: String,
        targetCategoryId: String,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            require(sourceCategoryId != targetCategoryId) { "Cannot merge category into itself" }
            database.transaction {
                database.mintaraQueries.reassignCategoryTransactions(
                    category_id = targetCategoryId,
                    updated_at_utc = nowUtc,
                    workspace_id = workspaceId,
                    category_id_ = sourceCategoryId,
                )
                database.mintaraQueries.softDeleteCategory(
                    deleted_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                    id = sourceCategoryId,
                    workspace_id = workspaceId,
                )
            }
        }
    }

    @Suppress("LongParameterList")
    override suspend fun createBudget(
        workspaceId: String,
        name: String,
        categoryId: String?,
        startDateIso: String,
        endDateIso: String,
        limit: Money,
        rolloverEnabled: Boolean,
        alertThresholdPct: Int,
        nowUtc: Long,
        periodType: String,
        recurrenceDays: Int,
    ): Budget = withContext(ioDispatcher) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Budget name must not be empty" }
        require(limit.isPositive) { "Budget limit must be positive" }
        require(alertThresholdPct in 1..100) { "Alert threshold must be 1..100" }
        val normalizedPeriod = if (periodType == "CUSTOM") "CUSTOM" else "MONTHLY"
        val cleanDays = if (normalizedPeriod == "MONTHLY") 30 else recurrenceDays.coerceIn(1, 3650)
        val anchorUtc = parseIsoDateUtcOrDefault(startDateIso, nowUtc - (nowUtc % 86_400_000L))
        val id = IdGenerator.newUuid()
        database.mintaraQueries.insertBudget(
            id = id,
            workspace_id = workspaceId,
            name = trimmed,
            category_id = categoryId,
            period_type = normalizedPeriod,
            start_date_iso = startDateIso,
            end_date_iso = endDateIso,
            limit_minor = limit.minorUnits,
            currency_code = limit.currency.code,
            rollover_enabled = if (rolloverEnabled) 1L else 0L,
            alert_threshold_pct = alertThresholdPct.toLong(),
            is_template = 0L,
            recurrence_days = cleanDays.toLong(),
            anchor_utc = anchorUtc,
            created_at_utc = nowUtc,
            updated_at_utc = nowUtc,
        )
        Budget(
            id = id,
            workspaceId = workspaceId,
            name = trimmed,
            categoryId = categoryId,
            periodType = normalizedPeriod,
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            limit = limit,
            rolloverEnabled = rolloverEnabled,
            alertThresholdPct = alertThresholdPct,
            recurrenceDays = cleanDays,
            anchorUtc = anchorUtc,
        )
    }

    @Suppress("LongParameterList")
    override suspend fun updateBudget(
        workspaceId: String,
        budgetId: String,
        name: String,
        limit: Money,
        nowUtc: Long,
        periodType: String,
        recurrenceDays: Int,
        startDateIso: String?,
    ) {
        withContext(ioDispatcher) {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Budget name must not be empty" }
            require(limit.isPositive) { "Budget limit must be positive" }
            val normalizedPeriod = if (periodType == "CUSTOM") "CUSTOM" else "MONTHLY"
            val cleanDays = if (normalizedPeriod == "MONTHLY") 30 else recurrenceDays.coerceIn(1, 3650)
            val existing = database.mintaraQueries.selectBudgets(workspaceId).executeAsList().firstOrNull { it.id == budgetId }
            val resolvedStartIso = startDateIso?.trim()?.ifBlank { null } ?: existing?.start_date_iso ?: "2026-12-19"
            val anchorUtc = parseIsoDateUtcOrDefault(resolvedStartIso, existing?.anchor_utc ?: (nowUtc - (nowUtc % 86_400_000L)))
            database.mintaraQueries.updateBudget(
                name = trimmed,
                limit_minor = limit.minorUnits,
                period_type = normalizedPeriod,
                recurrence_days = cleanDays.toLong(),
                start_date_iso = resolvedStartIso,
                anchor_utc = anchorUtc,
                updated_at_utc = nowUtc,
                id = budgetId,
                workspace_id = workspaceId,
            )
        }
    }

    private fun parseIsoDateUtcOrDefault(iso: String, fallbackUtc: Long): Long =
        runCatching { LocalDate.parse(iso.trim()).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() }
            .getOrDefault(fallbackUtc)

    override suspend fun deleteBudget(workspaceId: String, budgetId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.mintaraQueries.softDeleteBudget(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                id = budgetId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun createScheduledIncome(request: NewScheduledIncomeRequest): ScheduledIncome =
        withContext(ioDispatcher) {
            val cleanTitle = request.title.trim()
            require(cleanTitle.isNotEmpty()) { "Income title must not be empty" }
            require(request.amount.isPositive) { "Income amount must be positive" }
            val acc = requireNotNull(
                database.mintaraQueries.selectAccountById(request.accountId, request.workspaceId).executeAsOneOrNull(),
            ) { "Target account not found" }
            require(acc.currency_code == request.amount.currency.code) { "Account currency mismatch" }
            val cleanDays = when (request.recurrenceMode) {
                IncomeRecurrenceMode.WEEKLY -> 7
                IncomeRecurrenceMode.MONTHLY -> 30
                IncomeRecurrenceMode.CUSTOM_DAYS -> request.intervalDays.coerceIn(1, 3650)
            }
            val id = IdGenerator.newUuid()
            database.mintaraQueries.insertScheduledIncome(
                id = id,
                workspace_id = request.workspaceId,
                account_id = request.accountId,
                title = cleanTitle,
                source_name = request.sourceName.trim().ifEmpty { cleanTitle },
                amount_minor = request.amount.minorUnits,
                currency_code = request.amount.currency.code,
                recurrence_mode = request.recurrenceMode.name,
                interval_days = cleanDays.toLong(),
                next_credit_at_utc = request.nextCreditAtUtc,
                auto_deposit = if (request.autoDeposit) 1L else 0L,
                created_at_utc = request.nowUtc,
                updated_at_utc = request.nowUtc,
            )
            ScheduledIncome(
                id = id,
                workspaceId = request.workspaceId,
                accountId = request.accountId,
                title = cleanTitle,
                sourceName = request.sourceName.trim().ifEmpty { cleanTitle },
                amount = request.amount,
                recurrenceMode = request.recurrenceMode,
                intervalDays = cleanDays,
                nextCreditAtUtc = request.nextCreditAtUtc,
                autoDeposit = request.autoDeposit,
            )
        }

    override suspend fun updateScheduledIncome(incomeId: String, request: NewScheduledIncomeRequest) {
        withContext(ioDispatcher) {
            val cleanTitle = request.title.trim()
            require(cleanTitle.isNotEmpty() && request.amount.isPositive) { "Valid title and amount required" }
            val cleanDays = when (request.recurrenceMode) {
                IncomeRecurrenceMode.WEEKLY -> 7
                IncomeRecurrenceMode.MONTHLY -> 30
                IncomeRecurrenceMode.CUSTOM_DAYS -> request.intervalDays.coerceIn(1, 3650)
            }
            database.mintaraQueries.updateScheduledIncome(
                title = cleanTitle,
                source_name = request.sourceName.trim().ifEmpty { cleanTitle },
                account_id = request.accountId,
                amount_minor = request.amount.minorUnits,
                currency_code = request.amount.currency.code,
                recurrence_mode = request.recurrenceMode.name,
                interval_days = cleanDays.toLong(),
                auto_deposit = if (request.autoDeposit) 1L else 0L,
                updated_at_utc = request.nowUtc,
                id = incomeId,
                workspace_id = request.workspaceId,
            )
        }
    }

    override suspend fun collectScheduledIncomeNow(
        workspaceId: String,
        incomeId: String,
        nowUtc: Long,
    ): LedgerTransaction? = withContext(ioDispatcher) {
        val row = database.mintaraQueries.selectScheduledIncomes(workspaceId)
            .executeAsList()
            .firstOrNull { it.id == incomeId }
            ?: return@withContext null
        val acc = database.mintaraQueries.selectAccountById(row.account_id, workspaceId).executeAsOneOrNull()
            ?: return@withContext null
        val amount = Money(row.amount_minor, CurrencyCode(acc.currency_code))
        val txId = IdGenerator.newUuid()
        val intervalMs = row.interval_days.coerceAtLeast(1L) * 86_400_000L
        val baseNext = maxOf(row.next_credit_at_utc, nowUtc)
        val nextUtc = baseNext + intervalMs
        database.transaction {
            database.mintaraQueries.insertTransaction(
                id = txId,
                workspace_id = workspaceId,
                account_id = acc.id,
                category_id = null,
                kind = TransactionKind.INCOME.name,
                amount_minor = amount.minorUnits,
                currency_code = amount.currency.code,
                occurred_at_utc = nowUtc,
                payee = row.title,
                notes = "Scheduled income (${row.source_name})",
                tags_json = "[]",
                receipt_file_id = null,
                transfer_id = null,
                import_dedupe_hash = null,
                is_pending = 0L,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            database.mintaraQueries.advanceScheduledIncomeNextDate(
                next_credit_at_utc = nextUtc,
                updated_at_utc = nowUtc,
                id = incomeId,
                workspace_id = workspaceId,
            )
        }
        LedgerTransaction(
            id = txId,
            workspaceId = workspaceId,
            accountId = acc.id,
            kind = TransactionKind.INCOME,
            amount = amount,
            occurredAtUtc = nowUtc,
            payee = row.title,
            createdAtUtc = nowUtc,
            updatedAtUtc = nowUtc,
        )
    }

    override suspend fun deleteScheduledIncome(workspaceId: String, incomeId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.mintaraQueries.softDeleteScheduledIncome(
                updated_at_utc = nowUtc,
                id = incomeId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun commitCsvImport(
        workspaceId: String,
        accountId: String,
        rows: List<CsvImportPreviewRow>,
        nowUtc: Long,
    ): Int = withContext(ioDispatcher) {
        var inserted = 0
        val validRows = rows.filter { it.error == null && !it.isDuplicate }
        database.transaction {
            for (row in validRows) {
                val exists = database.mintaraQueries
                    .findTransactionByDedupeHash(workspaceId, row.dedupeHash)
                    .executeAsOneOrNull()
                if (exists == null) {
                    database.mintaraQueries.insertTransaction(
                        id = IdGenerator.newUuid(),
                        workspace_id = workspaceId,
                        account_id = accountId,
                        category_id = null,
                        kind = row.kind.name,
                        amount_minor = row.amount.minorUnits,
                        currency_code = row.amount.currency.code,
                        occurred_at_utc = row.occurredAtUtc,
                        payee = row.payee,
                        notes = row.notes,
                        tags_json = "[]",
                        receipt_file_id = null,
                        transfer_id = null,
                        import_dedupe_hash = row.dedupeHash,
                        is_pending = 0L,
                        created_at_utc = nowUtc,
                        updated_at_utc = nowUtc,
                    )
                    inserted++
                }
            }
        }
        inserted
    }
}
