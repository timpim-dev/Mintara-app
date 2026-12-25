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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalUriHandler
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
import app.mintara.designsystem.components.MintaraDialogActionRow
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraUniformPillButton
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
    var editingCommission by remember { mutableStateOf<Commission?>(null) }
    var showCreateLink by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<Commission?>(null) }
    var openThreadId by remember { mutableStateOf<String?>(null) }
    var linkSyncMsg by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(connectedAccount?.accessToken, workspaceId) {
        val acc = connectedAccount ?: return@LaunchedEffect
        val imported = CommissionCloudSyncClient.pullRemoteSubmissions(
            account = acc,
            workspaceId = workspaceId,
            repository = deps.commissionRepository,
            existingIds = commissions.map { it.id }.toSet(),
            nowUtc = MintaraClock.nowEpochMillis(),
        )
        if (imported > 0) linkSyncMsg = "Imported $imported new web commission request(s)"
    }

    val activeThread = openThreadId?.let { id -> commissions.firstOrNull { it.id == id } }
    if (activeThread != null) {
        CommissionVintedWorkspaceScreen(
            workspaceId = workspaceId,
            commission = activeThread,
            payments = payments,
            deps = deps,
            connectedAccount = connectedAccount,
            onBack = { openThreadId = null },
            onEditCommission = { editingCommission = activeThread },
            onDeleteCommission = {
                openThreadId = null
                scope.launch {
                    CommissionCloudSyncClient.deleteRemoteCommission(connectedAccount, activeThread.id)
                    deps.commissionRepository.deleteCommission(workspaceId, activeThread.id, MintaraClock.nowEpochMillis())
                }
            },
            onRecordPayment = { payTarget = activeThread },
        )
    } else {
        WorkMainListContent(
            workspaceId = workspaceId,
            deps = deps,
            commissions = commissions,
            payments = payments,
            links = links,
            connectedAccount = connectedAccount,
            workTab = if (connectedAccount == null) WorkTab.COMMISSIONS else workTab,
            filter = filter,
            linkSyncMsg = linkSyncMsg,
            onTabChange = { workTab = it },
            onFilterChange = { filter = it },
            onAddCommission = { showAddCommission = true },
            onEditCommission = { editingCommission = it },
            onRecordPayment = { payTarget = it },
            onOpenConversation = { openThreadId = it.id },
            onCreateLink = { showCreateLink = true },
            onCopyLink = { url -> clipboard.setText(AnnotatedString(url)); linkSyncMsg = "Copied public link to clipboard" },
            onOpenLink = { url -> uriHandler.openUri(url) },
            onSyncMsg = { linkSyncMsg = it },
            onOpenAccountAuth = onOpenAccountAuth,
        )
    }

    WorkDialogsHost(
        workspaceId = workspaceId,
        deps = deps,
        connectedAccount = connectedAccount,
        showAddDialog = showAddCommission,
        editingCommission = editingCommission,
        showCreateLink = showCreateLink,
        payTarget = payTarget,
        onDismissAdd = { showAddCommission = false },
        onDismissEdit = { editingCommission = null },
        onDismissLink = { showCreateLink = false },
        onDismissPay = { payTarget = null },
        onLinkPublished = { linkSyncMsg = "Live link published & ready to open in browser!" },
    )
}

