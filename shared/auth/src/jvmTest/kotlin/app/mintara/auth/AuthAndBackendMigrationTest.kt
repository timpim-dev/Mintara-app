package app.mintara.auth

import app.mintara.data.backup.LocalBackupService
import app.mintara.data.repository.SqlDelightBackendConnectionRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.InMemorySecureKeyStore
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.model.BackendMode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthAndBackendMigrationTest {

    @Test
    fun enforcesExplicitMigrationBackupRevocationAndPreservesLocalData() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val backendRepo = SqlDelightBackendConnectionRepository(db)
        val backupService = LocalBackupService(db)
        val sessionStore = SecureSessionStore(InMemorySecureKeyStore())

        var revokedCount = 0
        val fakeRemote = object : AuthRemoteAdapter {
            override suspend fun signInWithEmail(baseUrl: String, email: String, passwordOrOtp: String) =
                AuthSession("u1", AuthProviderKind.EMAIL, "u***@example.com", "acc-1", "ref-1", 99_999L)

            override suspend fun signInWithGoogleIdToken(baseUrl: String, idToken: String) =
                AuthSession("u1", AuthProviderKind.GOOGLE, "g***@example.com", "acc-g", "ref-g", 99_999L)

            override suspend fun revokeSession(baseUrl: String, refreshToken: String) {
                revokedCount++
            }

            override suspend fun fetchCapabilities(baseUrl: String) = BackendCapabilities(
                apiVersion = "v1",
                schemaVersion = 7,
                supportsSync = true,
                supportsPublicLinks = true,
                supportsPayments = false,
                supportsMessaging = false,
            )
        }

        val coordinator = BackendMigrationCoordinator(backendRepo, backupService, sessionStore, fakeRemote)

        // Rejects migration without explicit confirmation
        assertFailsWith<IllegalArgumentException> {
            coordinator.switchBackend(
                workspaceId = ws.id,
                targetMode = BackendMode.MINTARA_CLOUD,
                targetBaseUrl = "https://cloud.mintara.app",
                userConfirmedConsequences = false,
                uploadConsentGranted = true,
                nowUtc = 2000L,
            )
        }

        // Connect Mintara Cloud cleanly
        val cloudReport = coordinator.switchBackend(
            workspaceId = ws.id,
            targetMode = BackendMode.MINTARA_CLOUD,
            targetBaseUrl = "https://cloud.mintara.app",
            userConfirmedConsequences = true,
            uploadConsentGranted = true,
            nowUtc = 2000L,
        )
        assertEquals(BackendMode.MINTARA_CLOUD, cloudReport.newMode)
        assertTrue(cloudReport.backupSnapshotJson.contains(ws.id))

        // Sign in with Email & Google adapters and store in SecureKeyStore
        val session = fakeRemote.signInWithEmail("https://cloud.mintara.app", "user@example.com", "strong-pass")
        sessionStore.saveSession(session)
        assertEquals("acc-1", sessionStore.getAccessToken())

        // Migrate from Mintara Cloud to Self-Hosted -> revokes old session, backs up, switches cleanly
        val selfReport = coordinator.switchBackend(
            workspaceId = ws.id,
            targetMode = BackendMode.SELF_HOSTED,
            targetBaseUrl = "https://mintara.myhome.example",
            userConfirmedConsequences = true,
            uploadConsentGranted = true,
            nowUtc = 3000L,
        )
        assertEquals(1, revokedCount)
        assertNull(sessionStore.getAccessToken())
        assertEquals(BackendMode.SELF_HOSTED, selfReport.newMode)
        assertEquals(BackendMode.SELF_HOSTED, backendRepo.getActiveConnection()?.mode)

        // Disconnect returns to LOCAL_ONLY and preserves local workspace/categories
        coordinator.disconnectPreservingLocalData(ws.id, nowUtc = 4000L)
        assertEquals(BackendMode.LOCAL_ONLY, backendRepo.getActiveConnection()?.mode)
        assertTrue(db.mintaraQueries.selectCategories(ws.id).executeAsList().isNotEmpty())
    }
}
