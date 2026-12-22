package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import io.ktor.client.request.delete
import io.ktor.client.statement.bodyAsText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraDialogActionRow
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.MintaraWavyLinearIndicator
import app.mintara.designsystem.components.StatusTone
import app.mintara.domain.model.BackendMode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val DEFAULT_MINTARA_CLOUD_API_URL = "https://cloud-minitra.felixx.dev/api"

@Serializable
data class AppQuotaLimits(
    val tierName: String = "Free",
    val maxRequestLinks: Int = 5,
    val maxCommissionsPerLink: Int = 10,
    val maxMessageChars: Int = 200,
    val aiTradeEstimationEnabled: Boolean = false,
    val commissionImagesEnabled: Boolean = false,
    val maxStorageBytes: Long = 25L * 1024L * 1024L,
    val maxDevices: Int = 2,
) {
    val maxStorageMb: Long get() = maxStorageBytes / (1024L * 1024L)
}

data class ConnectedCloudAccount(
    val backendMode: BackendMode,
    val apiBaseUrl: String,
    val email: String,
    val tenantId: String,
    val accessToken: String,
    val planTier: String,
    val limits: AppQuotaLimits,
    val storageUsedBytes: Long = 0L,
    val emailVerified: Boolean = true,
    val alwaysRequireLogin2fa: Boolean = false,
) {
    val isProOrSelfHosted: Boolean
        get() = planTier != "FREE" || backendMode == BackendMode.SELF_HOSTED
}

@Serializable
private data class RemoteRegisterBody(val email: String, val password: String, val region: String = "EU")

@Serializable
private data class RemoteLoginBody(val email: String, val password: String)

@Serializable
private data class RemoteUpdateSecurityBody(val alwaysRequireLogin2fa: Boolean)

@Serializable
private data class RemoteAuthResponse(
    val accessToken: String,
    val tenantId: String,
    val email: String,
    val planTier: String = "FREE",
    val limits: AppQuotaLimits = AppQuotaLimits(),
    val storageUsedBytes: Long = 0L,
    val emailVerified: Boolean = true,
    val alwaysRequireLogin2fa: Boolean = false,
)

@Serializable
private data class RemoteAccountSummaryDto(
    val tenantId: String,
    val email: String,
    val planTier: String = "FREE",
    val storageUsedBytes: Long = 0L,
    val effectiveLimits: AppQuotaLimits = AppQuotaLimits(),
    val emailVerified: Boolean = true,
    val alwaysRequireLogin2fa: Boolean = false,
)

@Serializable
private data class RemoteVerify2faBody(val challengeId: String, val code: String)

@Serializable
private data class Remote2faChallengeResponse(
    val requiresEmail2fa: Boolean = true,
    val challengeId: String,
    val emailMasked: String = "",
    val message: String = "Enter the 6-digit code sent to your email.",
)

@Serializable
private data class RemoteErrorResponse(val error: String = "Authentication failed")

sealed interface CloudAuthOutcome {
    data class Authenticated(val account: ConnectedCloudAccount) : CloudAuthOutcome
    data class NeedsEmail2fa(
        val mode: BackendMode,
        val apiBaseUrl: String,
        val challengeId: String,
        val emailMasked: String,
        val message: String,
    ) : CloudAuthOutcome
}

sealed interface SessionRefreshOutcome {
    data class Updated(val account: ConnectedCloudAccount) : SessionRefreshOutcome
    data object Unauthorized : SessionRefreshOutcome
    data object OfflineOrUnchanged : SessionRefreshOutcome
}

@Suppress("TooManyFunctions")
object CloudAuthClient {
    private val jsonConfig = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun createClient(): HttpClient = HttpClient {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
    }

    internal fun normalizeHttpsBase(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        val withScheme = if (!trimmed.contains("://") && trimmed.isNotBlank()) "https://$trimmed" else trimmed
        require(withScheme.startsWith("https://") && withScheme.length > "https://".length) {
            "Enter a valid HTTPS server URL"
        }
        return withScheme
    }

