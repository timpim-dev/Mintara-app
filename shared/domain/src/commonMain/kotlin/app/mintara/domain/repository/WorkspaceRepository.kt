package app.mintara.domain.repository

import app.mintara.domain.model.BackendConnection
import app.mintara.domain.model.LocalWorkspace
import kotlinx.coroutines.flow.Flow

interface WorkspaceRepository {
    fun observeWorkspace(): Flow<LocalWorkspace?>
    suspend fun getOrCreateDefaultWorkspace(nowUtc: Long): LocalWorkspace
    suspend fun updatePreferences(
        workspaceId: String,
        defaultCurrencyCode: String,
        themeMode: String,
        accentPalette: String,
        dynamicColorEnabled: Boolean,
        reducedMotion: Boolean,
        nowUtc: Long,
    )
}

interface BackendConnectionRepository {
    fun observeConnection(): Flow<BackendConnection?>
    suspend fun getActiveConnection(): BackendConnection?

    /**
     * Enforces the exactly-one-remote-backend invariant:
     * switching directly from one remote backend to another without first disconnecting
     * via the explicit migration flow must fail closed.
     */
    suspend fun connectRemoteBackend(connection: BackendConnection)
    suspend fun disconnectToLocalOnly(workspaceId: String, nowUtc: Long)
}
