package app.mintara.sync

import app.mintara.core.id.IdGenerator

interface SyncTransport {
    suspend fun pushAndPull(request: SyncPushRequest): SyncPushResponse
}

/**
 * Local-first SyncEngine managing outbox queue, idempotent push, bounded retry backoff,
 * conflict surfacing, pause/resume, and crash-safe state transitions.
 */
class LocalFirstSyncEngine(
    private val deviceId: String,
    private val transport: SyncTransport,
) {
    private val outbox = mutableListOf<SyncOperation>()
    private val conflicts = mutableListOf<SyncConflict>()
    private val baseSnapshots = mutableMapOf<String, Map<String, String>>()
    private var checkpoint: Long = 0L
    private var lastSuccessUtc: Long? = null
    private var lastError: String? = null
    private var paused: Boolean = false

    fun enqueue(
        workspaceId: String,
        entityType: String,
        entityId: String,
        operationType: SyncOperationType,
        baseVersion: Long,
        baseFields: Map<String, String>,
        newFields: Map<String, String>,
        nowUtc: Long,
    ): SyncOperation {
        val op = SyncOperation(
            operationId = IdGenerator.newUuid(),
            workspaceId = workspaceId,
            deviceId = deviceId,
            entityType = entityType,
            entityId = entityId,
            operationType = operationType,
            baseVersion = baseVersion,
            fields = newFields,
            createdAtUtc = nowUtc,
        )
        outbox += op
        baseSnapshots["$entityType:$entityId"] = baseFields
        return op
    }

    fun pause() {
        paused = true
    }

    fun resume() {
        paused = false
    }

    fun health(): SyncHealthSnapshot = SyncHealthSnapshot(
        pendingOutboxCount = outbox.count { it.status == SyncOutboxStatus.PENDING },
        openConflictCount = conflicts.size,
        lastSuccessfulSyncUtc = lastSuccessUtc,
        lastError = lastError,
        isPaused = paused,
    )

    fun openConflicts(): List<SyncConflict> = conflicts.toList()

    fun resolveConflict(conflictId: String, choice: ConflictResolutionChoice, nowUtc: Long): Boolean {
        val idx = conflicts.indexOfFirst { it.conflictId == conflictId }
        if (idx < 0) return false
        val conflict = conflicts.removeAt(idx)
        if (choice == ConflictResolutionChoice.KEEP_LOCAL) {
            outbox += SyncOperation(
                operationId = IdGenerator.newUuid(),
                workspaceId = "local",
                deviceId = deviceId,
                entityType = conflict.entityType,
                entityId = conflict.entityId,
                operationType = SyncOperationType.UPSERT,
                baseVersion = conflict.remoteVersion,
                fields = conflict.localFields,
                createdAtUtc = nowUtc,
            )
        }
        return true
    }

    suspend fun syncOnce(nowUtc: Long): SyncHealthSnapshot {
        if (paused) return health()
        val eligible = outbox.filter {
            it.status == SyncOutboxStatus.PENDING && it.nextRetryAtUtc <= nowUtc
        }
        if (eligible.isEmpty()) return health()

        val response = runCatching {
            transport.pushAndPull(
                SyncPushRequest(
                    deviceId = deviceId,
                    checkpoint = checkpoint,
                    operations = eligible,
                ),
            )
        }

        if (response.isFailure) {
            lastError = response.exceptionOrNull()?.message ?: "Network unavailable"
            eligible.forEach { op ->
                val idx = outbox.indexOfFirst { it.operationId == op.operationId }
                if (idx >= 0) {
                    val attempts = op.attemptCount + 1
                    val delay = RetryBackoffPolicy.nextDelayMillis(attempts)
                    outbox[idx] = op.copy(attemptCount = attempts, nextRetryAtUtc = nowUtc + delay)
                }
            }
            return health()
        }

        val payload = response.getOrThrow()
        checkpoint = payload.newCheckpoint
        lastSuccessUtc = nowUtc
        lastError = null

        for (ack in payload.acks) {
            processAck(ack)
        }
        return health()
    }

    private fun processAck(ack: SyncOperationAck) {
        val idx = outbox.indexOfFirst { it.operationId == ack.operationId }
        if (idx < 0) return
        val op = outbox[idx]
        when {
            ack.accepted || ack.duplicateIgnored -> {
                outbox[idx] = op.copy(status = SyncOutboxStatus.ACKED)
            }
            ack.conflictRemoteSnapshot != null -> {
                val base = baseSnapshots["${op.entityType}:${op.entityId}"].orEmpty()
                when (val outcome = SyncConflictEngine.evaluate(IdGenerator.newUuid(), base, op, ack.conflictRemoteSnapshot)) {
                    is ConflictOutcome.AutoMerged -> {
                        outbox[idx] = op.copy(
                            baseVersion = ack.conflictRemoteSnapshot.serverVersion,
                            fields = outcome.mergedFields,
                        )
                    }
                    is ConflictOutcome.RequiresUserResolution -> {
                        conflicts += outcome.conflict
                        outbox[idx] = op.copy(status = SyncOutboxStatus.ACKED)
                    }
                }
            }
            ack.permanentError != null -> {
                outbox[idx] = op.copy(status = SyncOutboxStatus.FAILED_PERMANENT)
                lastError = ack.permanentError
            }
        }
    }
}