    internal fun candidateApiBases(cleanBase: String): List<String> =
        if (cleanBase.endsWith("/api")) listOf(cleanBase) else listOf("$cleanBase/api", cleanBase)

    suspend fun authenticate(
        mode: BackendMode,
        apiBaseUrl: String,
        email: String,
        password: String,
        isRegister: Boolean,
    ): Result<CloudAuthOutcome> = runCatching {
        val cleanBase = normalizeHttpsBase(apiBaseUrl)
        require(email.contains("@")) { "Enter a valid email address" }
        require(password.length >= 8) { "Password must be at least 8 characters" }

        val client = createClient()
        try {
            val candidates = if (mode == BackendMode.SELF_HOSTED) candidateApiBases(cleanBase) else listOf(cleanBase)
            val pathSuffix = if (isRegister) "/v1/auth/register" else "/v1/auth/login"
            var resolvedBase = candidates.first()
            var response = postCredentials(client, resolvedBase + pathSuffix, email.trim(), password, isRegister)
            if (response.status == HttpStatusCode.NotFound && candidates.size > 1) {
                resolvedBase = candidates[1]
                response = postCredentials(client, resolvedBase + pathSuffix, email.trim(), password, isRegister)
            }
            if (response.status == HttpStatusCode.Accepted) {
                val ch = response.body<Remote2faChallengeResponse>()
                return@runCatching CloudAuthOutcome.NeedsEmail2fa(
                    mode = mode,
                    apiBaseUrl = resolvedBase,
                    challengeId = ch.challengeId,
                    emailMasked = ch.emailMasked,
                    message = ch.message,
                )
            }
            if (!response.status.isSuccess()) {
                val errMsg = runCatching { response.body<RemoteErrorResponse>().error }
                    .getOrDefault("Server returned HTTP ${response.status.value}")
                error(errMsg)
            }
            val payload = response.body<RemoteAuthResponse>()
            CloudAuthOutcome.Authenticated(payload.toConnectedAccount(mode, resolvedBase))
        } finally {
            client.close()
        }
    }.recoverCatching { ex ->
        throw IllegalStateException(friendlyNetworkErrorMessage(ex), ex)
    }

    private suspend fun postCredentials(
        client: HttpClient,
        endpoint: String,
        cleanEmail: String,
        password: String,
        isRegister: Boolean,
    ) = client.post(endpoint) {
        contentType(ContentType.Application.Json)
        if (isRegister) {
            setBody(RemoteRegisterBody(email = cleanEmail, password = password))
        } else {
            setBody(RemoteLoginBody(email = cleanEmail, password = password))
        }
    }

    suspend fun verifyEmail2fa(
        challenge: CloudAuthOutcome.NeedsEmail2fa,
        code: String,
    ): Result<ConnectedCloudAccount> = runCatching {
        val cleanCode = code.trim()
        require(cleanCode.length == 6 && cleanCode.all { it.isDigit() }) { "Enter the 6-digit verification code" }
        val client = createClient()
        try {
            val response = client.post("${challenge.apiBaseUrl}/v1/auth/verify-2fa") {
                contentType(ContentType.Application.Json)
                setBody(RemoteVerify2faBody(challengeId = challenge.challengeId, code = cleanCode))
            }
            if (!response.status.isSuccess()) {
                val errMsg = runCatching { response.body<RemoteErrorResponse>().error }
                    .getOrDefault("Verification failed (HTTP ${response.status.value})")
                error(errMsg)
            }
            response.body<RemoteAuthResponse>().toConnectedAccount(challenge.mode, challenge.apiBaseUrl)
        } finally {
            client.close()
        }
    }.recoverCatching { ex ->
        throw IllegalStateException(friendlyNetworkErrorMessage(ex), ex)
    }

