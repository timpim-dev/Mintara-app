package app.mintara

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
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
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.MintaraWavyLinearIndicator
import app.mintara.designsystem.components.StatusTone
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionAccountingEngine
import app.mintara.domain.commissions.CommissionBalanceSummary
import app.mintara.domain.commissions.CommissionMessage
import app.mintara.domain.commissions.CommissionPayment
import app.mintara.domain.commissions.CommissionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@Suppress("LongMethod", "CyclomaticComplexMethod")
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
    var subTab by remember { mutableStateOf(0) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var moderationBanner by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(commission.id, connectedAccount?.accessToken) {
        val acc = connectedAccount ?: return@LaunchedEffect
        if (!commission.id.startsWith("web-")) return@LaunchedEffect
        while (isActive) {
            CommissionCloudSyncClient.pullRemoteMessages(acc, workspaceId, commission.id, deps.commissionRepository)
            delay(4_000L)
        }
    }

    val onChangeStatus: (CommissionStatus) -> Unit = { next ->
        if (next != commission.status) {
            scope.launch {
                val now = MintaraClock.nowEpochMillis()
                val updateBody = "[Order Update] ${next.label}"
                deps.commissionRepository.setStatusDirect(workspaceId, commission.id, next, now)
                val localMsg = deps.commissionRepository.sendMessage(
                    workspaceId = workspaceId,
                    commissionId = commission.id,
                    senderRole = "MAKER",
                    body = updateBody,
                    nowUtc = now,
                )
                if (connectedAccount != null) {
                    CommissionCloudSyncClient.pushRemoteStatus(
                        account = connectedAccount,
                        commissionId = commission.id,
                        status = next,
                        quotedPriceMinor = commission.effectivePrice.minorUnits,
                    )
                    CommissionCloudSyncClient.pushRemoteMessage(
                        account = connectedAccount,
                        commissionId = commission.id,
                        senderRole = "MAKER",
                        body = updateBody,
                        messageId = localMsg.id,
                    )
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        VintedTopHeader(
            commission = commission,
            connectedAccount = connectedAccount,
            onBack = onBack,
            onEdit = onEditCommission,
            onDelete = onDeleteCommission,
            onBlockClient = { showBlockDialog = true },
            onReportAbuse = { showReportDialog = true },
        )
        moderationBanner?.let { banner ->
            Text(
                text = banner,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        MintaraExpressiveSegmentedBar(
            options = listOf("Chat (${messages.size})", "Status & Order"),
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
    if (showBlockDialog) {
        BlockCommissionClientDialog(
            clientName = commission.clientName,
            onDismiss = { showBlockDialog = false },
            onConfirm = {
                showBlockDialog = false
                scope.launch {
                    val now = MintaraClock.nowEpochMillis()
                    deps.commissionRepository.setStatusDirect(workspaceId, commission.id, CommissionStatus.CANCELLED, now)
                    deps.commissionRepository.sendMessage(
                        workspaceId = workspaceId,
                        commissionId = commission.id,
                        senderRole = "MAKER",
                        body = "[Moderation] Client blocked and commission cancelled.",
                        nowUtc = now,
                    )
                    if (connectedAccount != null) {
                        CommissionCloudSyncClient.blockRemoteClient(connectedAccount, commission.id)
                    }
                    moderationBanner = "Client blocked. Future messages on this commission are disabled."
                }
            },
        )
    }
    if (showReportDialog) {
        ReportCommissionAbuseDialog(
            clientName = commission.clientName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, alsoBlock ->
                showReportDialog = false
                scope.launch {
                    if (alsoBlock) {
                        val now = MintaraClock.nowEpochMillis()
                        deps.commissionRepository.setStatusDirect(workspaceId, commission.id, CommissionStatus.CANCELLED, now)
                    }
                    val reported = if (connectedAccount != null) {
                        CommissionCloudSyncClient.reportRemoteAbuse(connectedAccount, commission.id, reason, alsoBlock)
                    } else {
                        true
                    }
                    moderationBanner = if (reported) {
                        "Abuse report submitted" + if (alsoBlock) " and client blocked." else "."
                    } else {
                        "Saved locally; server unreachable right now."
                    }
                }
            },
        )
    }
}

@Composable
private fun VintedTopHeader(
    commission: Commission,
    connectedAccount: ConnectedCloudAccount?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onBlockClient: () -> Unit,
    onReportAbuse: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val trackPath = commission.clientVisibleNotes?.takeIf { it.startsWith("/public/c/") }
    val host = (connectedAccount?.apiBaseUrl ?: DEFAULT_MINTARA_CLOUD_API_URL).removeSuffix("/api").trimEnd('/')

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
                text = commission.clientName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (trackPath != null) {
            IconButton(onClick = { clipboard.setText(AnnotatedString("$host$trackPath")) }) {
                Icon(Icons.Outlined.Link, contentDescription = "Copy client tracking & chat link")
            }
        } else if (commission.clientContact != null) {
            IconButton(onClick = { clipboard.setText(AnnotatedString(commission.clientContact.orEmpty())) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy client email")
            }
        }
        IconButton(onClick = onReportAbuse) {
            Icon(Icons.Outlined.Flag, contentDescription = "Report abuse or user content")
        }
        IconButton(onClick = onBlockClient) {
            Icon(Icons.Outlined.Block, contentDescription = "Block client")
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Edit commission")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete commission")
        }
    }
}

@Suppress("LongMethod")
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
    var moderationError by remember { mutableStateOf<String?>(null) }
    val maxChars = connectedAccount?.limits?.maxMessageChars ?: 200
    val isLiveWebOrder = commission.id.startsWith("web-")
    val imagesUnlocked = connectedAccount?.limits?.commissionImagesEnabled == true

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
            val hasEmbedMsg = messages.any { it.body.startsWith("[Order Embed]") }
            if (!hasEmbedMsg) {
                item(key = "synthetic_embed") {
                    VintedOrderEmbedCard(
                        payload = MobileOrderEmbedPayload(
                            title = commission.title,
                            clientName = commission.clientName,
                            clientEmail = commission.clientContact.orEmpty(),
                            category = commission.type.label,
                            budgetFormatted = commission.effectivePrice.formatPlain(),
                            comments = commission.description.orEmpty(),
                            refId = commission.id.removePrefix("web-").take(8).uppercase(),
                        ),
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                VintedMessageBubble(msg = msg, clientName = commission.clientName)
            }
            if (messages.count { !it.body.startsWith("[Order Embed]") } == 0) {
                item(key = "quick_replies") {
                    VintedStarterTemplatesCard(onPickTemplate = { draft = it.take(maxChars) })
                }
            }
        }
        VintedComposerBar(
            draft = draft,
            senderRole = if (isLiveWebOrder) "MAKER" else senderRole,
            showRoleSwitch = !isLiveWebOrder,
            imagesUnlocked = imagesUnlocked,
            maxChars = maxChars,
            clientName = commission.clientName,
            onSenderChange = { senderRole = it },
            onDraftChange = {
                draft = it.take(maxChars)
                moderationError = null
            },
            onAttachImage = {
                if (!imagesUnlocked) {
                    AuthSessionUiMemory.openProUpgrade()
                } else {
                    draft = (draft + " [Photo Attached] ").trimStart().take(maxChars)
                }
            },
            onSend = {
                val activeRole = if (isLiveWebOrder) "MAKER" else senderRole
                val body = draft.trim().take(maxChars)
                val violation = checkLocalChatModeration(body)
                if (violation != null) {
                    moderationError = violation
                } else if (body.isNotEmpty()) {
                    moderationError = null
                    draft = ""
                    scope.launch {
                        val saved = deps.commissionRepository.sendMessage(
                            workspaceId = workspaceId,
                            commissionId = commission.id,
                            senderRole = activeRole,
                            body = body,
                            nowUtc = MintaraClock.nowEpochMillis(),
                        )
                        if (connectedAccount != null) {
                            CommissionCloudSyncClient.pushRemoteMessage(
                                account = connectedAccount,
                                commissionId = commission.id,
                                senderRole = activeRole,
                                body = body,
                                messageId = saved.id,
                            )
                        }
                    }
                }
            },
        )
        moderationError?.let { err ->
            Text(
                text = err,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

private fun checkLocalChatModeration(body: String): String? {
    val lower = body.lowercase()
    val blocked = listOf("kys", "kill yourself", "nigger", "faggot", "retard", "csam", "free crypto", "claim your prize")
    if (blocked.any { lower.contains(it) }) {
        return "Blocked by chat moderation: abusive or prohibited content."
    }
    if (Regex("https?://\\d+\\.\\d+\\.\\d+\\.\\d+").containsMatchIn(lower)) {
        return "Blocked by chat moderation: direct IP links are not permitted."
    }
    return null
}

@Composable
private fun BlockCommissionClientDialog(
    clientName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.blockClientTitle) },
        text = {
            Text(
                "Blocking $clientName cancels this commission and prevents them from sending any more " +
                    "messages on its tracking link.",
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text(str.blockClient) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(str.cancelLabel) }
        },
    )
}

@Composable
private fun ReportCommissionAbuseDialog(
    clientName: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, alsoBlock: Boolean) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    var alsoBlock by remember { mutableStateOf(true) }
    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.reportUserTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Report abusive, spam, or policy-violating messages from $clientName.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text(str.reportReasonLabel) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { alsoBlock = !alsoBlock },
                ) {
                    Checkbox(checked = alsoBlock, onCheckedChange = { alsoBlock = it })
                    Text(str.alsoBlockClient, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(reason.ifBlank { "Abusive or spam content" }, alsoBlock) }) {
                Text(str.submitReport)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(str.cancelLabel) }
        },
    )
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
    val awaiting = setOf(
        CommissionStatus.INQUIRY,
        CommissionStatus.REQUESTED,
        CommissionStatus.QUOTED,
        CommissionStatus.AWAITING_APPROVAL,
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val str = LocalStrings.current
                    Text(
                        text = commission.effectivePrice.formatPlain(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    )
                    Text(
                        text = "${str.dueLabel} ${balance.remainingBalance.formatPlain()}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MintaraStatusBadge(label = commission.status.label, tone = tone)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val str = LocalStrings.current
                if (commission.status in awaiting) {
                    MintaraUniformPillButton(
                        label = str.acceptOffer,
                        filled = true,
                        modifier = Modifier.weight(1f),
                        onClick = onApprove,
                    )
                }
                MintaraUniformPillButton(
                    label = str.paymentLabel,
                    modifier = Modifier.weight(1f),
                    onClick = onRecordPayment,
                )
                MintaraUniformPillButton(
                    label = str.changeStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenStatusTab,
                )
            }
        }
    }
}

@Composable
private fun VintedStarterTemplatesCard(onPickTemplate: (String) -> Unit) {
    MintaraCard {
        Text("Quick Replies", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Quote Ready 👋" to "Hi! Your quote & timeline are ready whenever you'd like to start.",
                "In Progress ⚡" to "Quick update: your commission is underway and on schedule!",
                "Ready to Deliver ✨" to "Finished and ready to deliver!",
            ).forEach { (shortLabel, fullText) ->
                MintaraUniformPillButton(
                    label = shortLabel,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onPickTemplate(fullText) },
                )
            }
        }
    }
}

