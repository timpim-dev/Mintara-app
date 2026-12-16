package app.mintara

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionAccountingEngine
import app.mintara.domain.commissions.CommissionBalanceSummary
import app.mintara.domain.commissions.CommissionMessage
import app.mintara.domain.commissions.CommissionPayment
import app.mintara.domain.commissions.CommissionStatus
import kotlinx.coroutines.launch

@Composable
internal fun CommissionVintedWorkspaceScreen(
    workspaceId: String,
    commission: Commission,
    payments: List<CommissionPayment>,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount?,
    onBack: () -> Unit,
    onEditCommission: () -> Unit,
    onDeleteCommission: () -> Unit,
    onRecordPayment: () -> Unit,
) {
    val messages by deps.commissionRepository
        .observeMessages(workspaceId, commission.id)
        .collectAsState(initial = emptyList())
    val balance = remember(commission, payments) {
        CommissionAccountingEngine.calculateBalance(commission, payments)
    }
    var subTab by remember { mutableStateOf(0) } // 0 = Vinted Chat, 1 = Spacious Order Status
    val scope = rememberCoroutineScope()

    val onChangeStatus: (CommissionStatus) -> Unit = { next ->
        if (next != commission.status) {
            scope.launch {
                val now = MintaraClock.nowEpochMillis()
                deps.commissionRepository.setStatusDirect(workspaceId, commission.id, next, now)
                deps.commissionRepository.sendMessage(
                    workspaceId = workspaceId,
                    commissionId = commission.id,
                    senderRole = "MAKER",
                    body = "[Order Update] Status changed to ${next.label}",
                    nowUtc = now,
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        VintedTopHeader(
            commission = commission,
            onBack = onBack,
            onEdit = onEditCommission,
            onDelete = onDeleteCommission,
        )
        Spacer(modifier = Modifier.height(8.dp))
        MintaraExpressiveSegmentedBar(
            options = listOf("Conversation (${messages.size})", "Status & Order"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (subTab == 0) {
            VintedConversationPane(
                workspaceId = workspaceId,
                commission = commission,
                balance = balance,
                messages = messages,
                deps = deps,
                connectedAccount = connectedAccount,
                onApprove = { onChangeStatus(CommissionStatus.ACCEPTED) },
                onRecordPayment = onRecordPayment,
                onOpenStatusTab = { subTab = 1 },
            )
        } else {
            SpaciousCommissionStatusPane(
                commission = commission,
                balance = balance,
                onRecordPayment = onRecordPayment,
                onSelectStatus = onChangeStatus,
            )
        }
    }
}

@Composable
private fun VintedTopHeader(
    commission: Commission,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to commissions")
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = commission.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
            )
            Text(
                text = buildString {
                    append(commission.clientName)
                    commission.clientContact?.let { append(" • $it") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        commission.clientContact?.let { contact ->
            IconButton(onClick = { clipboard.setText(AnnotatedString(contact)) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy client contact")
            }
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Edit commission")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete commission")
        }
    }
}

@Composable
private fun VintedConversationPane(
    workspaceId: String,
    commission: Commission,
    balance: CommissionBalanceSummary,
    messages: List<CommissionMessage>,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount?,
    onApprove: () -> Unit,
    onRecordPayment: () -> Unit,
    onOpenStatusTab: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var senderRole by remember { mutableStateOf("MAKER") }
    val maxChars = connectedAccount?.limits?.maxMessageChars ?: 200

    Column(modifier = Modifier.fillMaxSize()) {
        VintedPinnedOrderCard(
            commission = commission,
            balance = balance,
            onApprove = onApprove,
            onRecordPayment = onRecordPayment,
            onOpenStatusTab = onOpenStatusTab,
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    VintedStarterTemplatesCard(onPickTemplate = { draft = it.take(maxChars) })
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    VintedMessageBubble(msg = msg, clientName = commission.clientName)
                }
            }
        }
        VintedComposerBar(
            draft = draft,
            senderRole = senderRole,
            maxChars = maxChars,
            clientName = commission.clientName,
            onSenderChange = { senderRole = it },
            onDraftChange = { draft = it.take(maxChars) },
            onSend = {
                val body = draft.trim().take(maxChars)
                if (body.isNotEmpty()) {
                    draft = ""
                    scope.launch {
                        deps.commissionRepository.sendMessage(
                            workspaceId = workspaceId,
                            commissionId = commission.id,
                            senderRole = senderRole,
                            body = body,
                            nowUtc = MintaraClock.nowEpochMillis(),
                        )
                        if (connectedAccount != null) {
                            CommissionCloudSyncClient.pushRemoteMessage(connectedAccount, commission.id, senderRole, body)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun VintedPinnedOrderCard(
    commission: Commission,
    balance: CommissionBalanceSummary,
    onApprove: () -> Unit,
    onRecordPayment: () -> Unit,
    onOpenStatusTab: () -> Unit,
) {
    val tone = when {
        balance.isFullyPaid || commission.status == CommissionStatus.ACCEPTED -> StatusTone.POSITIVE
        commission.status == CommissionStatus.CANCELLED -> StatusTone.NEGATIVE
        else -> StatusTone.WARNING
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${commission.effectivePrice.formatPlain()} • ${commission.type.label}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    )
                    Text(
                        text = "Paid ${balance.netPaid.formatPlain()} • Due ${balance.remainingBalance.formatPlain()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MintaraStatusBadge(label = commission.status.label, tone = tone)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val awaiting = setOf(
                    CommissionStatus.INQUIRY,
                    CommissionStatus.REQUESTED,
                    CommissionStatus.QUOTED,
                    CommissionStatus.AWAITING_APPROVAL,
                )
                if (commission.status in awaiting) {
                    Button(onClick = onApprove) { Text("Accept Offer") }
                }
                OutlinedButton(onClick = onRecordPayment) { Text("Payment") }
                OutlinedButton(onClick = onOpenStatusTab) { Text("Change Status") }
            }
        }
    }
}

@Composable
private fun VintedStarterTemplatesCard(onPickTemplate: (String) -> Unit) {
    MintaraCard {
        Text("Start the conversation", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(
            "Tap a quick reply below or write a message. Status updates also appear automatically in this thread.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        listOf(
            "Hi! Thanks for your request — quote & timeline look good to start!",
            "Quick WIP update: your commission is underway and on schedule.",
            "Finished and ready! Let me know once final payment is sent.",
        ).forEach { tpl ->
            OutlinedButton(
                onClick = { onPickTemplate(tpl) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            ) { Text(tpl, maxLines = 1) }
        }
    }
}

@Composable
private fun VintedMessageBubble(msg: CommissionMessage, clientName: String) {
    if (msg.body.startsWith("[Order Update]")) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = msg.body.removePrefix("[Order Update] ").trim(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        return
    }
    val isMaker = msg.senderRole == "MAKER"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMaker) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMaker) {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF5D1384)),
                contentAlignment = Alignment.Center,
            ) {
                Text(clientName.take(1).uppercase(), color = Color(0xFFF7D8FF), fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isMaker) 20.dp else 4.dp,
                bottomEnd = if (isMaker) 4.dp else 20.dp,
            ),
            color = if (isMaker) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = if (isMaker) "You" else clientName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isMaker) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = msg.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isMaker) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun VintedComposerBar(
    draft: String,
    senderRole: String,
    maxChars: Int,
    clientName: String,
    onSenderChange: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = senderRole == "MAKER", onClick = { onSenderChange("MAKER") }, label = { Text("Send as You") })
                FilterChip(selected = senderRole == "CLIENT", onClick = { onSenderChange("CLIENT") }, label = { Text("Log $clientName") })
            }
            Text(
                text = "${draft.length}/$maxChars",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = { Text("Write a message or offer note…") },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            )
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                IconButton(onClick = onSend) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send message",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaciousCommissionStatusPane(
    commission: Commission,
    balance: CommissionBalanceSummary,
    onRecordPayment: () -> Unit,
    onSelectStatus: (CommissionStatus) -> Unit,
) {
    val statusDescriptions = remember {
        mapOf(
            CommissionStatus.INQUIRY to "Initial question before formal quote",
            CommissionStatus.REQUESTED to "Client submitted commission request details",
            CommissionStatus.QUOTED to "Price quote and timeline sent to client",
            CommissionStatus.AWAITING_APPROVAL to "Waiting for client confirmation or deposit",
            CommissionStatus.ACCEPTED to "Approved and queued in your work schedule",
            CommissionStatus.IN_PROGRESS to "Actively working on the project",
            CommissionStatus.REVISION to "Client requested tweaks or revisions",
            CommissionStatus.DELIVERED to "Delivered files or shipped item to client",
            CommissionStatus.COMPLETED to "Paid in full and closed out",
            CommissionStatus.CANCELLED to "Declined or cancelled order",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MintaraBentoTile(
                    valueText = commission.effectivePrice.formatPlain(),
                    label = "Order Total",
                    subtitle = commission.type.label,
                    containerColor = Color(0xFF235205),
                    contentColor = Color(0xFFD9F7A3),
                    minHeight = 126.dp,
                    modifier = Modifier.weight(1f),
                )
                MintaraBentoTile(
                    valueText = balance.remainingBalance.formatPlain(),
                    label = if (balance.isFullyPaid) "Paid in Full" else "Remaining Due",
                    subtitle = "Paid: ${balance.netPaid.formatPlain()}",
                    containerColor = Color(0xFF064C8C),
                    contentColor = Color(0xFFEAF4FF),
                    minHeight = 126.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onRecordPayment,
                )
            }
        }
        item {
            OutlinedButton(onClick = onRecordPayment, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Payments, contentDescription = null)
                Text("  Record Deposit / Payment / Refund")
            }
        }
        item {
            Text(
                text = "Order Pipeline Status",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        items(CommissionStatus.entries, key = { it.name }) { st ->
            val active = commission.status == st
            MintaraGroupedCardRow(
                icon = Icons.Outlined.CheckCircle,
                title = st.label,
                subtitle = statusDescriptions[st].orEmpty(),
                position = GroupPosition.SINGLE,
                onClick = { onSelectStatus(st) },
                trailing = {
                    if (active) {
                        MintaraStatusBadge(label = "Current", tone = StatusTone.POSITIVE)
                    } else {
                        OutlinedButton(onClick = { onSelectStatus(st) }) { Text("Select") }
                    }
                },
            )
        }
    }
}