    suspend fun refreshAccount(existing: ConnectedCloudAccount): SessionRefreshOutcome {
        val client = createClient()
        return try {
            val resp = client.get("${existing.apiBaseUrl}/v1/auth/me") {
                header(HttpHeaders.Authorization, "Bearer ${existing.accessToken}")
            }
            when {
                resp.status == HttpStatusCode.Unauthorized -> SessionRefreshOutcome.Unauthorized
                resp.status.isSuccess() -> {
                    val summary = resp.body<RemoteAccountSummaryDto>()
                    SessionRefreshOutcome.Updated(summary.mergeInto(existing))
                }
                else -> SessionRefreshOutcome.OfflineOrUnchanged
            }
        } catch (_: Throwable) {
            SessionRefreshOutcome.OfflineOrUnchanged
        } finally {
            client.close()
        }
    }

    suspend fun updateLogin2faPreference(
        existing: ConnectedCloudAccount,
        alwaysRequireLogin2fa: Boolean,
    ): Result<ConnectedCloudAccount> = runCatching {
        val client = createClient()
        try {
            val resp = client.patch("${existing.apiBaseUrl}/v1/auth/security") {
                header(HttpHeaders.Authorization, "Bearer ${existing.accessToken}")
                contentType(ContentType.Application.Json)
                setBody(RemoteUpdateSecurityBody(alwaysRequireLogin2fa = alwaysRequireLogin2fa))
            }
            if (!resp.status.isSuccess()) {
                val errMsg = runCatching { resp.body<RemoteErrorResponse>().error }
                    .getOrDefault("Failed to update 2FA preference (HTTP ${resp.status.value})")
                error(errMsg)
            }
            resp.body<RemoteAccountSummaryDto>().mergeInto(existing)
        } finally {
            client.close()
        }
    }.recoverCatching { ex ->
        throw IllegalStateException(friendlyNetworkErrorMessage(ex), ex)
    }

    suspend fun exportAccountData(existing: ConnectedCloudAccount): Result<String> = runCatching {
        val client = createClient()
        try {
            val resp = client.get("${existing.apiBaseUrl}/v1/auth/export") {
                header(HttpHeaders.Authorization, "Bearer ${existing.accessToken}")
            }
            if (!resp.status.isSuccess()) {
                val errMsg = runCatching { resp.body<RemoteErrorResponse>().error }
                    .getOrDefault("Failed to export account data (HTTP ${resp.status.value})")
                error(errMsg)
            }
            resp.bodyAsText()
        } finally {
            client.close()
        }
    }.recoverCatching { ex ->
        throw IllegalStateException(friendlyNetworkErrorMessage(ex), ex)
    }

    suspend fun deleteAccount(existing: ConnectedCloudAccount): Result<Unit> = runCatching {
        val client = createClient()
        try {
            val resp = client.delete("${existing.apiBaseUrl}/v1/auth/account") {
                header(HttpHeaders.Authorization, "Bearer ${existing.accessToken}")
            }
            if (!resp.status.isSuccess()) {
                val errMsg = runCatching { resp.body<RemoteErrorResponse>().error }
                    .getOrDefault("Failed to delete account (HTTP ${resp.status.value})")
                error(errMsg)
            }
            Unit
        } finally {
            client.close()
        }
    }.recoverCatching { ex ->
        throw IllegalStateException(friendlyNetworkErrorMessage(ex), ex)
    }

    private fun RemoteAuthResponse.toConnectedAccount(mode: BackendMode, baseUrl: String) =
        ConnectedCloudAccount(
            backendMode = mode,
            apiBaseUrl = baseUrl,
            email = email,
            tenantId = tenantId,
            accessToken = accessToken,
            planTier = planTier,
            limits = limits,
            storageUsedBytes = storageUsedBytes,
            emailVerified = emailVerified,
            alwaysRequireLogin2fa = alwaysRequireLogin2fa,
        )

