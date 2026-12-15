package app.mintara.sync

import kotlinx.serialization.Serializable

enum class SyncOperationType { UPSERT, DELETE }

enum class SyncOutboxStatus { PENDING, IN_FLIGHT, ACKED, FAILED_PERMANENT }

@Serializable
data class SyncOperation(
    val operationId: String,
    val workspaceId: String,
    val deviceId: String,
    val entityType: String,
    val entityId: String,
    val operationType: SyncOperationType,
    val baseVersion: Long,
    val fields: Map<String, String>,
    val createdAtUtc: Long,
    val attemptCount: Int = 0,
    val nextRetryAtUtc: Long = 0L,
    val status: SyncOutboxStatus = SyncOutboxStatus.PENDING,
)

@Serializable
data class RemoteEntitySnapshot(
    val entityType: String,
    val entityId: String,
    val serverVersion: Long,
    val fields: Map<String, String>,
    val isDeleted: Boolean = false,
)

@Serializable
data class SyncConflict(
    val conflictId: String,
    val entityType: String,
    val entityId: String,
    val localVersion: Long,
    val remoteVersion: Long,
    val localFields: Map<String, String>,
    val remoteFields: Map<String, String>,
    val conflictingFields: Set<String>,
)

enum class ConflictResolutionChoice { KEEP_LOCAL, KEEP_REMOTE }

sealed interface ConflictOutcome {
    data class AutoMerged(val mergedFields: Map<String, String>) : ConflictOutcome
    data class RequiresUserResolution(val conflict: SyncConflict) : ConflictOutcome
}

@Serializable
data class SyncPushRequest(
    val deviceId: String,
    val checkpoint: Long,
    val operations: List<SyncOperation>,
)

@Serializable
data class SyncOperationAck(
    val operationId: String,
    val accepted: Boolean,
    val duplicateIgnored: Boolean = false,
    val serverVersion: Long? = null,
    val conflictRemoteSnapshot: RemoteEntitySnapshot? = null,
    val permanentError: String? = null,
)

@Serializable
data class SyncPushResponse(
    val newCheckpoint: Long,
    val acks: List<SyncOperationAck>,
    val serverChanges: List<RemoteEntitySnapshot> = emptyList(),
)

data class SyncHealthSnapshot(
    val pendingOutboxCount: Int,
    val openConflictCount: Int,
    val lastSuccessfulSyncUtc: Long?,
    val lastError: String?,
    val isPaused: Boolean,
)

/**
 * Field-aware conflict engine:
 * - Disjoint edits to non-monetary fields (e.g., notes vs tags) auto-merge safely.
 * - Concurrent edits to financial-critical fields (amount, currency, account, status, principal)
 *   NEVER silently overwrite — they produce a [ConflictOutcome.RequiresUserResolution].
 */
object SyncConflictEngine {
    private val FINANCIAL_CRITICAL_FIELDS = setOf(
        "amount_minor",
        "currency_code",
        "account_id",
        "kind",
        "principal_minor",
        "quoted_price_minor",
        "accepted_price_minor",
        "status",
    )

    fun evaluate(
        conflictId: String,
        baseFields: Map<String, String>,
        localOp: SyncOperation,
        remote: RemoteEntitySnapshot,
    ): ConflictOutcome {
        val localChanged = localOp.fields.filter { (k, v) -> baseFields[k] != v }.keys
        val remoteChanged = remote.fields.filter { (k, v) -> baseFields[k] != v }.keys
        val overlapping = localChanged.intersect(remoteChanged)
            .filter { key -> localOp.fields[key] != remote.fields[key] }
            .toSet()

        val touchesCritical = overlapping.any { it in FINANCIAL_CRITICAL_FIELDS } ||
            (remote.isDeleted && localOp.operationType == SyncOperationType.UPSERT)

        if (overlapping.isEmpty() && !touchesCritical) {
            val merged = LinkedHashMap(remote.fields)
            localChanged.forEach { key ->
                localOp.fields[key]?.let { merged[key] = it }
            }
            return ConflictOutcome.AutoMerged(merged)
        }

        return ConflictOutcome.RequiresUserResolution(
            SyncConflict(
                conflictId = conflictId,
                entityType = localOp.entityType,
                entityId = localOp.entityId,
                localVersion = localOp.baseVersion + 1,
                remoteVersion = remote.serverVersion,
                localFields = localOp.fields,
                remoteFields = remote.fields,
                conflictingFields = if (overlapping.isEmpty()) setOf("_deleted") else overlapping,
            ),
        )
    }
}

/**
 * Bounded exponential backoff with deterministic jitter support (2s -> 4s -> 8s ... capped at 5m).
 */
object RetryBackoffPolicy {
    private const val BASE_DELAY_MS = 2_000L
    private const val MAX_DELAY_MS = 300_000L

    fun nextDelayMillis(attemptCount: Int, jitterFactorZeroToOne: Double = 0.5): Long {
        require(attemptCount >= 1) { "attemptCount must be >= 1" }
        val exp = (attemptCount - 1).coerceAtMost(10)
        val raw = (BASE_DELAY_MS shl exp).coerceAtMost(MAX_DELAY_MS)
        // +/- 20% jitter
        val clampedJitter = jitterFactorZeroToOne.coerceIn(0.0, 1.0)
        val multiplier = 0.8 + (0.4 * clampedJitter)
        return (raw * multiplier).toLong().coerceAtMost(MAX_DELAY_MS)
    }
}
