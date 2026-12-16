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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.domain.model.BackendMode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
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
) {
    val isProOrSelfHosted: Boolean
        get() = planTier != "FREE" || backendMode == BackendMode.SELF_HOSTED
}

@Serializable
private data class RemoteRegisterBody(val email: String, val password: String, val region: String = "EU")

@Serializable
private data class RemoteLoginBody(val email: String, val password: String)

@Serializable
private data class RemoteAuthResponse(
    val accessToken: String,
    val tenantId: String,
    val email: String,
    val planTier: String = "FREE",
    val limits: AppQuotaLimits = AppQuotaLimits(),
    val storageUsedBytes: Long = 0L,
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
        )
}

@Composable
internal fun AccountSummarySettingsCard(
    connectedAccount: ConnectedCloudAccount?,
    onOpenAuthDialog: () -> Unit,
    onSignOut: () -> Unit,
) {
    if (connectedAccount == null) {
        MintaraCard {
            MintaraStatusBadge(label = "Offline • Local-Only", tone = StatusTone.NEUTRAL)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Mintara Cloud or Self-Hosted Account",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "All finance, 3D print, trade, and owed tools work offline. Sign in or create a Mintara Cloud " +
                    "or Self-Hosted account to unlock cloud sync, request links, and Pro features.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onOpenAuthDialog, modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Icon(Icons.Outlined.Login, contentDescription = null)
                Text("  Sign In or Create Account")
            }
        }
    } else {
        MintaraCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MintaraStatusBadge(
                    label = if (connectedAccount.isProOrSelfHosted) {
                        "Connected • ${connectedAccount.limits.tierName}"
                    } else {
                        "Connected • Free Plan"
                    },
                    tone = StatusTone.POSITIVE,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = connectedAccount.email,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            val backendLabel = if (connectedAccount.backendMode == BackendMode.MINTARA_CLOUD) {
                "Mintara Cloud"
            } else {
                connectedAccount.apiBaseUrl
            }
            Text(
                text = "$backendLabel\n" +
                    "Limits: ${connectedAccount.limits.maxRequestLinks} links • " +
                    "${connectedAccount.limits.maxCommissionsPerLink}/link • " +
                    "${connectedAccount.limits.maxMessageChars}ch/msg • " +
                    "${connectedAccount.limits.maxStorageMb} MB",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Icon(Icons.Outlined.Logout, contentDescription = null)
                Text("  Sign Out (Keep All Local Data)")
            }
        }
    }
}

@Composable
internal fun CloudAccountAuthDialog(
    connectedAccount: ConnectedCloudAccount?,
    onDismiss: () -> Unit,
    onAuthenticated: (ConnectedCloudAccount) -> Unit,
    onSignOut: () -> Unit,
) {
    var serverOption by remember { mutableStateOf(0) } // 0 = Mintara Cloud, 1 = Self-Hosted
    var authAction by remember { mutableStateOf(0) } // 0 = Sign In, 1 = Create Account
    var customUrl by remember { mutableStateOf("https://") }
    var email by remember { mutableStateOf(connectedAccount?.email ?: "") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pending2fa by remember { mutableStateOf<CloudAuthOutcome.NeedsEmail2fa?>(null) }
    var otpCode by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    connectedAccount != null -> "Connected Account"
                    pending2fa != null -> "Email 2FA Verification"
                    else -> "Mintara Account"
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    connectedAccount != null -> ConnectedAccountDetailsBody(connectedAccount)
                    pending2fa != null -> Email2faStepBody(
                        challenge = pending2fa!!,
                        otpCode = otpCode,
                        errorMsg = errorMsg,
                        onOtpChange = { otpCode = it.filter(Char::isDigit).take(6) },
                        onBack = { pending2fa = null; otpCode = ""; errorMsg = null },
                    )
                    else -> AccountCredentialsForm(
                        formState = AuthFormState(serverOption, authAction, customUrl, email, password, errorMsg),
                        onServerChange = { serverOption = it },
                        onActionChange = { authAction = it },
                        onCustomUrlChange = { customUrl = it },
                        onEmailChange = { email = it },
                        onPasswordChange = { password = it },
                    )
                }
            }
        },
        confirmButton = {
            AuthDialogConfirmButton(
                connectedAccount = connectedAccount,
                pending2fa = pending2fa,
                isRegister = authAction == 1,
                isLoading = isLoading,
                onSignOut = { onSignOut(); onDismiss() },
                onSubmit = {
                    isLoading = true
                    errorMsg = null
                    scope.launch {
                        submitAuthStep(
                            pending2fa = pending2fa,
                            otpCode = otpCode,
                            form = AuthFormState(serverOption, authAction, customUrl, email, password, null),
                            onChallenge = { pending2fa = it; otpCode = "" },
                            onSuccess = { onAuthenticated(it); onDismiss() },
                            onError = { errorMsg = it },
                        )
                        isLoading = false
                    }
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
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
    onSignOut: () -> Unit,
    onSubmit: () -> Unit,
) {
    if (connectedAccount != null) {
        TextButton(onClick = onSignOut) { Text("Sign Out") }
    } else {
        TextButton(enabled = !isLoading, onClick = onSubmit) {
            Text(
                when {
                    isLoading -> "Verifying…"
                    pending2fa != null -> "Verify 6-Digit Code"
                    isRegister -> "Create Account"
                    else -> "Log In"
                },
            )
        }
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
        text = "We emailed a 6-digit verification code to ${challenge.emailMasked}.",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedTextField(
        value = otpCode,
        onValueChange = onOtpChange,
        label = { Text("6-Digit Code") },
        modifier = Modifier.fillMaxWidth(),
    )
    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    TextButton(onClick = onBack) { Text("Use a different email") }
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
    PlanComparisonNote()
    formState.errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun ConnectedAccountDetailsBody(account: ConnectedCloudAccount) {
    val serverLabel = if (account.backendMode == BackendMode.MINTARA_CLOUD) {
        "Mintara Cloud"
    } else {
        account.apiBaseUrl
    }
    MintaraGroupedCardRow(
        icon = Icons.Outlined.CloudDone,
        title = account.email,
        subtitle = "${account.limits.tierName} • $serverLabel",
        position = GroupPosition.SINGLE,
    )
    Text(
        text = "• Request links: max ${account.limits.maxRequestLinks}\n" +
            "• Commissions per link: max ${account.limits.maxCommissionsPerLink}\n" +
            "• Message length: max ${account.limits.maxMessageChars} chars\n" +
            "• AI Trade Estimation: ${if (account.limits.aiTradeEstimationEnabled) "Enabled" else "Pro / Self-Hosted only"}\n" +
            "• Commission Images: ${if (account.limits.commissionImagesEnabled) "Enabled" else "Pro / Self-Hosted only"}\n" +
            "• Storage limit: ${account.limits.maxStorageMb} MB",
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun PlanComparisonNote() {
    Text(
        text = "Free Plan: 5 request links, 10 commissions/link, 200 chars/msg, 25 MB storage.\n" +
            "Pro (Monthly/Yearly) & Self-Hosted: 50 links, 200/link, 500 chars/msg, AI trade price estimation, " +
            "commission images & 500 MB+ storage.",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            OutlinedButton(onClick = onOpenAuthDialog) { Text("Sign In") }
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
