package app.mintara

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.mintara.core.time.MintaraClock
import app.mintara.database.MintaraDatabase
import app.mintara.database.SecureKeyStore
import app.mintara.domain.model.BackendMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class StoredCloudProfileDto(
    val backendMode: String,
    val apiBaseUrl: String,
    val email: String,
    val tenantId: String,
    val planTier: String = "FREE",
    val limits: AppQuotaLimits = AppQuotaLimits(),
    val storageUsedBytes: Long = 0L,
    val emailVerified: Boolean = true,
    val alwaysRequireLogin2fa: Boolean = false,
    val fallbackTokenIfNoKeystore: String? = null,
)

class LocalCloudSessionStore(
    private val database: MintaraDatabase,
    private val keyStore: SecureKeyStore?,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadImmediate(): ConnectedCloudAccount? = runCatching {
        val row = database.mintaraQueries.selectBackendConnection().executeAsOneOrNull() ?: return null
        if (row.mode == BackendMode.LOCAL_ONLY.name) return null
        val rawProfile = row.capabilities_json ?: return null
        val dto = json.decodeFromString<StoredCloudProfileDto>(rawProfile)
        val token = keyStore?.getSecret(TOKEN_ALIAS) ?: dto.fallbackTokenIfNoKeystore
        if (token.isNullOrBlank()) return null
        ConnectedCloudAccount(
            backendMode = runCatching { BackendMode.valueOf(dto.backendMode) }.getOrDefault(BackendMode.MINTARA_CLOUD),
            apiBaseUrl = dto.apiBaseUrl,
            email = dto.email,
            tenantId = dto.tenantId,
            accessToken = token,
            planTier = dto.planTier,
            limits = dto.limits,
            storageUsedBytes = dto.storageUsedBytes,
            emailVerified = dto.emailVerified,
            alwaysRequireLogin2fa = dto.alwaysRequireLogin2fa,
        ).also { AuthSessionUiMemory.cachedAccount = it }
    }.getOrNull()

    suspend fun save(workspaceId: String, account: ConnectedCloudAccount) {
        AuthSessionUiMemory.cachedAccount = account
        withContext(Dispatchers.Default) {
            val storedInKeyStore = runCatching {
                keyStore?.putSecret(TOKEN_ALIAS, account.accessToken)
                AuthSessionUiMemory.pendingBackupKeyB64?.let { keyStore?.putSecret("mintara.cloud.e2ee_backup_key", it) }
                AuthSessionUiMemory.syncPassphrase.takeIf { it.length >= 8 }?.let {
                    keyStore?.putSecret(CloudEncryptedBackupClient.SYNC_PASSPHRASE_ALIAS, it)
                }
                keyStore != null
            }.getOrDefault(false)
            val dto = StoredCloudProfileDto(
                backendMode = account.backendMode.name,
                apiBaseUrl = account.apiBaseUrl,
                email = account.email,
                tenantId = account.tenantId,
                planTier = account.planTier,
                limits = account.limits,
                storageUsedBytes = account.storageUsedBytes,
                emailVerified = account.emailVerified,
                alwaysRequireLogin2fa = account.alwaysRequireLogin2fa,
                fallbackTokenIfNoKeystore = if (storedInKeyStore) null else account.accessToken,
            )
            database.mintaraQueries.upsertBackendConnection(
                workspace_id = workspaceId,
                mode = account.backendMode.name,
                base_url = account.apiBaseUrl,
                server_fingerprint = null,
                capabilities_json = json.encodeToString(dto),
                last_sync_at_utc = MintaraClock.nowEpochMillis(),
                status = "CONNECTED",
                updated_at_utc = MintaraClock.nowEpochMillis(),
            )
        }
    }

    suspend fun clear(workspaceId: String) {
        AuthSessionUiMemory.cachedAccount = null
        AuthSessionUiMemory.pendingBackupKeyB64 = null
        AuthSessionUiMemory.syncPassphrase = ""
        AuthSessionUiMemory.password = ""
        withContext(Dispatchers.Default) {
            runCatching { keyStore?.deleteSecret(TOKEN_ALIAS) }
            runCatching { keyStore?.deleteSecret("mintara.cloud.e2ee_backup_key") }
            runCatching { keyStore?.deleteSecret(CloudEncryptedBackupClient.SYNC_PASSPHRASE_ALIAS) }
            database.mintaraQueries.upsertBackendConnection(
                workspace_id = workspaceId,
                mode = BackendMode.LOCAL_ONLY.name,
                base_url = null,
                server_fingerprint = null,
                capabilities_json = null,
                last_sync_at_utc = null,
                status = "IDLE",
                updated_at_utc = MintaraClock.nowEpochMillis(),
            )
        }
    }

    companion object {
        private const val TOKEN_ALIAS = "mintara.cloud.access_token"
    }
}

/**
 * Survives split-screen resizes, app switches (e.g. checking email/authenticator for 2FA),
 * and Activity configuration changes so in-progress login / 2FA modals never close or lose input.
 */
internal object AuthSessionUiMemory {
    var cachedAccount by mutableStateOf<ConnectedCloudAccount?>(null)
    var appLanguage by mutableStateOf(AppLanguage.AUTO)
    var crashReportsEnabled by mutableStateOf(false)
    var userContinent by mutableStateOf(MintaraContinent.UNSPECIFIED)
    var onboardingCompleted by mutableStateOf(false)
    var isAuthDialogOpen by mutableStateOf(false)
    var isProSheetOpen by mutableStateOf(false)
    var proSheetInitialTab by mutableStateOf(0) // 0 = Upgrade & Plans, 1 = Visual Usage
    var currentDestination by mutableStateOf(MintaraDestination.HOME)

    var serverOption by mutableStateOf(0)
    var authAction by mutableStateOf(0)
    var customUrl by mutableStateOf("https://")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var pending2fa by mutableStateOf<CloudAuthOutcome.NeedsEmail2fa?>(null)
    var pendingBackupKeyB64 by mutableStateOf<String?>(null)
    var syncPassphrase by mutableStateOf("")
    var otpCode by mutableStateOf("")
    var errorMsg by mutableStateOf<String?>(null)

    fun openProUpgrade() {
        proSheetInitialTab = 0
        isProSheetOpen = true
    }

    fun openUsageScreen() {
        proSheetInitialTab = 1
        isProSheetOpen = true
    }

    fun clearTransientAuthDraft() {
        password = ""
        pending2fa = null
        otpCode = ""
        errorMsg = null
    }
}