private val EmbedJson = Json { ignoreUnknownKeys = true }

@Composable
private fun VintedOrderEmbedCard(payload: MobileOrderEmbedPayload) {
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = Color(0xFF5D1384),
                contentColor = Color(0xFFF7D8FF),
            ) {
                Text(
                    text = "COMMISSION REQUEST",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    maxLines = 1,
                )
            }
            MintaraStatusBadge(label = payload.category.ifBlank { "Custom" }, tone = StatusTone.POSITIVE)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = payload.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        )
        Text(
            text = buildString {
                append(payload.clientName)
                if (payload.clientEmail.isNotBlank()) append(" • ${payload.clientEmail}")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MintaraBentoTile(
                valueText = payload.budgetFormatted,
                label = "Budget",
                containerColor = Color(0xFF235205),
                contentColor = Color(0xFFD9F7A3),
                minHeight = 92.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraBentoTile(
                valueText = "#${payload.refId.ifBlank { "ORDER" }}",
                label = "Ref ID",
                containerColor = Color(0xFF064C8C),
                contentColor = Color(0xFFEAF4FF),
                minHeight = 92.dp,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "CLIENT BRIEF & COMMENTS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = payload.comments.ifBlank { "No additional comments provided." },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun VintedMessageBubble(msg: CommissionMessage, clientName: String) {
    if (msg.body.startsWith("[Order Embed]")) {
        val rawJson = msg.body.removePrefix("[Order Embed]")
        val parsed = remember(rawJson) {
            runCatching { EmbedJson.decodeFromString<MobileOrderEmbedPayload>(rawJson) }.getOrNull()
        }
        if (parsed != null) {
            VintedOrderEmbedCard(payload = parsed)
            return
        }
    }
    if (msg.body.startsWith("[Order Update]")) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = msg.body.removePrefix("[Order Update]").trim(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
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
                modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF5D1384)),
                contentAlignment = Alignment.Center,
            ) {
                Text(clientName.take(1).uppercase(), color = Color(0xFFF7D8FF), fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = if (isMaker) 22.dp else 5.dp,
                bottomEnd = if (isMaker) 5.dp else 22.dp,
            ),
            color = if (isMaker) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
                Text(
                    text = msg.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isMaker) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun VintedComposerBar(
    draft: String,
    senderRole: String,
    showRoleSwitch: Boolean,
    imagesUnlocked: Boolean,
    maxChars: Int,
    clientName: String,
    onSenderChange: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onAttachImage: () -> Unit,
    onSend: () -> Unit,
) {
    val str = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showRoleSwitch) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MintaraUniformPillButton(
                    label = str.sendAsYou,
                    filled = senderRole == "MAKER",
                    modifier = Modifier.weight(1f),
                    onClick = { onSenderChange("MAKER") },
                )
                MintaraUniformPillButton(
                    label = "Log $clientName",
                    filled = senderRole == "CLIENT",
                    modifier = Modifier.weight(1f),
                    onClick = { onSenderChange("CLIENT") },
                )
            }
        }
        if (draft.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${draft.length}/$maxChars ${str.charsPerMsg}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MintaraWavyLinearIndicator(
                progress = draft.length.toFloat() / maxChars.coerceAtLeast(1).toFloat(),
                strokeWidth = 4.dp,
                waveAmplitude = 3.dp,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAttachImage)
                    .alpha(if (imagesUnlocked) 1f else 0.42f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = if (imagesUnlocked) "Attach image" else "Pro commission images",
                    )
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = { Text(str.messagePlaceholder) },
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            ) {
                IconButton(onClick = onSend) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send",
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
    val stageProgress = remember(commission.status) {
        val idx = CommissionStatus.entries.indexOf(commission.status).coerceAtLeast(0)
        ((idx + 1).toFloat() / CommissionStatus.entries.size.toFloat()).coerceIn(0.1f, 1f)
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
                    minHeight = 130.dp,
                    modifier = Modifier.weight(1f),
                )
                MintaraBentoTile(
                    valueText = balance.remainingBalance.formatPlain(),
                    label = if (balance.isFullyPaid) "Paid" else "Remaining",
                    subtitle = "Paid ${balance.netPaid.formatPlain()}",
                    containerColor = Color(0xFF064C8C),
                    contentColor = Color(0xFFEAF4FF),
                    minHeight = 130.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onRecordPayment,
                )
            }
        }
        item {
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = commission.status.label,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    )
                    MintaraUniformPillButton(
                        label = "Record Payment",
                        icon = Icons.Outlined.Payments,
                        onClick = onRecordPayment,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                MintaraWavyLinearIndicator(progress = stageProgress)
            }
        }
        items(CommissionStatus.entries, key = { it.name }) { st ->
            val active = commission.status == st
            MintaraGroupedCardRow(
                icon = Icons.Outlined.CheckCircle,
                title = st.label,
                subtitle = if (active) "Active Stage" else "Tap to switch",
                position = GroupPosition.SINGLE,
                onClick = { onSelectStatus(st) },
                trailing = {
                    if (active) {
                        MintaraStatusBadge(label = "Current", tone = StatusTone.POSITIVE)
                    } else {
                        MintaraUniformPillButton(label = "Select", onClick = { onSelectStatus(st) })
                    }
                },
            )
        }
    }
}
