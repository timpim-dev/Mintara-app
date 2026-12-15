package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraSectionHeader
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.finance.LedgerAccountingEngine
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.Budget
import app.mintara.domain.model.Category
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.repository.FinanceLedgerRepository
import app.mintara.domain.repository.NewTransactionRequest
import app.mintara.domain.repository.SubscriptionRepository
import app.mintara.domain.subscriptions.BillingIntervalUnit
import app.mintara.domain.subscriptions.RecurrenceEngine
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate
import kotlinx.coroutines.launch
import app.mintara.core.time.MintaraClock

private enum class MoneyTab(val label: String) {
    ACCOUNTS("Accounts"),
    TRANSACTIONS("Transactions"),
    BUDGETS("Budgets"),
    SUBSCRIPTIONS("Recurring"),
}

private enum class MoneyDialog {
    ACCOUNT,
    TRANSACTION,
    BUDGET,
    SUBSCRIPTION,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyFeatureScreen(
    state: WorkspaceFinanceState,
    repository: FinanceLedgerRepository,
    subscriptionRepository: SubscriptionRepository,
) {
    var selectedTab by remember { mutableStateOf(MoneyTab.ACCOUNTS) }
    var activeDialog by remember { mutableStateOf<MoneyDialog?>(null) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
    ) {
        item {
            MintaraSectionHeader(
                title = "Money",
                subtitle = "Offline-first accounts, reconciled ledger, transfers, and budgets",
            )
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
            ) {
                MoneyTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                    )
                }
            }
        }
        when (selectedTab) {
            MoneyTab.ACCOUNTS -> accountsTabItems(
                accounts = state.accounts,
                transactions = state.transactions,
                onAddAccount = { activeDialog = MoneyDialog.ACCOUNT },
            )
            MoneyTab.TRANSACTIONS -> transactionsTabItems(
                accounts = state.accounts,
                transactions = state.transactions,
                onAddTransaction = { activeDialog = MoneyDialog.TRANSACTION },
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
            )
            MoneyTab.SUBSCRIPTIONS -> subscriptionsTabItems(
                subscriptions = state.subscriptions,
                candidates = state.subscriptionCandidates,
                onAddSubscription = { activeDialog = MoneyDialog.SUBSCRIPTION },
                onScanLocalTransactions = {
                    scope.launch { subscriptionRepository.runLocalFinderScan(state.workspace.id, MintaraClock.nowEpochMillis()) }
                },
                onConfirmCandidate = { candId ->
                    scope.launch {
                        subscriptionRepository.confirmCandidate(state.workspace.id, candId, "2027-01-15", MintaraClock.nowEpochMillis())
                    }
                },
                onDismissCandidate = { candId ->
                    scope.launch { subscriptionRepository.dismissCandidate(state.workspace.id, candId, MintaraClock.nowEpochMillis()) }
                },
            )
        }
    }

    MoneyDialogsHost(
        state = state,
        repository = repository,
        subscriptionRepository = subscriptionRepository,
        activeDialog = activeDialog,
        onDismiss = { activeDialog = null },
    )
}

private fun LazyListScope.accountsTabItems(
    accounts: List<FinancialAccount>,
    transactions: List<LedgerTransaction>,
    onAddAccount: () -> Unit,
) {
    item {
        Button(
            onClick = onAddAccount,
            modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text("  Add Account")
        }
    }
    if (accounts.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No accounts yet",
                description = "Create a Cash, Bank, Savings, or Custom account to start tracking your ledger offline.",
            )
        }
    } else {
        items(accounts, key = { it.id }) { account ->
            val reconciled = LedgerAccountingEngine.reconcileAccount(account, transactions)
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(account.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${account.type.name} • ${reconciled.transactionCount} entries",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(reconciled.currentBalance.formatPlain(), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

private fun LazyListScope.transactionsTabItems(
    accounts: List<FinancialAccount>,
    transactions: List<LedgerTransaction>,
    onAddTransaction: () -> Unit,
    onDeleteTransaction: (String) -> Unit,
) {
    item {
        Button(
            onClick = onAddTransaction,
            enabled = accounts.isNotEmpty(),
            modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text("  Record Transaction")
        }
    }
    if (transactions.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No transactions yet",
                description = if (accounts.isEmpty()) {
                    "Add an account first, then record income, expenses, or transfers."
                } else {
                    "Record your first income or expense entry. Transfers are tracked separately without inflating totals."
                },
            )
        }
    } else {
        items(transactions, key = { it.id }) { tx ->
            val tone = when (tx.kind) {
                TransactionKind.INCOME, TransactionKind.REFUND -> StatusTone.POSITIVE
                TransactionKind.EXPENSE -> StatusTone.NEGATIVE
                else -> StatusTone.NEUTRAL
            }
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.payee ?: tx.kind.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        MintaraStatusBadge(label = tx.kind.name, tone = tone)
                    }
                    Text(tx.amount.formatPlain(), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { onDeleteTransaction(tx.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete transaction")
                    }
                }
            }
        }
    }
}

