package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraDialogActionRow
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraWavyLinearIndicator
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.finance.LedgerAccountingEngine
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.Budget
import app.mintara.domain.model.Category
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.ScheduledIncome
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.repository.FinanceLedgerRepository
import app.mintara.domain.repository.NewScheduledIncomeRequest
import app.mintara.domain.repository.NewTransactionRequest
import app.mintara.domain.repository.SubscriptionRepository
import app.mintara.domain.subscriptions.Subscription
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private enum class MoneyTab(val label: String) {
    ACCOUNTS("Accounts"),
    TRANSACTIONS("Ledger"),
    BUDGETS("Budgets"),
    SUBSCRIPTIONS("Recurring"),
}

private enum class MoneyDialog {
    ACCOUNT,
    TRANSACTION,
    BUDGET,
    SUBSCRIPTION,
    SCHEDULED_INCOME,
}

@Suppress("LongMethod")
@Composable
fun MoneyFeatureScreen(
    state: WorkspaceFinanceState,
    repository: FinanceLedgerRepository,
    subscriptionRepository: SubscriptionRepository,
) {
    var selectedTab by remember { mutableStateOf(MoneyTab.ACCOUNTS) }
    var recurringSubTab by remember { mutableStateOf(0) } // 0 = Scheduled Incomes, 1 = Recurring Bills
    var activeDialog by remember { mutableStateOf<MoneyDialog?>(null) }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var editingTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    var editingSub by remember { mutableStateOf<Subscription?>(null) }
    var editingIncome by remember { mutableStateOf<ScheduledIncome?>(null) }
    val scope = rememberCoroutineScope()
    val str = LocalStrings.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = str.moneyTitle,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold),
                )
                MintaraTopCrownButton(
                    isPro = AuthSessionUiMemory.cachedAccount?.isProOrSelfHosted == true,
                    onClick = { AuthSessionUiMemory.openProUpgrade() },
                )
            }
        }
        item {
            MintaraExpressiveSegmentedBar(
                options = listOf(str.tabAccounts, str.tabLedger, str.tabBudgets, str.tabRecurring),
                selectedIndex = MoneyTab.entries.indexOf(selectedTab),
                onSelect = { idx -> selectedTab = MoneyTab.entries[idx] },
            )
        }
        when (selectedTab) {
            MoneyTab.ACCOUNTS -> accountsTabItems(
                accounts = state.accounts,
                transactions = state.transactions,
                onAddAccount = { activeDialog = MoneyDialog.ACCOUNT },
                onEditAccount = { editingAccount = it },
                onDeleteAccount = { deletingAccount = it },
            )
            MoneyTab.TRANSACTIONS -> transactionsTabItems(
                accounts = state.accounts,
                transactions = state.transactions,
                onAddTransaction = { activeDialog = MoneyDialog.TRANSACTION },
                onEditTransaction = { editingTx = it },
                onDeleteTransaction = { txId ->
                    scope.launch {
                        repository.deleteTransaction(
                            workspaceId = state.workspace.id,
                            transactionId = txId,
                            nowUtc = MintaraClock.nowEpochMillis(),
                        )
                    }
                },
            )
            MoneyTab.BUDGETS -> budgetsTabItems(
                budgets = state.budgets,
                transactions = state.transactions,
                onAddBudget = { activeDialog = MoneyDialog.BUDGET },
                onEditBudget = { editingBudget = it },
                onDeleteBudget = { bId ->
                    scope.launch { repository.deleteBudget(state.workspace.id, bId, MintaraClock.nowEpochMillis()) }
                },
            )
            MoneyTab.SUBSCRIPTIONS -> {
                item {
                    MintaraExpressiveSegmentedBar(
                        options = listOf("Scheduled Incomes", "Recurring Bills"),
                        selectedIndex = recurringSubTab,
                        onSelect = { recurringSubTab = it },
                    )
                }
                if (recurringSubTab == 0) {
                    scheduledIncomesTabItems(
                        accounts = state.accounts,
                        incomes = state.scheduledIncomes,
                        onAddIncome = { activeDialog = MoneyDialog.SCHEDULED_INCOME },
                        onEditIncome = { editingIncome = it },
                        onCollectNow = { inc ->
                            scope.launch {
                                val now = MintaraClock.nowEpochMillis()
                                repository.collectScheduledIncomeNow(state.workspace.id, inc.id, now)
                            }
                        },
                        onDeleteIncome = { incId ->
                            scope.launch {
                                repository.deleteScheduledIncome(state.workspace.id, incId, MintaraClock.nowEpochMillis())
                            }
                        },
                    )
                } else {
                    subscriptionsTabItems(
                        subscriptions = state.subscriptions,
                        candidates = state.subscriptionCandidates,
                        onAddSubscription = { activeDialog = MoneyDialog.SUBSCRIPTION },
                        onEditSubscription = { editingSub = it },
                        onDeleteSubscription = { subId ->
                            scope.launch {
                                subscriptionRepository.deleteSubscription(state.workspace.id, subId, MintaraClock.nowEpochMillis())
                            }
                        },
                        onScanLocalTransactions = {
                            scope.launch { subscriptionRepository.runLocalFinderScan(state.workspace.id, MintaraClock.nowEpochMillis()) }
                        },
                        onConfirmCandidate = { candId ->
                            scope.launch {
                                subscriptionRepository.confirmCandidate(
                                    state.workspace.id,
                                    candId,
                                    "2027-01-15",
                                    MintaraClock.nowEpochMillis(),
                                )
                            }
                        },
                        onDismissCandidate = { candId ->
                            scope.launch {
                                subscriptionRepository.dismissCandidate(state.workspace.id, candId, MintaraClock.nowEpochMillis())
                            }
                        },
                    )
                }
            }
        }
    }

    MoneyDialogsHost(
        state = state,
        repository = repository,
        subscriptionRepository = subscriptionRepository,
        activeDialog = activeDialog,
        onDismiss = { activeDialog = null },
    )
    editingIncome?.let { inc ->
        ScheduledIncomeFormDialog(
            accounts = state.accounts,
            existing = inc,
            onDismiss = { editingIncome = null },
            onSave = { draft ->
                scope.launch {
                    val now = MintaraClock.nowEpochMillis()
                    repository.updateScheduledIncome(
                        incomeId = inc.id,
                        request = NewScheduledIncomeRequest(
                            workspaceId = state.workspace.id,
                            accountId = draft.account.id,
                            title = draft.title,
                            sourceName = draft.title,
                            amount = draft.amount,
                            recurrenceMode = draft.mode,
                            intervalDays = draft.intervalDays,
                            nextCreditAtUtc = inc.nextCreditAtUtc,
                            autoDeposit = draft.autoDeposit,
                            nowUtc = now,
                        ),
                    )
                    editingIncome = null
                }
            },
        )
    }
    AccountEditDeleteDialogsHost(
        workspaceId = state.workspace.id,
        repository = repository,
        editingAccount = editingAccount,
        deletingAccount = deletingAccount,
        onDismissEdit = { editingAccount = null },
        onDismissDelete = { deletingAccount = null },
    )
    MoneyItemEditDialogsHost(
        workspaceId = state.workspace.id,
        repository = repository,
        subscriptionRepository = subscriptionRepository,
        editingTx = editingTx,
        editingBudget = editingBudget,
        editingSub = editingSub,
        onDismissTx = { editingTx = null },
        onDismissBudget = { editingBudget = null },
        onDismissSub = { editingSub = null },
    )
}

