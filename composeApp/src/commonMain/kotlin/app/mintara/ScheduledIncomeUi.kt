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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import app.mintara.core.money.Money
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraDialogActionRow
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.IncomeRecurrenceMode
import app.mintara.domain.model.ScheduledIncome

internal fun LazyListScope.scheduledIncomesTabItems(
    accounts: List<FinancialAccount>,
    incomes: List<ScheduledIncome>,
    onAddIncome: () -> Unit,
    onEditIncome: (ScheduledIncome) -> Unit,
    onCollectNow: (ScheduledIncome) -> Unit,
    onDeleteIncome: (String) -> Unit,
) {
    val now = MintaraClock.nowEpochMillis()
    val monthlyEq = computeMonthlyIncomeEquivalent(incomes)
    item {
        val str = LocalStrings.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MintaraBentoTile(
                valueText = monthlyEq?.formatPlain() ?: "0.00",
                label = str.monthlyInflow,
                subtitle = str.scheduledRecurring,
                containerColor = Color(0xFF235205),
                contentColor = Color(0xFFD9F7A3),
                minHeight = 140.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraScallopBadge(
                primaryText = incomes.size.toString(),
                secondaryText = str.tabRecurring,
                size = 136.dp,
                lobes = 12,
            )
        }
    }
    if (incomes.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noScheduledIncomes,
                description = if (accounts.isEmpty()) {
                    str.addAccountFirstLedger
                } else {
                    str.noBudgetsDesc
                },
            )
        }
    } else {
        items(incomes, key = { it.id }) { inc ->
            val accName = accounts.firstOrNull { it.id == inc.accountId }?.name ?: "Account"
            ScheduledIncomeCard(
                income = inc,
                accountName = accName,
                nowUtc = now,
                onCollectNow = { onCollectNow(inc) },
                onEdit = { onEditIncome(inc) },
                onDelete = { onDeleteIncome(inc.id) },
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = LocalStrings.current.addScheduledIncomeCta,
            icon = Icons.Outlined.Add,
            enabled = accounts.isNotEmpty(),
            onClick = onAddIncome,
        )
    }
}

private fun computeMonthlyIncomeEquivalent(incomes: List<ScheduledIncome>): Money? {
    val first = incomes.firstOrNull() ?: return null
    val curr = first.amount.currency
    var totalMinor = 0L
    incomes.filter { it.amount.currency == curr && it.isActive }.forEach { inc ->
        val days = inc.effectiveIntervalDays.coerceAtLeast(1)
        totalMinor += (inc.amount.minorUnits * 30L) / days.toLong()
    }
    return Money(totalMinor, curr)
}

@Composable
private fun ScheduledIncomeCard(
    income: ScheduledIncome,
    accountName: String,
    nowUtc: Long,
    onCollectNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val diffDays = ((income.nextCreditAtUtc - nowUtc) / 86_400_000L).toInt()
    val dueLabel = when {
        diffDays <= 0 -> "Due Today"
        diffDays == 1 -> "Tomorrow"
        else -> "In ${diffDays}d"
    }
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = income.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                )
                Text(
                    text = "${income.cadenceLabel} • → $accountName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            MintaraStatusBadge(
                label = dueLabel,
                tone = if (diffDays <= 0) StatusTone.POSITIVE else StatusTone.NEUTRAL,
                icon = Icons.Outlined.CalendarMonth,
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit scheduled income")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete scheduled income")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "+${income.amount.formatPlain()}",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary,
            )
            MintaraUniformPillButton(
                label = "Collect Now",
                icon = Icons.Outlined.Payments,
                filled = true,
                onClick = onCollectNow,
            )
        }
    }
}

internal data class ScheduledIncomeDraftResult(
    val account: FinancialAccount,
    val title: String,
    val amount: Money,
    val mode: IncomeRecurrenceMode,
    val intervalDays: Int,
    val startsInDays: Int,
    val autoDeposit: Boolean,
)

@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduledIncomeFormDialog(
    accounts: List<FinancialAccount>,
    existing: ScheduledIncome?,
    onDismiss: () -> Unit,
    onSave: (ScheduledIncomeDraftResult) -> Unit,
) {
    if (accounts.isEmpty()) return
    val initialAcc = accounts.firstOrNull { it.id == existing?.accountId } ?: accounts.first()
    var selectedAccount by remember(existing?.id) { mutableStateOf(initialAcc) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "Salary") }
    var amountStr by remember(existing?.id) {
        mutableStateOf(existing?.amount?.formatPlain()?.substringBefore(' ') ?: "1500.00")
    }
    var mode by remember(existing?.id) { mutableStateOf(existing?.recurrenceMode ?: IncomeRecurrenceMode.MONTHLY) }
    var customDaysStr by remember(existing?.id) {
        mutableStateOf((existing?.intervalDays ?: 14).toString())
    }
    var nextInDaysStr by remember(existing?.id) { mutableStateOf("7") }
    var autoDeposit by remember(existing?.id) { mutableStateOf(existing?.autoDeposit ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) str.editAccountTitle else str.addScheduledIncomeCta) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(str.incomeTitleLabel) })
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
                MintaraExpressiveSegmentedBar(
                    options = IncomeRecurrenceMode.entries.map { it.label },
                    selectedIndex = IncomeRecurrenceMode.entries.indexOf(mode),
                    onSelect = { mode = IncomeRecurrenceMode.entries[it] },
                )
                if (mode == IncomeRecurrenceMode.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = customDaysStr,
                        onValueChange = { customDaysStr = it.filter(Char::isDigit) },
                        label = { Text(str.repeatEveryXDays) },
                    )
                }
                if (existing == null) {
                    OutlinedTextField(
                        value = nextInDaysStr,
                        onValueChange = { nextInDaysStr = it.filter(Char::isDigit) },
                        label = { Text(str.nextPayoutDaysLabel) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(str.autoDepositOnDueDate, style = MaterialTheme.typography.titleSmall)
                    Switch(checked = autoDeposit, onCheckedChange = { autoDeposit = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = if (existing != null) str.saveLabel else str.createLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(amountStr, selectedAccount.currency) }.getOrNull()
                    val customDays = customDaysStr.toIntOrNull() ?: mode.defaultDays
                    val startsIn = nextInDaysStr.toIntOrNull() ?: 0
                    val invalidAmount = parsed == null || !parsed.isPositive
                    if (title.isBlank() || invalidAmount || customDays <= 0) {
                        error = str.incomeValidationError
                    } else {
                        onSave(
                            ScheduledIncomeDraftResult(
                                account = selectedAccount,
                                title = title,
                                amount = parsed,
                                mode = mode,
                                intervalDays = customDays,
                                startsInDays = startsIn,
                                autoDeposit = autoDeposit,
                            ),
                        )
                    }
                },
            )
        },
    )
}