private fun LazyListScope.budgetsTabItems(
    budgets: List<Budget>,
    transactions: List<LedgerTransaction>,
    onAddBudget: () -> Unit,
) {
    item {
        Button(
            onClick = onAddBudget,
            modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text("  Create Budget")
        }
    }
    if (budgets.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No budgets configured",
                description = "Set monthly or category spending limits with threshold alerts.",
            )
        }
    } else {
        items(budgets, key = { it.id }) { budget ->
            val progress = LedgerAccountingEngine.evaluateBudget(budget, transactions)
            val fraction = (progress.utilizationBps.toFloat() / 10_000f).coerceIn(0f, 1f)
            val (statusText, tone) = when {
                progress.isOverspent -> "Overspent" to StatusTone.NEGATIVE
                progress.isAlertThresholdReached -> "Near limit" to StatusTone.WARNING
                else -> "On track" to StatusTone.POSITIVE
            }
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(budget.name, style = MaterialTheme.typography.titleMedium)
                    MintaraStatusBadge(label = statusText, tone = tone)
                }
                Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(8.dp))
                Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                Text(
                    "${progress.spent.formatPlain()} spent of ${budget.limit.formatPlain()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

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
            onSave = { name, limit ->
                scope.launch {
                    repository.createBudget(
                        workspaceId = state.workspace.id,
                        name = name,
                        categoryId = null,
                        startDateIso = "2026-12-01",
                        endDateIso = "2026-12-31",
                        limit = limit,
                        rolloverEnabled = false,
                        alertThresholdPct = 80,
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismiss()
                }
            },
        )
        MoneyDialog.SUBSCRIPTION -> AddSubscriptionDialog(
            onDismiss = onDismiss,
            onSave = { name, amount, unit ->
                scope.launch {
                    subscriptionRepository.createSubscription(
                        subscription = Subscription(
                            id = IdGenerator.newUuid(),
                            workspaceId = state.workspace.id,
                            name = name,
                            providerName = name,
                            amount = amount,
                            intervalUnit = unit,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Local Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account name") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP).forEach { c ->
                        FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.code) })
                    }
                }
                OutlinedTextField(
                    value = openingStr,
                    onValueChange = { openingStr = it },
                    label = { Text("Opening balance (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(openingStr, currency) }
                    if (name.isBlank()) {
                        error = "Name is required"
                    } else if (parsed.isFailure) {
                        error = parsed.exceptionOrNull()?.message ?: "Invalid amount"
                    } else {
                        onSave(name, type, currency, parsed.getOrThrow())
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Transaction") },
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
                    label = { Text("Amount (${selectedAccount.currency.code})") },
                )
                OutlinedTextField(value = payee, onValueChange = { payee = it }, label = { Text("Payee / Merchant") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(amountStr, selectedAccount.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) {
                        error = "Enter a valid positive amount"
                    } else {
                        onSave(selectedAccount, categories.firstOrNull()?.id, kind, parsed, payee)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBudgetDialog(
    onDismiss: () -> Unit,
    onSave: (String, Money) -> Unit,
) {
    var name by remember { mutableStateOf("Monthly Spending") }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var limitStr by remember { mutableStateOf("500.00") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Monthly Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Budget name") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP).forEach { c ->
                        FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.code) })
                    }
                }
                OutlinedTextField(
                    value = limitStr,
                    onValueChange = { limitStr = it },
                    label = { Text("Limit (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(limitStr, currency) }.getOrNull()
                    if (name.isBlank() || parsed == null || !parsed.isPositive) {
                        error = "Enter a valid name and positive limit"
                    } else {
                        onSave(name, parsed)
                    }
                },
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
