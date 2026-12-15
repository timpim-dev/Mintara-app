package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.database.MintaraDatabase
import app.mintara.domain.model.BackendConnection
import app.mintara.domain.model.BackendMode
import app.mintara.domain.model.LocalWorkspace
import app.mintara.domain.repository.BackendConnectionRepository
import app.mintara.domain.repository.WorkspaceRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SqlDelightWorkspaceRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : WorkspaceRepository {

    override fun observeWorkspace(): Flow<LocalWorkspace?> =
        database.mintaraQueries.selectWorkspace()
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { row ->
                row?.let {
                    LocalWorkspace(
                        id = it.id,
                        displayName = it.display_name,
                        defaultCurrency = CurrencyCode(it.default_currency),
                        themeMode = it.theme_mode,
                        accentPalette = it.accent_palette,
                        dynamicColorEnabled = it.dynamic_color_enabled != 0L,
                        reducedMotion = it.reduced_motion != 0L,
                        createdAtUtc = it.created_at_utc,
                        updatedAtUtc = it.updated_at_utc,
                    )
                }
            }

    override suspend fun getOrCreateDefaultWorkspace(nowUtc: Long): LocalWorkspace =
        withContext(ioDispatcher) {
            val existing = database.mintaraQueries.selectWorkspace().executeAsOneOrNull()
            if (existing != null) {
                return@withContext LocalWorkspace(
                    id = existing.id,
                    displayName = existing.display_name,
                    defaultCurrency = CurrencyCode(existing.default_currency),
                    themeMode = existing.theme_mode,
                    accentPalette = existing.accent_palette,
                    dynamicColorEnabled = existing.dynamic_color_enabled != 0L,
                    reducedMotion = existing.reduced_motion != 0L,
                    createdAtUtc = existing.created_at_utc,
                    updatedAtUtc = existing.updated_at_utc,
                )
            }
            val id = IdGenerator.newUuid()
            database.transaction {
                database.mintaraQueries.insertWorkspace(
                    id = id,
                    display_name = "Personal Workspace",
                    default_currency = CurrencyCode.USD.code,
                    theme_mode = "SYSTEM",
                    accent_palette = "MINT_SAGE",
                    dynamic_color_enabled = 1L,
                    reduced_motion = 0L,
                    created_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                )
                database.mintaraQueries.upsertBackendConnection(
                    workspace_id = id,
                    mode = BackendMode.LOCAL_ONLY.name,
                    base_url = null,
                    server_fingerprint = null,
                    capabilities_json = null,
                    last_sync_at_utc = null,
                    status = "IDLE",
                    updated_at_utc = nowUtc,
                )
                seedDefaultCategories(workspaceId = id, nowUtc = nowUtc)
            }
            LocalWorkspace(
                id = id,
                displayName = "Personal Workspace",
                defaultCurrency = CurrencyCode.USD,
                themeMode = "SYSTEM",
                accentPalette = "MINT_SAGE",
                dynamicColorEnabled = true,
                reducedMotion = false,
                createdAtUtc = nowUtc,
                updatedAtUtc = nowUtc,
            )
        }

    override suspend fun updatePreferences(
        workspaceId: String,
        defaultCurrencyCode: String,
        themeMode: String,
        accentPalette: String,
        dynamicColorEnabled: Boolean,
        reducedMotion: Boolean,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            database.mintaraQueries.updateWorkspacePreferences(
                default_currency = CurrencyCode(defaultCurrencyCode).code,
                theme_mode = themeMode,
                accent_palette = accentPalette,
                dynamic_color_enabled = if (dynamicColorEnabled) 1L else 0L,
                reduced_motion = if (reducedMotion) 1L else 0L,
                updated_at_utc = nowUtc,
                id = workspaceId,
            )
        }
    }

    private fun seedDefaultCategories(workspaceId: String, nowUtc: Long) {
        val builtins = listOf(
            Triple("Salary & Income", "INCOME", "payments"),
            Triple("Commissions", "INCOME", "brush"),
            Triple("Groceries", "EXPENSE", "shopping_cart"),
            Triple("Housing & Utilities", "EXPENSE", "home"),
            Triple("Subscriptions", "EXPENSE", "autorenew"),
            Triple("3D Printing & Materials", "EXPENSE", "precision_manufacturing"),
            Triple("Dining & Coffee", "EXPENSE", "restaurant"),
            Triple("Transport", "EXPENSE", "directions_car"),
            Triple("Other", "BOTH", "category"),
        )
        builtins.forEach { (name, kind, icon) ->
            database.mintaraQueries.insertCategory(
                id = IdGenerator.newUuid(),
                workspace_id = workspaceId,
                parent_id = null,
                name = name,
                kind = kind,
                icon_key = icon,
                color_hex = null,
                is_builtin = 1L,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
        }
    }
}

class SqlDelightBackendConnectionRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BackendConnectionRepository {

    override fun observeConnection(): Flow<BackendConnection?> =
        database.mintaraQueries.selectBackendConnection()
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { row ->
                row?.let {
                    BackendConnection(
                        workspaceId = it.workspace_id,
                        mode = BackendMode.valueOf(it.mode),
                        baseUrl = it.base_url,
                        serverFingerprint = it.server_fingerprint,
                        lastSyncAtUtc = it.last_sync_at_utc,
                        status = it.status,
                        updatedAtUtc = it.updated_at_utc,
                    )
                }
            }

    override suspend fun getActiveConnection(): BackendConnection? =
        withContext(ioDispatcher) {
            database.mintaraQueries.selectBackendConnection().executeAsOneOrNull()?.let {
                BackendConnection(
                    workspaceId = it.workspace_id,
                    mode = BackendMode.valueOf(it.mode),
                    baseUrl = it.base_url,
                    serverFingerprint = it.server_fingerprint,
                    lastSyncAtUtc = it.last_sync_at_utc,
                    status = it.status,
                    updatedAtUtc = it.updated_at_utc,
                )
            }
        }

    override suspend fun connectRemoteBackend(connection: BackendConnection) {
        withContext(ioDispatcher) {
            require(connection.mode != BackendMode.LOCAL_ONLY) {
                "Use disconnectToLocalOnly() to switch to LOCAL_ONLY mode"
            }
            val current = database.mintaraQueries.selectBackendConnection().executeAsOneOrNull()
            if (current != null && current.mode != BackendMode.LOCAL_ONLY.name) {
                val switchingTarget = current.mode != connection.mode.name || current.base_url != connection.baseUrl
                check(!switchingTarget) {
                    "Exactly-one-backend violation: already connected to ${current.mode} (${current.base_url}). " +
                        "Disconnect and back up local data before connecting a different backend."
                }
            }
            database.mintaraQueries.upsertBackendConnection(
                workspace_id = connection.workspaceId,
                mode = connection.mode.name,
                base_url = connection.baseUrl,
                server_fingerprint = connection.serverFingerprint,
                capabilities_json = null,
                last_sync_at_utc = connection.lastSyncAtUtc,
                status = connection.status,
                updated_at_utc = connection.updatedAtUtc,
            )
        }
    }

    override suspend fun disconnectToLocalOnly(workspaceId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            // Never deletes local financial records; only resets remote connection state.
            database.mintaraQueries.upsertBackendConnection(
                workspace_id = workspaceId,
                mode = BackendMode.LOCAL_ONLY.name,
                base_url = null,
                server_fingerprint = null,
                capabilities_json = null,
                last_sync_at_utc = null,
                status = "IDLE",
                updated_at_utc = nowUtc,
            )
        }
    }
}
