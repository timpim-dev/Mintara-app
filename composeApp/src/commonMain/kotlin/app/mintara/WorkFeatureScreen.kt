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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionAccountingEngine
import app.mintara.domain.commissions.CommissionPayment
import app.mintara.domain.commissions.CommissionPaymentKind
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.CommissionType
import kotlinx.coroutines.launch

private enum class WorkTab(val label: String) {
    COMMISSIONS("Commissions"),
    LINKS("Request Links"),
}

private enum class CommissionFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    UNPAID("Unpaid"),
}

@Composable
fun WorkFeatureScreen(
    workspaceId: String,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount? = null,
    onOpenAccountAuth: () -> Unit = {},
) {
    val commissions by deps.commissionRepository.observeCommissions(workspaceId).collectAsState(initial = emptyList())
    val payments by deps.commissionRepository.observePayments(workspaceId).collectAsState(initial = emptyList())
    val links by deps.commissionRepository.observeLinks(workspaceId).collectAsState(initial = emptyList())

    var workTab by remember { mutableStateOf(WorkTab.COMMISSIONS) }
    var filter by remember { mutableStateOf(CommissionFilter.ALL) }
    var showAddCommission by remember { mutableStateOf(false) }
    var showCreateLink by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<Commission?>(null) }
    var manageTarget by remember { mutableStateOf<Commission?>(null) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val effectiveTab = if (connectedAccount == null) WorkTab.COMMISSIONS else workTab

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Work",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (connectedAccount != null) {
            item {
                MintaraExpressiveSegmentedBar(
                    options = WorkTab.entries.map { it.label },
                    selectedIndex = WorkTab.entries.indexOf(effectiveTab),
                    onSelect = { idx -> workTab = WorkTab.entries[idx] },
                )
            }
        }
        if (effectiveTab == WorkTab.LINKS && connectedAccount != null) {
            commissionLinksTabItems(
                links = links,
                connectedAccount = connectedAccount,
                onCreateLink = { showCreateLink = true },
                onCopyLink = { url -> clipboard.setText(AnnotatedString(url)) },
                onRevokeLink = { linkId ->
                    scope.launch { deps.commissionRepository.revokeLink(workspaceId, linkId) }
                },
            )
        } else {
            commissionsTabItems(
                commissions = commissions,
                payments = payments,
                filter = filter,
                onFilterChange = { filter = it },
                onAddCommission = { showAddCommission = true },
                onRecordPayment = { payTarget = it },
                onManageAndChat = { manageTarget = it },
                onSetStatus = { commId, status ->
                    scope.launch {
                        deps.commissionRepository.setStatusDirect(workspaceId, commId, status, MintaraClock.nowEpochMillis())
                    }
                },
            )
            if (connectedAccount == null) {
                item {
                    CloudSignInRequiredRow(
                        featureTitle = "Shareable Request Links & Cloud Sync",
                        featureSubtitle = "Sign in to Mintara Cloud or Self-Hosted to publish public commission links",
                        onOpenAuthDialog = onOpenAccountAuth,
                    )
                }
            }
        }
    }

    WorkDialogsHost(
        workspaceId = workspaceId,
        deps = deps,
        connectedAccount = connectedAccount,
        state = WorkDialogState(
            showAddDialog = showAddCommission,
            showCreateLink = showCreateLink,
            payTarget = payTarget,
            manageTarget = manageTarget?.let { target -> commissions.firstOrNull { it.id == target.id } ?: target },
            onDismissAdd = { showAddCommission = false },
            onDismissLink = { showCreateLink = false },
            onDismissPay = { payTarget = null },
            onDismissManage = { manageTarget = null },
        ),
    )
}

