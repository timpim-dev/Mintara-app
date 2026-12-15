package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionMessage
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.LocalCommissionLink
import kotlinx.coroutines.launch

internal fun LazyListScope.commissionLinksTabItems(
    links: List<LocalCommissionLink>,
    connectedAccount: ConnectedCloudAccount,
    onCreateLink: () -> Unit,
    onCopyLink: (String) -> Unit,
    onRevokeLink: (String) -> Unit,
) {
    val activeCount = links.count { it.isActive }
    val limits = connectedAccount.limits
    val canCreateMore = activeCount < limits.maxRequestLinks
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MintaraBentoTile(
                valueText = limits.tierName,
                label = "Commission Links",
                subtitle = "Max ${limits.maxCommissionsPerLink} commissions/link • ${limits.maxStorageMb} MB",
                containerColor = Color(0xFF5D1384),
                contentColor = Color(0xFFF7D8FF),
                minHeight = 140.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraScallopBadge(
                primaryText = "$activeCount/${limits.maxRequestLinks}",
                secondaryText = "Active",
                size = 136.dp,
                lobes = 12,
            )
        }
    }
    item {
        MintaraCard {
            Text(
                text = "Connected: ${connectedAccount.email}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (limits.commissionImagesEnabled) {
                    "Share links below (up to ${limits.maxRequestLinks} active, ${limits.maxCommissionsPerLink} commissions/link). " +
                        "Commission images & ${limits.maxMessageChars}-char messages are unlocked."
                } else {
                    "Free plan allows up to ${limits.maxRequestLinks} links, ${limits.maxCommissionsPerLink} commissions/link, " +
                        "and ${limits.maxMessageChars}-char messages. Upgrade to Pro or Self-Hosted for 50 links, 200/link & images."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (links.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No commission links created",
                description = "Create a shareable request link so people can commission you and leave their contact details.",
            )
        }
    } else {
        items(links, key = { it.id }) { link ->
            CommissionLinkCard(
                link = link,
                backendBaseUrl = connectedAccount.apiBaseUrl,
                onCopyLink = onCopyLink,
                onRevokeLink = onRevokeLink,
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = if (canCreateMore) {
                "Create Commission Link"
            } else {
                "Limit Reached (${limits.maxRequestLinks}/${limits.maxRequestLinks})"
            },
            icon = Icons.Outlined.AddLink,
            enabled = canCreateMore,
            onClick = onCreateLink,
        )
    }
}

@Composable
private fun CommissionLinkCard(
    link: LocalCommissionLink,
    backendBaseUrl: String?,
    onCopyLink: (String) -> Unit,
    onRevokeLink: (String) -> Unit,
) {
    val host = (backendBaseUrl ?: "https://your-mintara-server.example").removeSuffix("/api").trimEnd('/')
    val fullUrl = "$host/public/r/${link.token}"
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(link.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    link.allowedTypes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MintaraStatusBadge(
                label = if (link.isActive) "Active" else "Revoked",
                tone = if (link.isActive) StatusTone.POSITIVE else StatusTone.NEUTRAL,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = fullUrl,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
        )
        if (link.isActive) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onCopyLink(fullUrl) }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                    Text("  Copy Link")
                }
                OutlinedButton(onClick = { onRevokeLink(link.id) }) {
                    Icon(Icons.Outlined.LinkOff, contentDescription = null)
                    Text("  Revoke")
                }
            }
        }
    }
}

@Composable
internal fun CreateCommissionLinkDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("Open Commissions") }
    var types by remember { mutableStateOf("Art, 3D Print, Custom") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Shareable Commission Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Public page title") })
                OutlinedTextField(value = types, onValueChange = { types = it }, label = { Text("Allowed types / materials") })
                Text(
                    "Generates a random 256-bit token. Internal costs and private client lists are never exposed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, types) }) { Text("Create Link") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommissionManageAndChatDialog(
    workspaceId: String,
    commission: Commission,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount? = null,
    onDismiss: () -> Unit,
) {
    val messages by deps.commissionRepository
        .observeMessages(workspaceId, commission.id)
        .collectAsState(initial = emptyList())
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var senderRole by remember { mutableStateOf("MAKER") }
    val maxChars = connectedAccount?.limits?.maxMessageChars ?: 200
    val imagesEnabled = connectedAccount?.limits?.commissionImagesEnabled == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${commission.title} (${commission.clientName})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                commission.clientContact?.let { contact ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Contact: $contact", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { clipboard.setText(AnnotatedString(contact)) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy client contact")
                        }
                    }
                }
                CommissionStatusControls(
                    currentStatus = commission.status,
                    onStatusSelected = { nextStatus ->
                        scope.launch {
                            deps.commissionRepository.setStatusDirect(
                                workspaceId,
                                commission.id,
                                nextStatus,
                                MintaraClock.nowEpochMillis(),
                            )
                        }
                    },
                )
                CommissionChatSection(
                    messages = messages,
                    senderRole = senderRole,
                    draft = draft,
                    maxChars = maxChars,
                    imagesEnabled = imagesEnabled,
                    onSenderChange = { senderRole = it },
                    onDraftChange = { draft = it.take(maxChars) },
                    onSend = {
                        if (draft.isNotBlank()) {
                            val text = draft.take(maxChars)
                            draft = ""
                            scope.launch {
                                deps.commissionRepository.sendMessage(
                                    workspaceId = workspaceId,
                                    commissionId = commission.id,
                                    senderRole = senderRole,
                                    body = text,
                                    nowUtc = MintaraClock.nowEpochMillis(),
                                )
                            }
                        }
                    },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommissionStatusControls(
    currentStatus: CommissionStatus,
    onStatusSelected: (CommissionStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Quick decision", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { onStatusSelected(CommissionStatus.ACCEPTED) }) { Text("Approve") }
            OutlinedButton(onClick = { onStatusSelected(CommissionStatus.AWAITING_APPROVAL) }) { Text("Pending") }
            OutlinedButton(onClick = { onStatusSelected(CommissionStatus.CANCELLED) }) { Text("Deny") }
        }
        Text("Set any status", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CommissionStatus.entries.forEach { st ->
                FilterChip(
                    selected = currentStatus == st,
                    onClick = { onStatusSelected(st) },
                    label = { Text(st.label) },
                )
            }
        }
    }
}

@Composable
private fun CommissionChatSection(
    messages: List<CommissionMessage>,
    senderRole: String,
    draft: String,
    maxChars: Int,
    imagesEnabled: Boolean,
    onSenderChange: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Client chat (${messages.size}) • ${draft.length}/$maxChars chars" +
                if (imagesEnabled) " • Images ON" else "",
            style = MaterialTheme.typography.labelLarge,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        "No messages yet. Log client messages or draft your replies here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMaker = msg.senderRole == "MAKER"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isMaker) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isMaker) "You (Maker)" else "Client",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(text = msg.body, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = senderRole == "MAKER", onClick = { onSenderChange("MAKER") }, label = { Text("Reply") })
            FilterChip(selected = senderRole == "CLIENT", onClick = { onSenderChange("CLIENT") }, label = { Text("Log Client") })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                label = { Text("Message…") },
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onSend) { Text("Send") }
        }
    }
}
