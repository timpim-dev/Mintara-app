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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraSectionHeader
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionAccountingEngine
import app.mintara.domain.commissions.CommissionPaymentKind
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.CommissionType
import kotlinx.coroutines.launch

private enum class CommissionFilter(val label: String) {
    ALL("All"),
    UNPAID("Unpaid"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkFeatureScreen(
    workspaceId: String,
    deps: MintaraDependencies,
) {
    val commissions by deps.commissionRepository.observeCommissions(workspaceId).collectAsState(initial = emptyList())
    val payments by deps.commissionRepository.observePayments(workspaceId).collectAsState(initial = emptyList())
    var filter by remember { mutableStateOf(CommissionFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<Commission?>(null) }
    val scope = rememberCoroutineScope()

    val revenueByCurrency = CommissionAccountingEngine.summarizeRevenueByCurrency(commissions, payments)
    val visible = when (filter) {
        CommissionFilter.ALL -> commissions
        CommissionFilter.UNPAID -> commissions.filter {
            !CommissionAccountingEngine.calculateBalance(it, payments).isFullyPaid &&
                it.status != CommissionStatus.CANCELLED
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
    ) {
        item {
            MintaraSectionHeader(
                title = "Commissions",
                subtitle = "Track client work from inquiry through delivery with deposits and reconciliation",
            )
        }
        if (revenueByCurrency.isNotEmpty()) {
            item {
                MintaraCard(emphasized = true) {
                    Text("Commission Revenue", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                    revenueByCurrency.values.forEach { rev ->
                        Text(
                            "Collected: ${rev.collectedNetRevenue.formatPlain()} • Due: ${rev.outstandingBalance.formatPlain()}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
            ) {
                CommissionFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text("  New Commission")
                }
            }
        }
        if (visible.isEmpty()) {
            item {
                MintaraEmptyState(
                    title = "No commissions yet",
                    description = "Create a commission for art, 3D printing, design, writing, or repair work.",
                )
            }
        } else {
            items(visible, key = { it.id }) { comm ->
                CommissionCard(
                    commission = comm,
                    payments = payments,
                    onRecordPayment = { payTarget = comm },
                    onAdvanceStatus = { next ->
                        scope.launch {
                            deps.commissionRepository.transitionStatus(
                                workspaceId = workspaceId,
                                commissionId = comm.id,
                                nextStatus = next,
                                nowUtc = MintaraClock.nowEpochMillis(),
                            )
                        }
                    },
                )
            }
        }
    }

    WorkDialogsHost(
        workspaceId = workspaceId,
        deps = deps,
        showAddDialog = showAddDialog,
        payTarget = payTarget,
        onDismissAdd = { showAddDialog = false },
        onDismissPay = { payTarget = null },
    )
}

@Composable
private fun WorkDialogsHost(
    workspaceId: String,
    deps: MintaraDependencies,
    showAddDialog: Boolean,
    payTarget: Commission?,
    onDismissAdd: () -> Unit,
    onDismissPay: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    if (showAddDialog) {
        AddCommissionDialog(
            onDismiss = onDismissAdd,
            onSave = { client, title, type, price ->
                scope.launch {
                    deps.commissionRepository.createCommission(
                        Commission(
                            id = IdGenerator.newUuid(),
                            workspaceId = workspaceId,
                            clientName = client,
                            title = title,
                            type = type,
                            status = CommissionStatus.QUOTED,
                            quotedPrice = price,
                        ),
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismissAdd()
                }
            },
        )
    }

    payTarget?.let { target ->
        RecordCommissionPaymentDialog(
            commission = target,
            onDismiss = onDismissPay,
            onSave = { kind, amount ->
                scope.launch {
                    deps.commissionRepository.recordPayment(
                        workspaceId = workspaceId,
                        commissionId = target.id,
                        kind = kind,
                        amount = amount,
                        reconcileAccountId = null,
                        notes = null,
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismissPay()
                }
            },
        )
    }
}

@Composable
private fun CommissionCard(
    commission: Commission,
    payments: List<app.mintara.domain.commissions.CommissionPayment>,
    onRecordPayment: () -> Unit,
    onAdvanceStatus: (CommissionStatus) -> Unit,
) {
    val bal = CommissionAccountingEngine.calculateBalance(commission, payments)
    val tone = when {
        bal.isFullyPaid -> StatusTone.POSITIVE
        commission.status == CommissionStatus.CANCELLED -> StatusTone.NEUTRAL
        else -> StatusTone.WARNING
    }
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(commission.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${commission.clientName} • ${commission.type.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MintaraStatusBadge(label = commission.status.label, tone = tone)
        }
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        Text(
            "Paid: ${bal.netPaid.formatPlain()} / ${commission.effectivePrice.formatPlain()} " +
                "(Remaining: ${bal.remainingBalance.formatPlain()})",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
            OutlinedButton(onClick = onRecordPayment) { Text("Record Payment") }
            nextCommissionStatus(commission.status)?.let { next ->
                Button(onClick = { onAdvanceStatus(next) }) { Text("Mark ${next.label}") }
            }
        }
    }
}

private fun nextCommissionStatus(current: CommissionStatus): CommissionStatus? = when (current) {
    CommissionStatus.INQUIRY -> CommissionStatus.QUOTED
    CommissionStatus.REQUESTED -> CommissionStatus.QUOTED
    CommissionStatus.QUOTED -> CommissionStatus.ACCEPTED
    CommissionStatus.ACCEPTED -> CommissionStatus.IN_PROGRESS
    CommissionStatus.IN_PROGRESS -> CommissionStatus.COMPLETED
    CommissionStatus.AWAITING_APPROVAL -> CommissionStatus.COMPLETED
    CommissionStatus.REVISION -> CommissionStatus.COMPLETED
    CommissionStatus.COMPLETED -> CommissionStatus.DELIVERED
    CommissionStatus.DELIVERED, CommissionStatus.CANCELLED -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCommissionDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, CommissionType, Money) -> Unit,
) {
    var client by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CommissionType.PRINT_3D) }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var priceStr by remember { mutableStateOf("100.00") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Commission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Client name") })
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project title") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommissionType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("Quoted price (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(priceStr, currency) }.getOrNull()
                    if (client.isBlank() || title.isBlank() || parsed == null) {
                        error = "Enter client, title, and valid price"
                    } else {
                        onSave(client, title, type, parsed)
                    }
                },
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordCommissionPaymentDialog(
    commission: Commission,
    onDismiss: () -> Unit,
    onSave: (CommissionPaymentKind, Money) -> Unit,
) {
    var kind by remember { mutableStateOf(CommissionPaymentKind.DEPOSIT) }
    var amountStr by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommissionPaymentKind.entries.forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (${commission.quotedPrice.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(amountStr, commission.quotedPrice.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) {
                        error = "Enter a valid positive amount"
                    } else {
                        onSave(kind, parsed)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