@Suppress("LongParameterList")
@Composable
private fun WorkMainListContent(
    workspaceId: String,
    deps: MintaraDependencies,
    commissions: List<Commission>,
    payments: List<CommissionPayment>,
    links: List<app.mintara.domain.commissions.LocalCommissionLink>,
    connectedAccount: ConnectedCloudAccount?,
    workTab: WorkTab,
    filter: CommissionFilter,
    linkSyncMsg: String?,
    onTabChange: (WorkTab) -> Unit,
    onFilterChange: (CommissionFilter) -> Unit,
    onAddCommission: () -> Unit,
    onEditCommission: (Commission) -> Unit,
    onRecordPayment: (Commission) -> Unit,
    onOpenConversation: (Commission) -> Unit,
    onCreateLink: () -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onSyncMsg: (String) -> Unit,
    onOpenAccountAuth: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val str = LocalStrings.current
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = str.workTitle,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold),
                )
                MintaraTopCrownButton(
                    isPro = connectedAccount?.isProOrSelfHosted == true,
                    onClick = { AuthSessionUiMemory.openProUpgrade() },
                )
            }
        }
        if (connectedAccount != null) {
            item {
                val str = LocalStrings.current
                MintaraExpressiveSegmentedBar(
                    options = WorkTab.entries.map {
                        when (it) {
                            WorkTab.COMMISSIONS -> str.commissions
                            WorkTab.LINKS -> str.tabRequestLinks
                        }
                    },
                    selectedIndex = WorkTab.entries.indexOf(workTab),
                    onSelect = { idx -> onTabChange(WorkTab.entries[idx]) },
                )
            }
        }
        if (workTab == WorkTab.LINKS && connectedAccount != null) {
            commissionLinksTabItems(
                links = links,
                connectedAccount = connectedAccount,
                linkSyncMessage = linkSyncMsg,
                onCreateLink = onCreateLink,
                onSyncSubmissions = {
                    scope.launch {
                        val n = CommissionCloudSyncClient.pullRemoteSubmissions(
                            connectedAccount,
                            workspaceId,
                            deps.commissionRepository,
                            commissions.map { it.id }.toSet(),
                            MintaraClock.nowEpochMillis(),
                        )
                        onSyncMsg(if (n > 0) "Imported $n new web commission(s)!" else "Inbox is up to date.")
                    }
                },
                onCopyLink = onCopyLink,
                onOpenLink = onOpenLink,
                onRevokeLink = { linkId ->
                    scope.launch {
                        CommissionCloudSyncClient.revokeRemotePublicLink(connectedAccount, linkId)
                        deps.commissionRepository.revokeLink(workspaceId, linkId)
                    }
                },
                onDeleteLink = { linkId ->
                    scope.launch {
                        CommissionCloudSyncClient.revokeRemotePublicLink(connectedAccount, linkId)
                        deps.commissionRepository.deleteLink(workspaceId, linkId)
                    }
                },
            )
        } else {
            commissionsTabItems(
                commissions = commissions,
                payments = payments,
                filter = filter,
                onFilterChange = onFilterChange,
                onAddCommission = onAddCommission,
                onEditCommission = onEditCommission,
                onDeleteCommission = { commId -> scope.launch {
                    CommissionCloudSyncClient.deleteRemoteCommission(connectedAccount, commId)
                    deps.commissionRepository.deleteCommission(workspaceId, commId, MintaraClock.nowEpochMillis())
                } },
                onRecordPayment = onRecordPayment,
                onOpenConversation = onOpenConversation,
            )
            if (connectedAccount == null) {
                item {
                    CloudSignInRequiredRow(
                        featureTitle = "Shareable Request Links & Cloud Sync",
                        featureSubtitle = LocalStrings.current.signInForPublicLinks,
                        onOpenAuthDialog = onOpenAccountAuth,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.commissionsTabItems(
    commissions: List<Commission>,
    payments: List<CommissionPayment>,
    filter: CommissionFilter,
    onFilterChange: (CommissionFilter) -> Unit,
    onAddCommission: () -> Unit,
    onEditCommission: (Commission) -> Unit,
    onDeleteCommission: (String) -> Unit,
    onRecordPayment: (Commission) -> Unit,
    onOpenConversation: (Commission) -> Unit,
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
        val str = LocalStrings.current
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MintaraBentoTile(
                valueText = revenue?.collectedNetRevenue?.formatPlain() ?: "0.00",
                label = str.collectedLabel,
                subtitle = "${revenue?.activeCommissionCount ?: 0} ${str.activeLabel.lowercase()}",
                containerColor = Color(0xFF235205),
                contentColor = Color(0xFFD9F7A3),
                minHeight = 132.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraBentoTile(
                valueText = revenue?.outstandingBalance?.formatPlain() ?: "0.00",
                label = str.outstandingLabel,
                subtitle = str.remainingDueLabel,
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
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noCommissionsInView,
                description = str.noCommissionsDesc,
            )
        }
    } else {
        items(visible, key = { it.id }) { comm ->
            CommissionCard(
                commission = comm,
                payments = payments,
                onOpenConversation = { onOpenConversation(comm) },
                onRecordPayment = { onRecordPayment(comm) },
                onEdit = { onEditCommission(comm) },
                onDelete = { onDeleteCommission(comm.id) },
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = LocalStrings.current.newCommissionCta,
            icon = Icons.Outlined.Add,
            onClick = onAddCommission,
        )
    }
}

@Composable
private fun CommissionCard(
    commission: Commission,
    payments: List<CommissionPayment>,
    onOpenConversation: () -> Unit,
    onRecordPayment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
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
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit commission")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete commission")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "${commission.effectivePrice.formatPlain()} • Due ${bal.remainingBalance.formatPlain()}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.height(10.dp))
        val str = LocalStrings.current
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MintaraUniformPillButton(
                label = str.openChat,
                icon = Icons.Outlined.ChatBubbleOutline,
                filled = true,
                modifier = Modifier.weight(1.25f),
                onClick = onOpenConversation,
            )
            MintaraUniformPillButton(
                label = str.paymentLabel,
                modifier = Modifier.weight(0.85f),
                onClick = onRecordPayment,
            )
        }
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun WorkDialogsHost(
    workspaceId: String,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount?,
    showAddDialog: Boolean,
    editingCommission: Commission?,
    showCreateLink: Boolean,
    payTarget: Commission?,
    onDismissAdd: () -> Unit,
    onDismissEdit: () -> Unit,
    onDismissLink: () -> Unit,
    onDismissPay: () -> Unit,
    onLinkPublished: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var linkBusy by remember { mutableStateOf(false) }
    var linkErr by remember { mutableStateOf<String?>(null) }

    if (showAddDialog) {
        CommissionFormDialog(
            existing = null,
            onDismiss = onDismissAdd,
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
                    onDismissAdd()
                }
            },
        )
    }
    editingCommission?.let { target ->
        CommissionFormDialog(
            existing = target,
            onDismiss = onDismissEdit,
            onSave = { client, contact, title, type, price ->
                scope.launch {
                    deps.commissionRepository.updateCommission(
                        workspaceId = workspaceId,
                        commissionId = target.id,
                        clientName = client,
                        clientContact = contact.ifBlank { null },
                        title = title,
                        type = type,
                        quotedPrice = price,
                        nowUtc = MintaraClock.nowEpochMillis(),
                    )
                    onDismissEdit()
                }
            },
        )
    }
    if (showCreateLink) {
        CreateCommissionLinkDialog(
            isCreating = linkBusy,
            imagesUnlocked = connectedAccount?.limits?.commissionImagesEnabled == true,
            errorMsg = linkErr,
            onDismiss = { linkErr = null; onDismissLink() },
            onSave = { title, types ->
                val acc = connectedAccount ?: return@CreateCommissionLinkDialog
                linkBusy = true
                linkErr = null
                scope.launch {
                    CommissionCloudSyncClient.createRemotePublicLink(acc, title, types)
                        .onSuccess { remote ->
                            deps.commissionRepository.createLink(
                                workspaceId = workspaceId,
                                title = title,
                                allowedTypes = types,
                                nowUtc = MintaraClock.nowEpochMillis(),
                                overrideLinkId = remote.linkId,
                                overrideRawToken = remote.rawToken,
                            )
                            onLinkPublished()
                            onDismissLink()
                        }
                        .onFailure { ex -> linkErr = ex.message ?: "Failed to publish link" }
                    linkBusy = false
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommissionFormDialog(
    existing: Commission?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, CommissionType, Money) -> Unit,
) {
    var client by remember(existing?.id) { mutableStateOf(existing?.clientName.orEmpty()) }
    var contact by remember(existing?.id) { mutableStateOf(existing?.clientContact.orEmpty()) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: CommissionType.PRINT_3D) }
    var currency by remember(existing?.id) { mutableStateOf(existing?.quotedPrice?.currency ?: CurrencyCode.USD) }
    var priceStr by remember(existing?.id) {
        mutableStateOf(existing?.quotedPrice?.formatPlain()?.substringBefore(' ') ?: "100.00")
    }
    var error by remember { mutableStateOf<String?>(null) }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) str.editAccountTitle else str.newCommissionCta) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text(str.clientNameLabel) })
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text(str.clientContactLabel) },
                )
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(str.projectTitleLabel) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommissionType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                if (existing == null) {
                    CurrencyDropdownSelector(
                        selected = currency,
                        onSelect = { newCurr ->
                            currency = newCurr
                            priceStr = adjustAmountForCurrency(priceStr, newCurr)
                        },
                    )
                }
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("${str.quotedPriceLabel} (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = if (existing != null) str.saveLabel else str.createLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(priceStr, currency) }.getOrNull()
                    if (client.isBlank() || title.isBlank() || parsed == null) {
                        error = str.commissionValidationError
                    } else {
                        onSave(client, contact, title, type, parsed)
                    }
                },
            )
        },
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
    val str = LocalStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.recordPayment) },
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
                    label = { Text("${str.amountLabel} (${commission.quotedPrice.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(amountStr, commission.quotedPrice.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) {
                        error = str.validPositiveAmountError
                    } else {
                        onSave(kind, parsed)
                    }
                },
            )
        },
    )
}