private fun LazyListScope.accountsTabItems(
    accounts: List<FinancialAccount>,
    transactions: List<LedgerTransaction>,
    onAddAccount: () -> Unit,
    onEditAccount: (FinancialAccount) -> Unit,
    onDeleteAccount: (FinancialAccount) -> Unit,
) {
    val reconciled = accounts.map { LedgerAccountingEngine.reconcileAccount(it, transactions) }
    val totals = LedgerAccountingEngine.totalBalancesByCurrency(reconciled)
    item {
        val str = LocalStrings.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MintaraBentoTile(
                valueText = totals.values.firstOrNull()?.formatPlain() ?: "0.00",
                label = str.activeBalance,
                subtitle = "${accounts.size} ${str.activeAccounts}",
                containerColor = Color(0xFF235205),
                contentColor = Color(0xFFD9F7A3),
                minHeight = 140.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraScallopBadge(
                primaryText = accounts.size.toString(),
                secondaryText = str.tabAccounts,
                size = 136.dp,
                lobes = 12,
            )
        }
    }
    if (accounts.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noAccountsYet,
                description = str.noAccountsDesc,
            )
        }
    } else {
        items(reconciled, key = { it.account.id }) { rec ->
            val account = rec.account
            MintaraGroupedCardRow(
                icon = Icons.Outlined.AccountBalance,
                title = account.name,
                subtitle = "${account.type.name} • ${rec.transactionCount} entries • ${rec.currentBalance.formatPlain()}",
                position = GroupPosition.SINGLE,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onEditAccount(account) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit account")
                        }
                        IconButton(onClick = { onDeleteAccount(account) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete account")
                        }
                    }
                },
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = LocalStrings.current.addAccountCta,
            icon = Icons.Outlined.Add,
            onClick = onAddAccount,
        )
    }
}