private fun LazyListScope.commissionsTabItems(
    commissions: List<Commission>,
    payments: List<CommissionPayment>,
    filter: CommissionFilter,
    onFilterChange: (CommissionFilter) -> Unit,
    onAddCommission: () -> Unit,
    onRecordPayment: (Commission) -> Unit,
    onManageAndChat: (Commission) -> Unit,
    onSetStatus: (String, CommissionStatus) -> Unit,
) {
    val revenue = CommissionAccountingEngine.summarizeRevenueByCurrency(commissions, payments).values.firstOrNull()
    val visible = when (filter) {
        CommissionFilter.ALL -> commissions
        CommissionFilter.PENDING -> commissions.filter {
            it.status in setOf(
                CommissionStatus.INQUIRY,
                CommissionStatus.REQUESTED,
                CommissionStatus.QUOTED,
                CommissionStatus.AWAITING_APPROVAL,
            )
        }
        CommissionFilter.UNPAID -> commissions.filter {
            !CommissionAccountingEngine.calculateBalance(it, payments).isFullyPaid &&
                it.status != CommissionStatus.CANCELLED
        }
    }
    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MintaraBentoTile(
                valueText = revenue?.collectedNetRevenue?.formatPlain() ?: "0.00",
                label = "Collected",
                subtitle = "${revenue?.activeCommissionCount ?: 0} active",
                containerColor = Color(0xFF235205),
                contentColor = Color(0xFFD9F7A3),
                minHeight = 132.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraBentoTile(
                valueText = revenue?.outstandingBalance?.formatPlain() ?: "0.00",
                label = "Outstanding",
                subtitle = "Remaining due",
                containerColor = Color(0xFF8B3100),
                contentColor = Color(0xFFFFEDE4),
                minHeight = 132.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
    item {
        MintaraExpressiveSegmentedBar(
            options = CommissionFilter.entries.map { it.label },
            selectedIndex = CommissionFilter.entries.indexOf(filter),
            onSelect = { idx -> onFilterChange(CommissionFilter.entries[idx]) },
        )
    }
    if (visible.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No commissions in this view",
                description = "Create a commission or open a Request Link so people can commission you.",
            )
        }
    } else {
        items(visible, key = { it.id }) { comm ->
            CommissionCard(
                commission = comm,
                payments = payments,
                onRecordPayment = { onRecordPayment(comm) },
                onManageAndChat = { onManageAndChat(comm) },
                onQuickApprove = { onSetStatus(comm.id, CommissionStatus.ACCEPTED) },
                onQuickDeny = { onSetStatus(comm.id, CommissionStatus.CANCELLED) },
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = "New Commission",
            icon = Icons.Outlined.Add,
            onClick = onAddCommission,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommissionCard(
    commission: Commission,
    payments: List<CommissionPayment>,
    onRecordPayment: () -> Unit,
    onManageAndChat: () -> Unit,
    onQuickApprove: () -> Unit,
    onQuickDeny: () -> Unit,
) {
    val bal = CommissionAccountingEngine.calculateBalance(commission, payments)
    val tone = when {
        bal.isFullyPaid || commission.status == CommissionStatus.ACCEPTED -> StatusTone.POSITIVE
        commission.status == CommissionStatus.CANCELLED -> StatusTone.NEGATIVE
        else -> StatusTone.WARNING
    }
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(commission.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    buildString {
                        append("${commission.clientName} • ${commission.type.label}")
                        commission.clientContact?.let { append(" • $it") }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MintaraStatusBadge(label = commission.status.label, tone = tone)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Paid: ${bal.netPaid.formatPlain()} / ${commission.effectivePrice.formatPlain()} " +
                "(Due: ${bal.remainingBalance.formatPlain()})",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onManageAndChat) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                Text("  Chat & Status")
            }
            OutlinedButton(onClick = onRecordPayment) { Text("Payment") }
            if (commission.status in setOf(CommissionStatus.INQUIRY, CommissionStatus.REQUESTED, CommissionStatus.QUOTED)) {
                OutlinedButton(onClick = onQuickApprove) { Text("Approve") }
                OutlinedButton(onClick = onQuickDeny) { Text("Deny") }
            }
        }
    }
}

private data class WorkDialogState(
    val showAddDialog: Boolean,
    val showCreateLink: Boolean,
    val payTarget: Commission?,
    val manageTarget: Commission?,
    val onDismissAdd: () -> Unit,
    val onDismissLink: () -> Unit,
    val onDismissPay: () -> Unit,
    val onDismissManage: () -> Unit,
)

@Composable
private fun WorkDialogsHost(
    workspaceId: String,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount?,
    state: WorkDialogState,
) {
    val scope = rememberCoroutineScope()
    if (state.showAddDialog) {
        AddCommissionDialog(
            onDismiss = state.onDismissAdd,
            onSave = { client, contact, title, type, price ->
                scope.launch {
                    deps.commissionRepository.createCommission(
                        Commission(
                            id = IdGenerator.newUuid(),
                            workspaceId = workspaceId,
                            clientName = client,
                            clientContact = contact.ifBlank { null },
                            title = title,
                            type = type,
                            status = CommissionStatus.REQUESTED,
                            quotedPrice = price,
                        ),
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    state.onDismissAdd()
                }
            },
        )
    }
    if (state.showCreateLink) {
        CreateCommissionLinkDialog(
            onDismiss = state.onDismissLink,
            onSave = { title, types ->
                scope.launch {
                    deps.commissionRepository.createLink(workspaceId, title, types, MintaraClock.nowEpochMillis())
                    state.onDismissLink()
                }
            },
        )
    }
    state.payTarget?.let { target ->
        RecordCommissionPaymentDialog(
            commission = target,
            onDismiss = state.onDismissPay,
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
                    state.onDismissPay()
                }
            },
        )
    }
    state.manageTarget?.let { target ->
        CommissionManageAndChatDialog(
            workspaceId = workspaceId,
            commission = target,
            deps = deps,
            connectedAccount = connectedAccount,
            onDismiss = state.onDismissManage,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCommissionDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, CommissionType, Money) -> Unit,
) {
    var client by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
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
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("Client contact (email, Discord, @handle)") },
                )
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
                        onSave(client, contact, title, type, parsed)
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
