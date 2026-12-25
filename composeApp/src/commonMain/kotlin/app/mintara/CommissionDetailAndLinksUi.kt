package app.mintara

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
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
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.MintaraWavyLinearIndicator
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
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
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
    val messageId: String? = null,
)

@Serializable
private data class RemoteStatusPatchBody(
    val status: String,
    val quotedPriceMinor: Long? = null,
)

@Serializable
private data class RemoteAbuseReportBody(
    val reason: String,
    val blockClient: Boolean = false,
)

@Serializable
internal data class RemoteWebChatMsgDto(
    val messageId: String,
    val submissionId: String = "",
    val senderRole: String,
    val body: String,
    val sentAtUtc: Long = 0L,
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
    val linkTitle: String = "Commission Request",
    val desiredMaterial: String = "Custom",
    val trackingPath: String = "",
    val status: String = "REQUESTED",
    val quotedPriceMinor: Long = 0L,
)

@Serializable
internal data class MobileOrderEmbedPayload(
    val title: String,
    val clientName: String,
    val clientEmail: String = "",
    val category: String = "Custom",
    val budgetFormatted: String = "Open Quote",
    val comments: String = "",
    val linkTitle: String = "Commission Request",
    val refId: String = "",
)

@Suppress("TooManyFunctions")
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
                error("Could not publish link (HTTP ${resp.status.value})")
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

    suspend fun deleteRemoteCommission(account: ConnectedCloudAccount?, commissionId: String) {
        if (account == null || !commissionId.startsWith("web-")) return
        val http = client()
        try {
            runCatching {
                http.delete("${account.apiBaseUrl}/v1/commissions/$commissionId") {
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
        messageId: String? = null,
    ) {
        val http = client()
        try {
            runCatching {
                http.post("${account.apiBaseUrl}/v1/commissions/$commissionId/messages") {
                    header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                    contentType(ContentType.Application.Json)
                    setBody(RemoteCommissionMsgBody(senderRole = senderRole, body = body, messageId = messageId))
                }
            }
        } finally {
            http.close()
        }
    }

    suspend fun pushRemoteStatus(
        account: ConnectedCloudAccount,
        commissionId: String,
        status: CommissionStatus,
        quotedPriceMinor: Long,
    ) {
        if (!commissionId.startsWith("web-")) return
        val http = client()
        try {
            runCatching {
                http.patch("${account.apiBaseUrl}/v1/commissions/$commissionId/status") {
                    header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                    contentType(ContentType.Application.Json)
                    setBody(RemoteStatusPatchBody(status = status.name, quotedPriceMinor = quotedPriceMinor))
                }
            }
        } finally {
            http.close()
        }
    }

    suspend fun blockRemoteClient(
        account: ConnectedCloudAccount,
        commissionId: String,
    ): Boolean {
        if (!commissionId.startsWith("web-")) return true
        val http = client()
        return try {
            val resp = http.post("${account.apiBaseUrl}/v1/commissions/$commissionId/block") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
            }
            resp.status.isSuccess()
        } catch (_: Throwable) {
            false
        } finally {
            http.close()
        }
    }

    suspend fun reportRemoteAbuse(
        account: ConnectedCloudAccount,
        commissionId: String,
        reason: String,
        blockClient: Boolean,
    ): Boolean {
        val http = client()
        return try {
            val resp = http.post("${account.apiBaseUrl}/v1/commissions/$commissionId/report") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                contentType(ContentType.Application.Json)
                setBody(RemoteAbuseReportBody(reason = reason, blockClient = blockClient))
            }
            resp.status.isSuccess()
        } catch (_: Throwable) {
            false
        } finally {
            http.close()
        }
    }

    suspend fun pullRemoteMessages(
        account: ConnectedCloudAccount,
        workspaceId: String,
        commissionId: String,
        repository: CommissionRepository,
    ): List<RemoteWebChatMsgDto> {
        if (!commissionId.startsWith("web-")) return emptyList()
        val http = client()
        return try {
            val resp = http.get("${account.apiBaseUrl}/v1/commissions/$commissionId/messages") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
            }
            if (!resp.status.isSuccess()) return emptyList()
            val remoteMsgs = resp.body<List<RemoteWebChatMsgDto>>()
            remoteMsgs.forEach { m ->
                val role = if (m.senderRole == "MAKER") "MAKER" else "CLIENT"
                if (m.body.isNotBlank()) {
                    repository.sendMessage(
                        workspaceId = workspaceId,
                        commissionId = commissionId,
                        senderRole = role,
                        body = m.body,
                        nowUtc = if (m.sentAtUtc > 0L) m.sentAtUtc else 1L,
                        overrideMessageId = m.messageId,
                    )
                }
            }
            remoteMsgs
        } catch (_: Throwable) {
            emptyList()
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
            val all = resp.body<List<RemoteSubmissionItemDto>>()
            val fresh = all.filter { "web-${it.submissionId}" !in existingIds }
            fresh.forEach { sub -> importSingleSubmission(sub, workspaceId, repository, nowUtc) }
            fresh.size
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
        val minor = (if (sub.quotedPriceMinor > 0L) sub.quotedPriceMinor else sub.budgetMinor).coerceAtLeast(2500L)
        val price = Money(minor, curr)
        val ts = if (sub.createdAtUtc > 0L) sub.createdAtUtc else nowUtc
        val mappedStatus = runCatching { CommissionStatus.valueOf(sub.status) }.getOrDefault(CommissionStatus.REQUESTED)
        repository.createCommission(
            Commission(
                id = deterministicId,
                workspaceId = workspaceId,
                clientName = sub.customerName,
                clientContact = sub.customerContact.ifBlank { null },
                title = sub.requestedItem,
                description = sub.notes.ifBlank { null },
                type = CommissionType.CUSTOM,
                status = mappedStatus,
                quotedPrice = price,
                clientVisibleNotes = sub.trackingPath.ifBlank { null },
            ),
            nowUtc = ts,
        )
        val budgetText = if (sub.budgetMinor > 0L) {
            Money(sub.budgetMinor, curr).formatPlain()
        } else {
            "Open Quote"
        }
        val embedBody = "[Order Embed]" + json.encodeToString(
            MobileOrderEmbedPayload(
                title = sub.requestedItem,
                clientName = sub.customerName,
                clientEmail = sub.customerContact,
                category = sub.desiredMaterial.ifBlank { "Custom" },
                budgetFormatted = budgetText,
                comments = sub.notes,
                linkTitle = sub.linkTitle,
                refId = sub.submissionId.take(8).uppercase(),
            ),
        )
        repository.sendMessage(
            workspaceId = workspaceId,
            commissionId = deterministicId,
            senderRole = "CLIENT",
            body = embedBody,
            nowUtc = ts,
            overrideMessageId = "init-${sub.submissionId}",
        )
    }
}

