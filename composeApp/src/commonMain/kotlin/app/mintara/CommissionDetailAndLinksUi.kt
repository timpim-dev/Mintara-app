package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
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
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.CommissionType
import app.mintara.domain.commissions.LocalCommissionLink
import app.mintara.domain.repository.CommissionRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class RemoteCreatePublicLinkBody(
    val title: String,
    val allowedMaterials: List<String>,
    val allowFileUploads: Boolean = false,
)

@Serializable
internal data class RemoteCreatedLinkDto(
    val linkId: String,
    val rawToken: String,
    val publicPath: String,
)

@Serializable
private data class RemoteCommissionMsgBody(
    val senderRole: String,
    val body: String,
)

@Serializable
internal data class RemoteSubmissionItemDto(
    val submissionId: String,
    val customerName: String,
    val customerContact: String = "",
    val requestedItem: String,
    val notes: String = "",
    val budgetMinor: Long = 0L,
    val currencyCode: String = "USD",
    val createdAtUtc: Long = 0L,
)

internal object CommissionCloudSyncClient {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun client() = HttpClient { install(ContentNegotiation) { json(json) } }

    suspend fun createRemotePublicLink(
        account: ConnectedCloudAccount,
        title: String,
        allowedTypes: String,
    ): Result<RemoteCreatedLinkDto> = runCatching {
        val http = client()
        try {
            val tags = allowedTypes.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Custom") }
            val resp = http.post("${account.apiBaseUrl}/v1/public-links") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                contentType(ContentType.Application.Json)
                setBody(
                    RemoteCreatePublicLinkBody(
                        title = title.trim().ifEmpty { "Open Commissions" },
                        allowedMaterials = tags,
                        allowFileUploads = account.limits.commissionImagesEnabled,
                    ),
                )
            }
            if (!resp.status.isSuccess()) {
                error("Could not publish link on server (HTTP ${resp.status.value})")
            }
            resp.body<RemoteCreatedLinkDto>()
        } finally {
            http.close()
        }
    }

    suspend fun revokeRemotePublicLink(account: ConnectedCloudAccount, linkId: String) {
        val http = client()
        try {
            runCatching {
                http.delete("${account.apiBaseUrl}/v1/public-links/$linkId") {
                    header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                }
            }
        } finally {
            http.close()
        }
    }

    suspend fun pushRemoteMessage(
        account: ConnectedCloudAccount,
        commissionId: String,
        senderRole: String,
        body: String,
    ) {
        val http = client()
        try {
            runCatching {
                http.post("${account.apiBaseUrl}/v1/commissions/$commissionId/messages") {
                    header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                    contentType(ContentType.Application.Json)
                    setBody(RemoteCommissionMsgBody(senderRole = senderRole, body = body))
                }
            }
        } finally {
            http.close()
        }
    }

    suspend fun pullRemoteSubmissions(
        account: ConnectedCloudAccount,
        workspaceId: String,
        repository: CommissionRepository,
        existingIds: Set<String>,
        nowUtc: Long,
    ): Int {
        val http = client()
        return try {
            val resp = http.get("${account.apiBaseUrl}/v1/commissions/submissions") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
            }
            if (!resp.status.isSuccess()) return 0
            val items = resp.body<List<RemoteSubmissionItemDto>>().filter { "web-${it.submissionId}" !in existingIds }
            items.forEach { sub -> importSingleSubmission(sub, workspaceId, repository, nowUtc) }
            items.size
        } catch (_: Throwable) {
            0
        } finally {
            http.close()
        }
    }

    private suspend fun importSingleSubmission(
        sub: RemoteSubmissionItemDto,
        workspaceId: String,
        repository: CommissionRepository,
        nowUtc: Long,
    ) {
        val deterministicId = "web-${sub.submissionId}"
        val curr = runCatching { CurrencyCode(sub.currencyCode) }.getOrDefault(CurrencyCode.USD)
        val price = Money(sub.budgetMinor.coerceAtLeast(2500L), curr)
        val ts = if (sub.createdAtUtc > 0L) sub.createdAtUtc else nowUtc
        repository.createCommission(
            Commission(
                id = deterministicId,
                workspaceId = workspaceId,
                clientName = sub.customerName,
                clientContact = sub.customerContact.ifBlank { null },
                title = sub.requestedItem,
                description = sub.notes.ifBlank { null },
                type = CommissionType.CUSTOM,
                status = CommissionStatus.REQUESTED,
                quotedPrice = price,
            ),
            nowUtc = ts,
        )
        if (sub.notes.isNotBlank()) {
            repository.sendMessage(workspaceId, deterministicId, "CLIENT", sub.notes, ts)
        }
    }
}

internal fun LazyListScope.commissionLinksTabItems(
    links: List<LocalCommissionLink>,
    connectedAccount: ConnectedCloudAccount,
    linkSyncMessage: String?,
    onCreateLink: () -> Unit,
    onSyncSubmissions: () -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onRevokeLink: (String) -> Unit,
    onDeleteLink: (String) -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Cloud Request Pages", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Mobile-ready public web forms published to your Mintara Cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onSyncSubmissions) {
                    Icon(Icons.Outlined.Sync, contentDescription = null)
                    Text("  Sync Inbox")
                }
            }
            linkSyncMessage?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (links.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No commission links created",
                description = "Create a shareable request link so clients can submit commissions from any mobile or desktop browser.",
            )
        }
    } else {
        items(links, key = { it.id }) { link ->
            CommissionLinkCard(
                link = link,
                backendBaseUrl = connectedAccount.apiBaseUrl,
                onCopyLink = onCopyLink,
                onOpenLink = onOpenLink,
                onRevokeLink = onRevokeLink,
                onDeleteLink = onDeleteLink,
            )
        }
    }
    item {
        MintaraExpressiveCtaButton(
            label = if (canCreateMore) {
                "Create Live Commission Link"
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
    onOpenLink: (String) -> Unit,
    onRevokeLink: (String) -> Unit,
    onDeleteLink: (String) -> Unit,
) {
    val host = (backendBaseUrl ?: DEFAULT_MINTARA_CLOUD_API_URL).removeSuffix("/api").trimEnd('/')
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
                label = if (link.isActive) "Live" else "Revoked",
                tone = if (link.isActive) StatusTone.POSITIVE else StatusTone.NEUTRAL,
            )
            IconButton(onClick = { onDeleteLink(link.id) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete link record")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = fullUrl,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (link.isActive) {
                OutlinedButton(onClick = { onCopyLink(fullUrl) }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                    Text("  Copy")
                }
                OutlinedButton(onClick = { onOpenLink(fullUrl) }) {
                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = null)
                    Text("  Preview")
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
    isCreating: Boolean,
    errorMsg: String?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("Open Commissions") }
    var types by remember { mutableStateOf("Art, 3D Print, Custom") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Live Commission Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Public web page title") },
                )
                OutlinedTextField(
                    value = types,
                    onValueChange = { types = it },
                    label = { Text("Allowed types / materials (comma-separated)") },
                )
                Text(
                    "Publishes a mobile-friendly M3 Expressive commission request page directly on your connected cloud server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !isCreating, onClick = { onSave(title, types) }) {
                Text(if (isCreating) "Publishing…" else "Publish Link")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