    private fun RemoteAccountSummaryDto.mergeInto(existing: ConnectedCloudAccount) =
        existing.copy(
            email = email,
            planTier = planTier,
            limits = effectiveLimits,
            storageUsedBytes = storageUsedBytes,
            emailVerified = emailVerified,
            alwaysRequireLogin2fa = alwaysRequireLogin2fa,
        )
}

@Composable
internal fun AccountSummarySettingsCard(
    connectedAccount: ConnectedCloudAccount?,
    onOpenAuthDialog: () -> Unit,
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
) {
    if (connectedAccount == null) {
        MintaraCard {
            MintaraStatusBadge(label = "Offline • Local-Only", tone = StatusTone.NEUTRAL)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Mintara Cloud Account",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            )
            Spacer(modifier = Modifier.height(12.dp))
            MintaraExpressiveCtaButton(
                label = "Sign In or Create Account",
                icon = Icons.AutoMirrored.Outlined.Login,
                onClick = onOpenAuthDialog,
            )
        }
    } else {
        ConnectedAccountSettingsContent(
            connectedAccount = connectedAccount,
            onAccountChange = onAccountChange,
        )
    }
}

@Suppress("LongMethod")
@Composable
private fun ConnectedAccountSettingsContent(
    connectedAccount: ConnectedCloudAccount,
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isUpdating2fa by remember { mutableStateOf(false) }
    var secError by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val storageProgress = (
        connectedAccount.storageUsedBytes.toFloat() /
            connectedAccount.limits.maxStorageBytes.coerceAtLeast(1L).toFloat()
        ).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MintaraCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MintaraStatusBadge(
                    label = connectedAccount.limits.tierName,
                    tone = if (connectedAccount.isProOrSelfHosted) StatusTone.POSITIVE else StatusTone.WARNING,
                )
                if (!connectedAccount.isProOrSelfHosted) {
                    MintaraProCrownPill(onClick = { AuthSessionUiMemory.openProUpgrade() }, label = "UPGRADE")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = connectedAccount.email,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MintaraWavyLinearIndicator(progress = storageProgress)
            secError?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MintaraUniformPillButton(
                    label = "Visual Usage",
                    filled = true,
                    modifier = Modifier.weight(1f),
                    onClick = { AuthSessionUiMemory.openUsageScreen() },
                )
                MintaraUniformPillButton(
                    label = "Sign Out",
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    modifier = Modifier.weight(1f),
                    onClick = { onAccountChange(null) },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MintaraUniformPillButton(
                    label = "Edit Account",
                    icon = Icons.Outlined.Edit,
                    modifier = Modifier.weight(1f),
                    onClick = { showEditDialog = true },
                )
                MintaraUniformPillButton(
                    label = "Delete Account",
                    icon = Icons.Outlined.DeleteOutline,
                    modifier = Modifier.weight(1f),
                    onClick = { showDeleteDialog = true },
                )
            }
        }
        if (showEditDialog) {
            EditConnectedAccountDialog(
                connectedAccount = connectedAccount,
                onDismiss = { showEditDialog = false },
                onAccountChange = onAccountChange,
            )
        }
        if (showDeleteDialog) {
            DeleteConnectedAccountDialog(
                connectedAccount = connectedAccount,
                onDismiss = { showDeleteDialog = false },
                onDeleted = {
                    showDeleteDialog = false
                    onAccountChange(null)
                },
            )
        }
        MintaraGroupedCardRow(
            icon = Icons.Outlined.Lock,
            title = "2FA on every login",
            subtitle = if (connectedAccount.alwaysRequireLogin2fa) "Enabled" else "Off • Verified",
            position = GroupPosition.SINGLE,
            trailing = {
                Switch(
                    enabled = !isUpdating2fa,
                    checked = connectedAccount.alwaysRequireLogin2fa,
                    onCheckedChange = { target ->
                        isUpdating2fa = true
                        secError = null
                        scope.launch {
                            CloudAuthClient.updateLogin2faPreference(connectedAccount, target)
                                .onSuccess { onAccountChange(it) }
                                .onFailure { secError = it.message }
                            isUpdating2fa = false
                        }
                    },
                )
            },
        )
    }
}

