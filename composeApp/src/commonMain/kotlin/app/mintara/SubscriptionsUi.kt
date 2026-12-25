package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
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
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.subscriptions.BillingIntervalUnit
import app.mintara.domain.subscriptions.RecurrenceEngine
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

internal fun LazyListScope.subscriptionsTabItems(
    subscriptions: List<Subscription>,
    candidates: List<SubscriptionCandidate>,
    onAddSubscription: () -> Unit,
    onEditSubscription: (Subscription) -> Unit,
    onDeleteSubscription: (String) -> Unit,
    onScanLocalTransactions: () -> Unit,
    onConfirmCandidate: (String) -> Unit,
    onDismissCandidate: (String) -> Unit,
) {
    val summary = RecurrenceEngine.summarizeActiveByCurrency(subscriptions).values.firstOrNull()
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MintaraBentoTile(
                valueText = summary?.monthlyEquivalent?.formatPlain() ?: "0.00",
                label = LocalStrings.current.monthlyBills,
                subtitle = summary?.let { "${it.annualEquivalent.formatPlain()} / yr" } ?: LocalStrings.current.noRecurringBills,
                containerColor = Color(0xFF5D1384),
                contentColor = Color(0xFFF7D8FF),
                minHeight = 140.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraScallopBadge(
                primaryText = subscriptions.size.toString(),
                secondaryText = LocalStrings.current.activeLabel,
                size = 136.dp,
                lobes = 12,
            )
        }
    }

    if (candidates.isNotEmpty()) {
        items(candidates, key = { it.id }) { candidate ->
            SubscriptionCandidateCard(
                candidate = candidate,
                onConfirm = { onConfirmCandidate(candidate.id) },
                onDismiss = { onDismissCandidate(candidate.id) },
            )
        }
    }

    if (subscriptions.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noRecurringBills,
                description = str.noRecurringBillsDesc,
            )
        }
    } else {
        items(subscriptions, key = { it.id }) { sub ->
            MintaraGroupedCardRow(
                icon = Icons.Outlined.Autorenew,
                title = sub.name,
                subtitle = "${sub.intervalUnit.label} • Next: ${sub.nextBillingDateIso}",
                position = GroupPosition.SINGLE,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = sub.amount.formatPlain(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        IconButton(onClick = { onEditSubscription(sub) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit subscription")
                        }
                        IconButton(onClick = { onDeleteSubscription(sub.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete subscription")
                        }
                    }
                },
            )
        }
    }

    item {
        val str = LocalStrings.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MintaraExpressiveCtaButton(
                label = str.addSubscriptionCta,
                icon = Icons.Outlined.Add,
                onClick = onAddSubscription,
            )
            MintaraExpressiveCtaButton(
                label = str.scanLedgerBillsCta,
                icon = Icons.Outlined.Search,
                onClick = onScanLocalTransactions,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SubscriptionCandidateCard(
    candidate: SubscriptionCandidate,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val str = LocalStrings.current
    MintaraCard {
        MintaraStatusBadge(
            label = "Suggested (${candidate.confidenceScoreBps / 100}% confidence)",
            tone = StatusTone.WARNING,
        )
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        Text(candidate.explanation, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
            MintaraUniformPillButton(
                label = str.confirmLabel,
                filled = true,
                modifier = Modifier.weight(1f),
                onClick = onConfirm,
            )
            MintaraUniformPillButton(
                label = str.dismissLabel,
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onSave: (String, Money, BillingIntervalUnit, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(CurrencyCode.EUR) }
    var amountStr by remember { mutableStateOf("9.99") }
    var unit by remember { mutableStateOf(BillingIntervalUnit.MONTHLY) }
    var customDaysStr by remember { mutableStateOf("14") }
    var error by remember { mutableStateOf<String?>(null) }
    val str = LocalStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.addRecurringBillTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(str.billProviderLabel) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        BillingIntervalUnit.WEEKLY,
                        BillingIntervalUnit.MONTHLY,
                        BillingIntervalUnit.CUSTOM_DAYS,
                        BillingIntervalUnit.ANNUAL,
                    ).forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                    }
                }
                if (unit == BillingIntervalUnit.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = customDaysStr,
                        onValueChange = { customDaysStr = it.filter(Char::isDigit) },
                        label = { Text(str.repeatEveryXDays) },
                    )
                }
                CurrencyDropdownSelector(
                    selected = currency,
                    onSelect = { newCurr ->
                        currency = newCurr
                        amountStr = adjustAmountForCurrency(amountStr, newCurr)
                    },
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("${str.amountLabel} (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(amountStr, currency) }.getOrNull()
                    val count = if (unit == BillingIntervalUnit.CUSTOM_DAYS) (customDaysStr.toIntOrNull() ?: 0) else 1
                    val invalidAmt = parsed == null || !parsed.isPositive
                    if (name.isBlank() || invalidAmt || count <= 0) {
                        error = str.billValidationError
                    } else {
                        onSave(name, parsed, unit, count)
                    }
                },
            )
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoneyItemEditDialogsHost(
    workspaceId: String,
    repository: app.mintara.domain.repository.FinanceLedgerRepository,
    subscriptionRepository: app.mintara.domain.repository.SubscriptionRepository,
    editingTx: app.mintara.domain.model.LedgerTransaction?,
    editingBudget: app.mintara.domain.model.Budget?,
    editingSub: Subscription?,
    onDismissTx: () -> Unit,
    onDismissBudget: () -> Unit,
    onDismissSub: () -> Unit,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    editingTx?.let { tx ->
        EditTransactionDialog(
            tx = tx,
            onDismiss = onDismissTx,
            onSave = { kind, amount, payee ->
                scope.launch {
                    val now = app.mintara.core.time.MintaraClock.nowEpochMillis()
                    repository.updateTransaction(workspaceId, tx.id, kind, amount, payee, now)
                    onDismissTx()
                }
            },
        )
    }
    editingBudget?.let { b ->
        EditBudgetDialog(
            budget = b,
            onDismiss = onDismissBudget,
            onSave = { name, limit, pType, rDays, startDateIso ->
                scope.launch {
                    repository.updateBudget(
                        workspaceId = workspaceId,
                        budgetId = b.id,
                        name = name,
                        limit = limit,
                        nowUtc = app.mintara.core.time.MintaraClock.nowEpochMillis(),
                        periodType = pType,
                        recurrenceDays = rDays,
                        startDateIso = startDateIso,
                    )
                    onDismissBudget()
                }
            },
        )
    }
    editingSub?.let { sub ->
        EditSubscriptionDialog(
            sub = sub,
            onDismiss = onDismissSub,
            onSave = { name, amount, unit ->
                scope.launch {
                    val now = app.mintara.core.time.MintaraClock.nowEpochMillis()
                    subscriptionRepository.updateSubscription(workspaceId, sub.id, name, amount, unit, now)
                    onDismissSub()
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTransactionDialog(
    tx: app.mintara.domain.model.LedgerTransaction,
    onDismiss: () -> Unit,
    onSave: (app.mintara.domain.model.TransactionKind, Money, String) -> Unit,
) {
    var kind by remember(tx.id) { mutableStateOf(tx.kind) }
    var amountStr by remember(tx.id) { mutableStateOf(tx.amount.formatPlain().substringBefore(' ')) }
    var payee by remember(tx.id) { mutableStateOf(tx.payee.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.editTransactionTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        app.mintara.domain.model.TransactionKind.EXPENSE,
                        app.mintara.domain.model.TransactionKind.INCOME,
                        app.mintara.domain.model.TransactionKind.REFUND,
                    ).forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.name) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("${str.amountLabel} (${tx.amount.currency.code})") },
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
                    val parsed = runCatching { Money.parse(amountStr, tx.amount.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) error = str.validPositiveAmountError else onSave(kind, parsed, payee)
                },
            )
        },
    )
}

@Suppress("CyclomaticComplexMethod")
@Composable
private fun EditBudgetDialog(
    budget: app.mintara.domain.model.Budget,
    onDismiss: () -> Unit,
    onSave: (String, Money, String, Int, String) -> Unit,
) {
    val str = LocalStrings.current
    var name by remember(budget.id) { mutableStateOf(budget.name) }
    var limitStr by remember(budget.id) { mutableStateOf(budget.limit.formatPlain().substringBefore(' ')) }
    var startDateIso by remember(budget.id) { mutableStateOf(budget.startDateIso) }
    val initPeriodIdx = when {
        budget.periodType == "MONTHLY" -> 1
        budget.recurrenceDays == 7 -> 0
        else -> 2
    }
    var periodIdx by remember(budget.id) { mutableStateOf(initPeriodIdx) }
    var customDaysStr by remember(budget.id) { mutableStateOf(budget.recurrenceDays.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.editBudgetTitle) },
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
                OutlinedTextField(
                    value = limitStr,
                    onValueChange = { limitStr = it },
                    label = { Text("${str.periodLimitLabel} (${budget.limit.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(limitStr, budget.limit.currency) }.getOrNull()
                    val customDays = customDaysStr.toIntOrNull() ?: 14
                    val validDate = runCatching { LocalDate.parse(startDateIso.trim()) }.isSuccess
                    val invalidLimit = parsed == null || !parsed.isPositive || !validDate
                    val invalidCustom = periodIdx == 2 && customDays <= 0
                    if (name.isBlank() || invalidLimit || invalidCustom) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditSubscriptionDialog(
    sub: Subscription,
    onDismiss: () -> Unit,
    onSave: (String, Money, BillingIntervalUnit) -> Unit,
) {
    var name by remember(sub.id) { mutableStateOf(sub.name) }
    var amountStr by remember(sub.id) { mutableStateOf(sub.amount.formatPlain().substringBefore(' ')) }
    var unit by remember(sub.id) { mutableStateOf(sub.intervalUnit) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Recurring Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Bill / Provider") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(BillingIntervalUnit.WEEKLY, BillingIntervalUnit.MONTHLY, BillingIntervalUnit.ANNUAL).forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (${sub.amount.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = "Save",
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(amountStr, sub.amount.currency) }.getOrNull()
                    if (name.isBlank() || parsed == null || !parsed.isPositive) {
                        error = "Valid name & amount required"
                    } else {
                        onSave(name, parsed, unit)
                    }
                },
            )
        },
    )
}