private fun LazyListScope.transactionsTabItems(
    accounts: List<FinancialAccount>,
    transactions: List<LedgerTransaction>,
    onAddTransaction: () -> Unit,
    onEditTransaction: (LedgerTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
) {
    val summary = LedgerAccountingEngine.summarizePeriodByCurrency(transactions, 0L, Long.MAX_VALUE).values.firstOrNull()
    item {
        val str = LocalStrings.current
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MintaraBentoTile(
                valueText = summary?.totalIncome?.formatPlain() ?: "0.00",
                label = str.totalIn,
                subtitle = str.incomeAndRefunds,
                containerColor = Color(0xFF064C8C),
                contentColor = Color(0xFFEAF4FF),
                minHeight = 128.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraBentoTile(
                valueText = summary?.totalExpenses?.formatPlain() ?: "0.00",
                label = str.totalOut,
                subtitle = str.transfersExcluded,
                containerColor = Color(0xFF8B3100),
                contentColor = Color(0xFFFFEDE4),
                minHeight = 128.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (transactions.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noLedgerEntriesYet,
                description = if (accounts.isEmpty()) str.addAccountFirstLedger else str.recordFirstTxHint,
            )
        }
    } else {
        items(transactions, key = { it.id }) { tx ->
            MintaraGroupedCardRow(
                icon = Icons.Outlined.ReceiptLong,
                title = tx.payee ?: tx.kind.name,
                subtitle = tx.kind.name,
                position = GroupPosition.SINGLE,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tx.amount.formatPlain(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        if (tx.transferId == null) {
                            IconButton(onClick = { onEditTransaction(tx) }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit transaction")
                            }
                        }
                        IconButton(onClick = { onDeleteTransaction(tx.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete transaction")
                        }
                    }
                },
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = LocalStrings.current.recordTxCta,
            icon = Icons.Outlined.Add,
            enabled = accounts.isNotEmpty(),
            onClick = onAddTransaction,
        )
    }
}

private fun LazyListScope.budgetsTabItems(
    budgets: List<Budget>,
    transactions: List<LedgerTransaction>,
    onAddBudget: () -> Unit,
    onEditBudget: (Budget) -> Unit,
    onDeleteBudget: (String) -> Unit,
) {
    val nowUtc = MintaraClock.nowEpochMillis()
    if (budgets.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noBudgetsYet,
                description = str.noBudgetsDesc,
            )
        }
    } else {
        items(budgets, key = { it.id }) { budget ->
            val progress = LedgerAccountingEngine.evaluateBudget(budget, transactions, nowUtc = nowUtc)
            val fraction = (progress.utilizationBps.toFloat() / 10_000f).coerceIn(0f, 1f)
            val (statusText, tone) = when {
                progress.isOverspent -> "Overspent" to StatusTone.NEGATIVE
                progress.isAlertThresholdReached -> "Near Limit" to StatusTone.WARNING
                else -> budget.cadenceLabel to StatusTone.POSITIVE
            }
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = budget.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                        )
                        Text(
                            text = "${budget.cadenceLabel} • ${progress.dailyAllowance.formatPlain()} / day • ${budget.startDateIso}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    MintaraStatusBadge(label = statusText, tone = tone)
                    IconButton(onClick = { onEditBudget(budget) }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit budget")
                    }
                    IconButton(onClick = { onDeleteBudget(budget.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete budget")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MintaraBentoTile(
                        valueText = progress.spent.formatPlain(),
                        label = "Spent of ${budget.limit.formatPlain()}",
                        subtitle = "Left: ${progress.remaining.formatPlain()}",
                        containerColor = if (progress.isOverspent) Color(0xFF8B3100) else Color(0xFF235205),
                        contentColor = if (progress.isOverspent) Color(0xFFFFEDE4) else Color(0xFFD9F7A3),
                        minHeight = 122.dp,
                        modifier = Modifier.weight(1f),
                    )
                    MintaraScallopBadge(
                        primaryText = "${progress.daysRemaining}d",
                        secondaryText = "Left",
                        size = 118.dp,
                        lobes = 12,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                MintaraWavyLinearIndicator(progress = fraction)
            }
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = LocalStrings.current.createBudgetCta,
            icon = Icons.Outlined.Add,
            onClick = onAddBudget,
        )
    }
}

@Composable
private fun AccountEditDeleteDialogsHost(
    workspaceId: String,
    repository: FinanceLedgerRepository,
    editingAccount: FinancialAccount?,
    deletingAccount: FinancialAccount?,
    onDismissEdit: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    editingAccount?.let { acc ->
        EditAccountDialog(
            account = acc,
            onDismiss = onDismissEdit,
            onSave = { name, type, opening ->
                scope.launch {
                    repository.updateAccount(
                        workspaceId = workspaceId,
                        accountId = acc.id,
                        name = name,
                        type = type,
                        openingBalance = opening,
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismissEdit()
                }
            },
        )
    }
    deletingAccount?.let { acc ->
        val str = LocalStrings.current
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(str.deleteAccountTitle) },
            text = {
                Text("Remove '${acc.name}' from active accounts?")
            },
            confirmButton = {
                MintaraDialogActionRow(
                    confirmLabel = str.deleteLabel,
                    onDismiss = onDismissDelete,
                    onConfirm = {
                        scope.launch {
                            repository.deleteAccount(workspaceId, acc.id, MintaraClock.nowEpochMillis())
                            onDismissDelete()
                        }
                    },
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAccountDialog(
    account: FinancialAccount,
    onDismiss: () -> Unit,
    onSave: (String, AccountType, Money) -> Unit,
) {
    var name by remember(account.id) { mutableStateOf(account.name) }
    var type by remember(account.id) { mutableStateOf(account.type) }
    var openingStr by remember(account.id) {
        mutableStateOf(account.openingBalance.formatPlain().substringBefore(' '))
    }
    var error by remember { mutableStateOf<String?>(null) }
    val str = LocalStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.editAccountTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(str.accountNameLabel) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                    }
                }
                OutlinedTextField(
                    value = openingStr,
                    onValueChange = { openingStr = it },
                    label = { Text("${str.openingBalanceLabel} (${account.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(openingStr, account.currency) }
                    if (name.isBlank()) {
                        error = str.nameRequiredError
                    } else if (parsed.isFailure) {
                        error = parsed.exceptionOrNull()?.message ?: str.validPositiveAmountError
                    } else {
                        onSave(name, type, parsed.getOrThrow())
                    }
                },
            )
        },
    )
}

@Suppress("LongMethod")
@Composable
private fun MoneyDialogsHost(
    state: WorkspaceFinanceState,
    repository: FinanceLedgerRepository,
    subscriptionRepository: SubscriptionRepository,
    activeDialog: MoneyDialog?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    when (activeDialog) {
        MoneyDialog.ACCOUNT -> AddAccountDialog(
            onDismiss = onDismiss,
            onSave = { name, type, currency, opening ->
                scope.launch {
                    repository.createAccount(
                        workspaceId = state.workspace.id,
                        name = name,
                        type = type,
                        currency = currency,
                        openingBalance = opening,
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismiss()
                }
            },
        )
        MoneyDialog.TRANSACTION -> if (state.accounts.isNotEmpty()) {
            AddTransactionDialog(
                accounts = state.accounts,
                categories = state.categories,
                onDismiss = onDismiss,
                onSave = { account, categoryId, kind, amount, payee ->
                    scope.launch {
                        val now = MintaraClock.nowEpochMillis()
                        repository.recordTransaction(
                            NewTransactionRequest(
                                workspaceId = state.workspace.id,
                                accountId = account.id,
                                categoryId = categoryId,
                                kind = kind,
                                amount = amount,
                                occurredAtUtc = now,
                                payee = payee,
                                notes = null,
                                nowUtc = now,
                            ),
                        )
                        onDismiss()
                    }
                },
            )
        }
        MoneyDialog.BUDGET -> AddBudgetDialog(
            onDismiss = onDismiss,
            onSave = { name, limit, periodType, recurrenceDays, startDateIso ->
                scope.launch {
                    repository.createBudget(
                        workspaceId = state.workspace.id,
                        name = name,
                        categoryId = null,
                        startDateIso = startDateIso,
                        endDateIso = "2099-12-31",
                        limit = limit,
                        rolloverEnabled = false,
                        alertThresholdPct = 80,
                        nowUtc = MintaraClock.nowEpochMillis(),
                        periodType = periodType,
                        recurrenceDays = recurrenceDays,
                    )
                    onDismiss()
                }
            },
        )
        MoneyDialog.SCHEDULED_INCOME -> ScheduledIncomeFormDialog(
            accounts = state.accounts,
            existing = null,
            onDismiss = onDismiss,
            onSave = { draft ->
                scope.launch {
                    val now = MintaraClock.nowEpochMillis()
                    val nextUtc = now + draft.startsInDays.toLong() * 86_400_000L
                    repository.createScheduledIncome(
                        NewScheduledIncomeRequest(
                            workspaceId = state.workspace.id,
                            accountId = draft.account.id,
                            title = draft.title,
                            sourceName = draft.title,
                            amount = draft.amount,
                            recurrenceMode = draft.mode,
                            intervalDays = draft.intervalDays,
                            nextCreditAtUtc = nextUtc,
                            autoDeposit = draft.autoDeposit,
                            nowUtc = now,
                        ),
                    )
                    onDismiss()
                }
            },
        )
        MoneyDialog.SUBSCRIPTION -> AddSubscriptionDialog(
            onDismiss = onDismiss,
            onSave = { name, amount, unit, intervalCount ->
                scope.launch {
                    subscriptionRepository.createSubscription(
                        subscription = Subscription(
                            id = IdGenerator.newUuid(),
                            workspaceId = state.workspace.id,
                            name = name,
                            providerName = name,
                            amount = amount,
                            intervalUnit = unit,
                            intervalCount = intervalCount,
                            nextBillingDateIso = "2027-01-15",
                        ),
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismiss()
                }
            },
        )
        null -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAccountDialog(
    onDismiss: () -> Unit,
    onSave: (String, AccountType, CurrencyCode, Money) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK) }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var openingStr by remember { mutableStateOf("0.00") }
    var error by remember { mutableStateOf<String?>(null) }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.newLocalAccountTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(str.accountNameLabel) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                    }
                }
                CurrencyDropdownSelector(
                    selected = currency,
                    onSelect = { newCurr ->
                        currency = newCurr
                        openingStr = adjustAmountForCurrency(openingStr, newCurr)
                    },
                )
                OutlinedTextField(
                    value = openingStr,
                    onValueChange = { openingStr = it },
                    label = { Text("${str.openingBalanceLabel} (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(openingStr, currency) }
                    if (name.isBlank()) {
                        error = str.nameRequiredError
                    } else if (parsed.isFailure) {
                        error = parsed.exceptionOrNull()?.message ?: str.validPositiveAmountError
                    } else {
                        onSave(name, type, currency, parsed.getOrThrow())
                    }
                },
            )
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTransactionDialog(
    accounts: List<FinancialAccount>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (FinancialAccount, String?, TransactionKind, Money, String) -> Unit,
) {
    var selectedAccount by remember { mutableStateOf(accounts.first()) }
    var kind by remember { mutableStateOf(TransactionKind.EXPENSE) }
    var amountStr by remember { mutableStateOf("") }
    var payee by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.recordTxCta) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TransactionKind.EXPENSE, TransactionKind.INCOME, TransactionKind.REFUND).forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.name) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccount.id == acc.id,
                            onClick = { selectedAccount = acc },
                            label = { Text("${acc.name} (${acc.currency.code})") },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("${str.amountLabel} (${selectedAccount.currency.code})") },
                )
                OutlinedTextField(value = payee, onValueChange = { payee = it }, label = { Text(str.payeeMerchantLabel) })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(amountStr, selectedAccount.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) {
                        error = str.validPositiveAmountError
                    } else {
                        onSave(selectedAccount, categories.firstOrNull()?.id, kind, parsed, payee)
                    }
                },
            )
        },
    )
}