@Suppress("LongParameterList")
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
    val quotaProgress = (activeCount.toFloat() / limits.maxRequestLinks.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    item {
        val str = LocalStrings.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MintaraBentoTile(
                valueText = limits.tierName,
                label = str.tabRequestLinks,
                subtitle = str.tapLabel,
                containerColor = Color(0xFF5D1384),
                contentColor = Color(0xFFF7D8FF),
                minHeight = 140.dp,
                modifier = Modifier.weight(1f),
                onClick = { AuthSessionUiMemory.openUsageScreen() },
            )
            MintaraScallopBadge(
                primaryText = "$activeCount/${limits.maxRequestLinks}",
                secondaryText = str.activeLabel,
                size = 136.dp,
                lobes = 12,
            )
        }
    }
    item {
        val str = LocalStrings.current
        MintaraCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    MintaraWavyLinearIndicator(progress = quotaProgress)
                }
                MintaraUniformPillButton(
                    label = str.syncInbox,
                    icon = Icons.Outlined.Sync,
                    onClick = onSyncSubmissions,
                )
            }
            linkSyncMessage?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    if (links.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noRequestLinksYet,
                description = str.noRequestLinksDesc,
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
            label = if (canCreateMore) "Create Commission Link" else "Link Limit Reached",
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
                Text(
                    text = link.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                )
                Text(
                    text = link.allowedTypes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            MintaraStatusBadge(
                label = if (link.isActive) "Live" else "Closed",
                tone = if (link.isActive) StatusTone.POSITIVE else StatusTone.NEUTRAL,
            )
            IconButton(onClick = { onDeleteLink(link.id) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete link")
            }
        }
        if (link.isActive) {
            val str = LocalStrings.current
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MintaraUniformPillButton(
                    label = str.copyLabel,
                    icon = Icons.Outlined.ContentCopy,
                    filled = true,
                    modifier = Modifier.weight(1f),
                    onClick = { onCopyLink(fullUrl) },
                )
                MintaraUniformPillButton(
                    label = str.openLabel,
                    icon = Icons.Outlined.OpenInBrowser,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenLink(fullUrl) },
                )
                MintaraUniformPillButton(
                    label = str.revokeLabel,
                    icon = Icons.Outlined.LinkOff,
                    modifier = Modifier.weight(1f),
                    onClick = { onRevokeLink(link.id) },
                )
            }
        }
    }
}

@Composable
internal fun CreateCommissionLinkDialog(
    isCreating: Boolean,
    imagesUnlocked: Boolean,
    errorMsg: String?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("Open Commissions") }
    var types by remember { mutableStateOf("Art, 3D Print, Custom") }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.newCommissionLinkTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(str.pageTitleLabel) },
                )
                OutlinedTextField(
                    value = types,
                    onValueChange = { types = it },
                    label = { Text(str.categoriesCommaLabel) },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!imagesUnlocked) Modifier.clickable { AuthSessionUiMemory.openProUpgrade() } else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).alpha(if (imagesUnlocked) 1f else 0.45f),
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null)
                        Text(
                            text = "Reference Images",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                    if (imagesUnlocked) {
                        MintaraStatusBadge(label = str.enabledLabel, tone = StatusTone.POSITIVE)
                    } else {
                        MintaraProCrownPill(onClick = { AuthSessionUiMemory.openProUpgrade() }, label = "PRO")
                    }
                }
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = if (isCreating) "Publishing…" else "Publish",
                confirmEnabled = !isCreating,
                onDismiss = onDismiss,
                onConfirm = { onSave(title, types) },
            )
        },
    )
}
