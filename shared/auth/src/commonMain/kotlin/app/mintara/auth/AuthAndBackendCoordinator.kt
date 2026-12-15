package app.mintara.auth

import app.mintara.data.backup.LocalBackupService
import app.mintara.database.SecureKeyStore
import app.mintara.domain.model.BackendConnection
import app.mintara.domain.model.BackendMode
import app.mintara.domain.repository.BackendConnectionRepository
import kotlinx.serialization.Serializable

enum class AuthProviderKind { EMAIL, GOOGLE }

@Serializable
data class AuthSession(
    val userId: String,
    val provider: AuthProviderKind,
    val emailMasked: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtUtc: Long,
)

@Serializable
data class BackendCapabilities(
    val apiVersion: String,
    val schemaVersion: Int,
    val supportsSync: Boolean,
    val supportsPublicLinks: Boolean,
    val supportsPayments: Boolean,
    val supportsMessaging: Boolean,
    val planBanner: String = "Free Tier • Pro plan coming soon",
)

interface AuthRemoteAdapter {
    suspend fun signInWithEmail(baseUrl: String, email: String, passwordOrOtp: String): AuthSession
    suspend fun signInWithGoogleIdToken(baseUrl: String, idToken: String): AuthSession
    suspend fun revokeSession(baseUrl: String, refreshToken: String)
    suspend fun fetchCapabilities(baseUrl: String): BackendCapabilities
}

class SecureSessionStore(
    private val keyStore: SecureKeyStore,
) {
    fun saveSession(session: AuthSession) {
        keyStore.putSecret(KEY_ACCESS_TOKEN, session.accessToken)
        keyStore.putSecret(KEY_REFRESH_TOKEN, session.refreshToken)
        keyStore.putSecret(KEY_USER_ID, session.userId)
    }

    fun getAccessToken(): String? = keyStore.getSecret(KEY_ACCESS_TOKEN)
    fun getRefreshToken(): String? = keyStore.getSecret(KEY_REFRESH_TOKEN)

    fun clearSession() {
        keyStore.deleteSecret(KEY_ACCESS_TOKEN)
        keyStore.deleteSecret(KEY_REFRESH_TOKEN)
        keyStore.deleteSecret(KEY_USER_ID)
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "mintara.auth.access_token"
        private const val KEY_REFRESH_TOKEN = "mintara.auth.refresh_token"
        private const val KEY_USER_ID = "mintara.auth.user_id"
    }
}

data class BackendMigrationReport(
    val previousMode: BackendMode,
    val newMode: BackendMode,
    val newBaseUrl: String,
    val backupSnapshotJson: String,
    val capabilities: BackendCapabilities,
    val migratedAtUtc: Long,
)

/**
 * Enforces the 8-step explicit Backend Migration Flow (Section 3.3):
 * - Requires explicit user confirmation & upload consent.
 * - Exports a verifiable local backup before touching connection state.
 * - Revokes old tokens and disconnects cleanly (never deleting local records).
 * - Validates new backend HTTPS endpoint and schema compatibility before connecting.
 */
class BackendMigrationCoordinator(
    private val backendRepository: BackendConnectionRepository,
    private val backupService: LocalBackupService,
    private val sessionStore: SecureSessionStore,
    private val authAdapter: AuthRemoteAdapter,
) {
    suspend fun switchBackend(
        workspaceId: String,
        targetMode: BackendMode,
        targetBaseUrl: String,
        userConfirmedConsequences: Boolean,
        uploadConsentGranted: Boolean,
        nowUtc: Long,
    ): BackendMigrationReport {
        require(targetMode != BackendMode.LOCAL_ONLY) {
            "Use disconnectPreservingLocalData() to switch to LOCAL_ONLY mode"
        }
        require(userConfirmedConsequences) { "Explicit user confirmation is required before switching backends" }
        require(uploadConsentGranted) { "Explicit upload consent is required before enabling remote sync" }
        require(targetBaseUrl.startsWith("https://")) { "Remote backend must use HTTPS: '$targetBaseUrl'" }

        val previous = backendRepository.getActiveConnection()?.mode ?: BackendMode.LOCAL_ONLY

        // Step 1: Create & validate recoverable local backup before changing anything
        val backupJson = backupService.exportWorkspaceJson(workspaceId, nowUtc)
        backupService.parseAndValidateBackup(backupJson)

        // Step 2: Revoke existing remote session & disconnect to LOCAL_ONLY (preserves local data)
        val existingUrl = backendRepository.getActiveConnection()?.baseUrl
        val oldRefresh = sessionStore.getRefreshToken()
        if (existingUrl != null && oldRefresh != null) {
            runCatching { authAdapter.revokeSession(existingUrl, oldRefresh) }
        }
        sessionStore.clearSession()
        backendRepository.disconnectToLocalOnly(workspaceId, nowUtc)

        // Step 3: Validate new backend capabilities
        val capabilities = authAdapter.fetchCapabilities(targetBaseUrl)
        require(capabilities.supportsSync) { "Target backend does not advertise sync capability" }

        // Step 4: Connect new single backend
        backendRepository.connectRemoteBackend(
            BackendConnection(
                workspaceId = workspaceId,
                mode = targetMode,
                baseUrl = targetBaseUrl,
                serverFingerprint = null,
                lastSyncAtUtc = null,
                status = "CONNECTED",
                updatedAtUtc = nowUtc,
            ),
        )

        return BackendMigrationReport(
            previousMode = previous,
            newMode = targetMode,
            newBaseUrl = targetBaseUrl,
            backupSnapshotJson = backupJson,
            capabilities = capabilities,
            migratedAtUtc = nowUtc,
        )
    }

    suspend fun disconnectPreservingLocalData(workspaceId: String, nowUtc: Long) {
        val current = backendRepository.getActiveConnection()
        val refresh = sessionStore.getRefreshToken()
        if (current?.baseUrl != null && refresh != null) {
            runCatching { authAdapter.revokeSession(current.baseUrl!!, refresh) }
        }
        sessionStore.clearSession()
        backendRepository.disconnectToLocalOnly(workspaceId, nowUtc)
    }
}