@Composable
internal fun CloudAccountAuthDialog(
    connectedAccount: ConnectedCloudAccount?,
    onDismiss: () -> Unit,
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
) {
    if (AuthSessionUiMemory.email.isBlank() && connectedAccount != null) {
        AuthSessionUiMemory.email = connectedAccount.email
    }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        // Prevent split-screen drag / outside tap from accidentally closing login or 2FA entry!
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = {
            Text(
                when {
                    connectedAccount != null -> "Connected Account"
                    AuthSessionUiMemory.pending2fa != null -> "Email Verification"
                    else -> "Mintara Account"
                },
            )
        },
        text = {
            CloudAccountAuthDialogBody(connectedAccount = connectedAccount, onAccountChange = onAccountChange)
        },
        confirmButton = {
            AuthDialogConfirmButton(
                connectedAccount = connectedAccount,
                pending2fa = AuthSessionUiMemory.pending2fa,
                isRegister = AuthSessionUiMemory.authAction == 1,
                isLoading = isLoading,
                onClose = onDismiss,
                onSignOut = {
                    AuthSessionUiMemory.clearTransientAuthDraft()
                    onAccountChange(null)
                    onDismiss()
                },
                onSubmit = {
                    isLoading = true
                    AuthSessionUiMemory.errorMsg = null
                    scope.launch {
                        submitCurrentAuthMemory(onAccountChange, onDismiss)
                        isLoading = false
                    }
                },
            )
        },
    )
}

@Composable
private fun CloudAccountAuthDialogBody(
    connectedAccount: ConnectedCloudAccount?,
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            connectedAccount != null -> ConnectedAccountDetailsBody(
                account = connectedAccount,
                onAccountUpdated = { onAccountChange(it) },
            )
            AuthSessionUiMemory.pending2fa != null -> Email2faStepBody(
                challenge = AuthSessionUiMemory.pending2fa!!,
                otpCode = AuthSessionUiMemory.otpCode,
                errorMsg = AuthSessionUiMemory.errorMsg,
                onOtpChange = { AuthSessionUiMemory.otpCode = it.filter(Char::isDigit).take(6) },
                onBack = {
                    AuthSessionUiMemory.pending2fa = null
                    AuthSessionUiMemory.otpCode = ""
                    AuthSessionUiMemory.errorMsg = null
                },
            )
            else -> AccountCredentialsForm(
                formState = AuthFormState(
                    serverOption = AuthSessionUiMemory.serverOption,
                    authAction = AuthSessionUiMemory.authAction,
                    customUrl = AuthSessionUiMemory.customUrl,
                    email = AuthSessionUiMemory.email,
                    password = AuthSessionUiMemory.password,
                    errorMsg = AuthSessionUiMemory.errorMsg,
                ),
                onServerChange = { AuthSessionUiMemory.serverOption = it },
                onActionChange = { AuthSessionUiMemory.authAction = it },
                onCustomUrlChange = { AuthSessionUiMemory.customUrl = it },
                onEmailChange = { AuthSessionUiMemory.email = it },
                onPasswordChange = { AuthSessionUiMemory.password = it },
            )
        }
    }
}

private suspend fun submitCurrentAuthMemory(
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
    onDismiss: () -> Unit,
) {
    submitAuthStep(
        pending2fa = AuthSessionUiMemory.pending2fa,
        otpCode = AuthSessionUiMemory.otpCode,
        form = AuthFormState(
            serverOption = AuthSessionUiMemory.serverOption,
            authAction = AuthSessionUiMemory.authAction,
            customUrl = AuthSessionUiMemory.customUrl,
            email = AuthSessionUiMemory.email,
            password = AuthSessionUiMemory.password,
            errorMsg = null,
        ),
        onChallenge = {
            AuthSessionUiMemory.pending2fa = it
            AuthSessionUiMemory.otpCode = ""
        },
        onSuccess = { acc ->
            AuthSessionUiMemory.clearTransientAuthDraft()
            onAccountChange(acc)
            onDismiss()
        },
        onError = { AuthSessionUiMemory.errorMsg = it },
    )
}

