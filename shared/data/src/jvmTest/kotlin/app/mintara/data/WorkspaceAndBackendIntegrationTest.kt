package app.mintara.data

import app.mintara.data.backup.LocalBackupService
import app.mintara.data.repository.SqlDelightBackendConnectionRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.model.BackendConnection
import app.mintara.domain.model.BackendMode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WorkspaceAndBackendIntegrationTest {

    @Test
    fun firstLaunchCreatesLocalWorkspaceDefaultCategoriesAndLocalOnlyMode() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val wsRepo = SqlDelightWorkspaceRepository(db)
        val backendRepo = SqlDelightBackendConnectionRepository(db)

        val ws = wsRepo.getOrCreateDefaultWorkspace(nowUtc = 1_700_000_000_000L)
        assertEquals("USD", ws.defaultCurrency.code)

        val connection = backendRepo.getActiveConnection()
        assertNotNull(connection)
        assertEquals(BackendMode.LOCAL_ONLY, connection.mode)

        val categories = db.mintaraQueries.selectCategories(ws.id).executeAsList()
        assertTrue(categories.size >= 8, "Expected built-in categories to be seeded")
    }

    @Test
    fun blocksConnectingSecondRemoteBackendWithoutExplicitDisconnect() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val wsRepo = SqlDelightWorkspaceRepository(db)
        val backendRepo = SqlDelightBackendConnectionRepository(db)
        val ws = wsRepo.getOrCreateDefaultWorkspace(nowUtc = 1000L)

        backendRepo.connectRemoteBackend(
            BackendConnection(
                workspaceId = ws.id,
                mode = BackendMode.MINTARA_CLOUD,
                baseUrl = "https://cloud.mintara.app",
                serverFingerprint = null,
                lastSyncAtUtc = null,
                status = "CONNECTED",
                updatedAtUtc = 2000L,
            ),
        )

        // Attempt to connect a self-hosted server while Mintara Cloud is active must fail closed
        assertFailsWith<IllegalStateException> {
            backendRepo.connectRemoteBackend(
                BackendConnection(
                    workspaceId = ws.id,
                    mode = BackendMode.SELF_HOSTED,
                    baseUrl = "https://finance.myhome.example",
                    serverFingerprint = null,
                    lastSyncAtUtc = null,
                    status = "CONNECTED",
                    updatedAtUtc = 3000L,
                ),
            )
        }

        // Disconnecting returns to LOCAL_ONLY without deleting local workspace/categories
        backendRepo.disconnectToLocalOnly(ws.id, nowUtc = 4000L)
        assertEquals(BackendMode.LOCAL_ONLY, backendRepo.getActiveConnection()?.mode)
        assertTrue(db.mintaraQueries.selectCategories(ws.id).executeAsList().isNotEmpty())
    }

    @Test
    fun exportsAndValidatesLocalBackupSnapshotRoundTrip() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val wsRepo = SqlDelightWorkspaceRepository(db)
        val backupService = LocalBackupService(db)
        val ws = wsRepo.getOrCreateDefaultWorkspace(nowUtc = 5000L)

        val exported = backupService.exportWorkspaceJson(ws.id, nowUtc = 6000L)
        val parsed = backupService.parseAndValidateBackup(exported)

        assertEquals(ws.id, parsed.workspace.id)
        assertEquals(false, parsed.encrypted)
        assertTrue(parsed.categories.isNotEmpty())
    }
}