@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalLayoutApi::class, kotlin.time.ExperimentalTime::class)
@Composable
private fun AddBudgetDialog(
    onDismiss: () -> Unit,
    onSave: (String, Money, String, Int, String) -> Unit,
) {
    val todayIso = remember {
        Instant.fromEpochMilliseconds(MintaraClock.nowEpochMillis())
            .toLocalDateTime(TimeZone.UTC)
            .date
            .toString()
    }
    val monthStartIso = remember(todayIso) { todayIso.substring(0, 7) + "-01" }
    val str = LocalStrings.current
    var name by remember { mutableStateOf("Food & Groceries") }
    var currency by remember { mutableStateOf(CurrencyCode.EUR) }
    var limitStr by remember { mutableStateOf("120.00") }
    var periodIdx by remember { mutableStateOf(0) } // 0 = Weekly, 1 = Monthly, 2 = Every X Days
    var customDaysStr by remember { mutableStateOf("14") }
    var startDateIso by remember { mutableStateOf(todayIso) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.createBudgetCta) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(str.budgetNameLabel) })
                MintaraExpressiveSegmentedBar(
                    options = listOf("Weekly", "Monthly", "Every X Days"),
                    selectedIndex = periodIdx,
                    onSelect = { periodIdx = it },
                )
                if (periodIdx == 2) {
                    OutlinedTextField(
                        value = customDaysStr,
                        onValueChange = { customDaysStr = it.filter(Char::isDigit) },
                        label = { Text(str.repeatEveryXDays) },
                    )
                }
                OutlinedTextField(
                    value = startDateIso,
                    onValueChange = { startDateIso = it.take(10) },
                    label = { Text(str.budgetStartDateLabel) },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = startDateIso == todayIso,
                        onClick = { startDateIso = todayIso },
                        label = { Text(str.todayLabel) },
                    )
                    FilterChip(
                        selected = startDateIso == monthStartIso,
                        onClick = { startDateIso = monthStartIso },
                        label = { Text(str.firstOfMonthLabel) },
                    )
                }
                CurrencyDropdownSelector(
                    selected = currency,
                    onSelect = { newCurr ->
                        currency = newCurr
                        limitStr = adjustAmountForCurrency(limitStr, newCurr)
                    },
                )
                OutlinedTextField(
                    value = limitStr,
                    onValueChange = { limitStr = it },
                    label = { Text("${str.periodLimitLabel} (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.createLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(limitStr, currency) }.getOrNull()
                    val customDays = customDaysStr.toIntOrNull() ?: 14
                    val validDate = runCatching { LocalDate.parse(startDateIso.trim()) }.isSuccess
                    val invalidLimit = parsed == null || !parsed.isPositive || !validDate
                    val badCustom = periodIdx == 2 && customDays <= 0
                    if (name.isBlank() || invalidLimit || badCustom) {
                        error = str.budgetValidationError
                    } else {
                        val (pType, rDays) = when (periodIdx) {
                            0 -> "CUSTOM" to 7
                            1 -> "MONTHLY" to 30
                            else -> "CUSTOM" to customDays
                        }
                        onSave(name, parsed, pType, rDays, startDateIso.trim())
                    }
                },
            )
        },
    )
}