private suspend fun submitAuthStep(
    pending2fa: CloudAuthOutcome.NeedsEmail2fa?,
    otpCode: String,
    form: AuthFormState,
    onChallenge: (CloudAuthOutcome.NeedsEmail2fa) -> Unit,
    onSuccess: (ConnectedCloudAccount) -> Unit,
    onError: (String) -> Unit,
) {
    if (pending2fa != null) {
        CloudAuthClient.verifyEmail2fa(pending2fa, otpCode)
            .onSuccess(onSuccess)
            .onFailure { onError(it.message ?: "Invalid 2FA code") }
        return
    }
    val mode = if (form.serverOption == 0) BackendMode.MINTARA_CLOUD else BackendMode.SELF_HOSTED
    val url = if (form.serverOption == 0) DEFAULT_MINTARA_CLOUD_API_URL else form.customUrl
    CloudAuthClient.authenticate(mode, url, form.email, form.password, form.authAction == 1)
        .onSuccess { outcome ->
            when (outcome) {
                is CloudAuthOutcome.Authenticated -> onSuccess(outcome.account)
                is CloudAuthOutcome.NeedsEmail2fa -> onChallenge(outcome)
            }
        }
        .onFailure { onError(it.message ?: "Could not reach backend server") }
}

@Composable
private fun AuthDialogConfirmButton(
    connectedAccount: ConnectedCloudAccount?,
    pending2fa: CloudAuthOutcome.NeedsEmail2fa?,
    isRegister: Boolean,
    isLoading: Boolean,
    onClose: () -> Unit,
    onSignOut: () -> Unit,
    onSubmit: () -> Unit,
) {
    if (connectedAccount != null) {
        MintaraDialogActionRow(
            confirmLabel = "Sign Out",
            dismissLabel = "Close",
            onDismiss = onClose,
            onConfirm = onSignOut,
        )
    } else {
        val label = when {
            isLoading -> "Verifying…"
            pending2fa != null -> "Verify Code"
            isRegister -> "Create"
            else -> "Log In"
        }
        MintaraDialogActionRow(
            confirmLabel = label,
            dismissLabel = "Close",
            confirmEnabled = !isLoading,
            onDismiss = onClose,
            onConfirm = onSubmit,
        )
    }
}

@Composable
private fun Email2faStepBody(
    challenge: CloudAuthOutcome.NeedsEmail2fa,
    otpCode: String,
    errorMsg: String?,
    onOtpChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    Text(
        text = "We emailed a 6-digit verification code to ${challenge.emailMasked}. " +
            "You can safely switch apps or use split-screen to copy it—this popup will stay open.",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedTextField(
        value = otpCode,
        onValueChange = onOtpChange,
        label = { Text("6-Digit Code") },
        modifier = Modifier.fillMaxWidth(),
    )
    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    MintaraUniformPillButton(label = "Use Different Email", onClick = onBack)
}

private data class AuthFormState(
    val serverOption: Int,
    val authAction: Int,
    val customUrl: String,
    val email: String,
    val password: String,
    val errorMsg: String?,
)

@Composable
private fun AccountCredentialsForm(
    formState: AuthFormState,
    onServerChange: (Int) -> Unit,
    onActionChange: (Int) -> Unit,
    onCustomUrlChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
) {
    MintaraExpressiveSegmentedBar(
        options = listOf("Mintara Cloud", "Self-Hosted"),
        selectedIndex = formState.serverOption,
        onSelect = onServerChange,
    )
    MintaraExpressiveSegmentedBar(
        options = listOf("Log In", "Create Account"),
        selectedIndex = formState.authAction,
        onSelect = onActionChange,
    )
    if (formState.serverOption == 0) {
        Text(
            text = "Connects securely to Mintara Cloud over HTTPS.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    } else {
        OutlinedTextField(
            value = formState.customUrl,
            onValueChange = onCustomUrlChange,
            label = { Text("Self-Hosted HTTPS Domain or /api URL") },
            placeholder = { Text("https://cloud.example.com") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    OutlinedTextField(
        value = formState.email,
        onValueChange = onEmailChange,
        label = { Text("Email") },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = formState.password,
        onValueChange = onPasswordChange,
        label = { Text("Password (8+ chars)") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = AuthSessionUiMemory.syncPassphrase,
        onValueChange = { AuthSessionUiMemory.syncPassphrase = it },
        label = { Text("E2EE Sync Passphrase (8+ chars, never sent to server)") },
        supportingText = {
            Text("Separate from your login password. Required to encrypt/decrypt cloud backups — the server cannot recover it.")
        },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = { uriHandler.openUri("https://cloud-minitra.felixx.dev/account/recover") },
    ) {
        Text("Forgot password? Recover account")
    }
    formState.errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun ConnectedAccountDetailsBody(
    account: ConnectedCloudAccount,
    onAccountUpdated: (ConnectedCloudAccount) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val serverLabel = if (account.backendMode == BackendMode.MINTARA_CLOUD) {
        "Mintara Cloud"
    } else {
        account.apiBaseUrl
    }
    val storageProgress = (
        account.storageUsedBytes.toFloat() / account.limits.maxStorageBytes.coerceAtLeast(1L).toFloat()
        ).coerceIn(0f, 1f)
    MintaraGroupedCardRow(
        icon = Icons.Outlined.CloudDone,
        title = account.email,
        subtitle = "${account.limits.tierName} • $serverLabel",
        position = GroupPosition.SINGLE,
    )
    MintaraWavyLinearIndicator(progress = storageProgress)
    MintaraGroupedCardRow(
        icon = Icons.Outlined.Lock,
        title = "2FA on every login",
        subtitle = if (account.alwaysRequireLogin2fa) "Required on sign-in" else "Verified",
        position = GroupPosition.SINGLE,
        trailing = {
            Switch(
                enabled = !busy,
                checked = account.alwaysRequireLogin2fa,
                onCheckedChange = { target ->
                    busy = true
                    err = null
                    scope.launch {
                        CloudAuthClient.updateLogin2faPreference(account, target)
                            .onSuccess(onAccountUpdated)
                            .onFailure { err = it.message }
                        busy = false
                    }
                },
            )
        },
    )
    err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    MintaraUniformPillButton(
        label = "Open Visual Usage",
        filled = true,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            AuthSessionUiMemory.isAuthDialogOpen = false
            AuthSessionUiMemory.openUsageScreen()
        },
    )
}

@Composable
internal fun CloudSignInRequiredRow(
    featureTitle: String,
    featureSubtitle: String,
    onOpenAuthDialog: () -> Unit,
) {
    MintaraGroupedCardRow(
        icon = Icons.Outlined.CloudOff,
        title = featureTitle,
        subtitle = featureSubtitle,
        position = GroupPosition.SINGLE,
        trailing = {
            MintaraUniformPillButton(label = "Sign In", filled = true, onClick = onOpenAuthDialog)
        },
        onClick = onOpenAuthDialog,
    )
}

internal fun friendlyNetworkErrorMessage(ex: Throwable): String {
    val raw = ex.message.orEmpty()
    val unresolved = raw.contains("Unable to resolve host", ignoreCase = true) ||
        raw.contains("No address associated with hostname", ignoreCase = true)
    if (!unresolved) return raw.ifBlank { "Could not reach server" }
    val host = Regex("\"([^\"]+)\"").find(raw)?.groupValues?.getOrNull(1)
    val hostLabel = if (!host.isNullOrBlank()) "\"$host\"" else "server"
    return "Cannot resolve $hostLabel. Check domain spelling, internet connection, or enable Mintara's " +
        "Network permission in Android Settings → Apps → Mintara → Permissions."
}

@Suppress("DEPRECATION")
@Composable
private fun EditConnectedAccountDialog(
    connectedAccount: ConnectedCloudAccount,
    onDismiss: () -> Unit,
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Account") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Email: ${connectedAccount.email}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Plan: ${connectedAccount.limits.tierName} • Server: ${connectedAccount.backendMode.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var localPassphrase by remember { mutableStateOf(AuthSessionUiMemory.syncPassphrase) }
                OutlinedTextField(
                    value = localPassphrase,
                    onValueChange = {
                        localPassphrase = it
                        AuthSessionUiMemory.syncPassphrase = it
                    },
                    label = { Text("E2EE Sync Passphrase (8+ chars, local only)") },
                    supportingText = {
                        Text("Never sent to the server. Required for encrypted cloud backups.")
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                MintaraUniformPillButton(
                    label = if (connectedAccount.alwaysRequireLogin2fa) "2FA Every Login: ON" else "2FA Every Login: OFF",
                    filled = connectedAccount.alwaysRequireLogin2fa,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (busy) return@MintaraUniformPillButton
                        busy = true
                        statusMsg = null
                        scope.launch {
                            CloudAuthClient.updateLogin2faPreference(
                                connectedAccount,
                                !connectedAccount.alwaysRequireLogin2fa,
                            )
                                .onSuccess {
                                    onAccountChange(it)
                                    statusMsg = "Updated 2FA preference."
                                }
                                .onFailure { statusMsg = it.message }
                            busy = false
                        }
                    },
                )
                MintaraUniformPillButton(
                    label = "Export Account Data (JSON File)",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (busy) return@MintaraUniformPillButton
                        busy = true
                        statusMsg = null
                        scope.launch {
                            CloudAuthClient.exportAccountData(connectedAccount)
                                .onSuccess { jsonText ->
                                    val fname = "mintara-cloud-export-${app.mintara.core.time.MintaraClock.nowEpochMillis()}.json"
                                    val saved = MintaraFileExporter.exportJsonFile(fname, jsonText)
                                    clipboard.setText(AnnotatedString(jsonText))
                                    statusMsg = saved.fold(
                                        onSuccess = { path -> "Exported JSON saved to $path (also copied)." },
                                        onFailure = { "Copied to clipboard (file save unavailable: ${it.message})." },
                                    )
                                }
                                .onFailure { statusMsg = it.message }
                            busy = false
                        }
                    },
                )
                MintaraUniformPillButton(
                    label = "Switch Account / Server",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onDismiss()
                        AuthSessionUiMemory.isAuthDialogOpen = true
                    },
                )
                statusMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun DeleteConnectedAccountDialog(
    connectedAccount: ConnectedCloudAccount,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text("Delete Cloud Account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "This permanently deletes ${connectedAccount.email} and all server-side request links, " +
                        "commission submissions, and chat history. Local offline ledger data on this device stays intact.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Need to delete without the app? Use your Mintara Cloud host account deletion page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !deleting,
                onClick = {
                    deleting = true
                    errorMsg = null
                    scope.launch {
                        CloudAuthClient.deleteAccount(connectedAccount)
                            .onSuccess { onDeleted() }
                            .onFailure {
                                errorMsg = it.message
                                deleting = false
                            }
                    }
                },
            ) {
                Text(if (deleting) "Deleting…" else "Delete Forever")
            }
        },
        dismissButton = {
            TextButton(enabled = !deleting, onClick = onDismiss) { Text("Cancel") }
        },
    )
}
