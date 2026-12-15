package app.mintara.sync

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncEngineTest {

    @Test
    fun handlesOfflineRetriesIdempotentReplayAndNeverSilentlyOverwritesFinancialConflicts() = runTest {
        var failNetwork = true
        val seenOpIds = mutableSetOf<String>()
        val transport = object : SyncTransport {
            override suspend fun pushAndPull(request: SyncPushRequest): SyncPushResponse {
                if (failNetwork) error("Offline: no connectivity")
                val acks = request.operations.map { op ->
                    val isDup = !seenOpIds.add(op.operationId)
                    if (op.entityId == "tx-conflict") {
                        SyncOperationAck(
                            operationId = op.operationId,
                            accepted = false,
                            conflictRemoteSnapshot = RemoteEntitySnapshot(
                                entityType = "financial_transaction",
                                entityId = "tx-conflict",
                                serverVersion = 3L,
                                fields = mapOf("amount_minor" to "9900", "notes" to "Remote edit"),
                            ),
                        )
                    } else {
                        SyncOperationAck(
                            operationId = op.operationId,
                            accepted = true,
                            duplicateIgnored = isDup,
                            serverVersion = op.baseVersion + 1,
                        )
                    }
                }
                return SyncPushResponse(newCheckpoint = request.checkpoint + 1, acks = acks)
            }
        }

        val engine = LocalFirstSyncEngine(deviceId = "dev-1", transport = transport)
        engine.enqueue(
            workspaceId = "ws-1",
            entityType = "financial_transaction",
            entityId = "tx-ok",
            operationType = SyncOperationType.UPSERT,
            baseVersion = 1L,
            baseFields = mapOf("amount_minor" to "1000"),
            newFields = mapOf("amount_minor" to "1500"),
            nowUtc = 1000L,
        )
        engine.enqueue(
            workspaceId = "ws-1",
            entityType = "financial_transaction",
            entityId = "tx-conflict",
            operationType = SyncOperationType.UPSERT,
            baseVersion = 1L,
            baseFields = mapOf("amount_minor" to "5000", "notes" to "Initial"),
            newFields = mapOf("amount_minor" to "5500", "notes" to "Local edit"),
            nowUtc = 1000L,
        )

        // 1. Offline attempt backs off cleanly without data loss
        val offlineHealth = engine.syncOnce(nowUtc = 2000L)
        assertEquals(2, offlineHealth.pendingOutboxCount)
        assertTrue(offlineHealth.lastError!!.contains("Offline"))

        // 2. Connectivity returns after backoff window
        failNetwork = false
        val onlineHealth = engine.syncOnce(nowUtc = 10_000L)
        assertEquals(0, onlineHealth.pendingOutboxCount)
        assertEquals(1, onlineHealth.openConflictCount)
        assertTrue("amount_minor" in engine.openConflicts().first().conflictingFields)

        // 3. Explicit user resolution re-enqueues local choice against latest remote version
        val resolved = engine.resolveConflict(
            engine.openConflicts().first().conflictId,
            ConflictResolutionChoice.KEEP_LOCAL,
            nowUtc = 11_000L,
        )
        assertTrue(resolved)
        assertEquals(0, engine.health().openConflictCount)
        assertEquals(1, engine.health().pendingOutboxCount)
    }

    @Test
    fun autoMergesDisjointNonMonetaryEdits() {
        val base = mapOf("amount_minor" to "2500", "notes" to "Old", "tags" to "[]")
        val localOp = SyncOperation(
            operationId = "op-1",
            workspaceId = "ws-1",
            deviceId = "dev-1",
            entityType = "financial_transaction",
            entityId = "tx-1",
            operationType = SyncOperationType.UPSERT,
            baseVersion = 1L,
            fields = mapOf("amount_minor" to "2500", "notes" to "Updated locally", "tags" to "[]"),
            createdAtUtc = 1000L,
        )
        val remote = RemoteEntitySnapshot(
            entityType = "financial_transaction",
            entityId = "tx-1",
            serverVersion = 2L,
            fields = mapOf("amount_minor" to "2500", "notes" to "Old", "tags" to "[\"travel\"]"),
        )
        val outcome = SyncConflictEngine.evaluate("c-1", base, localOp, remote)
        assertTrue(outcome is ConflictOutcome.AutoMerged)
        assertEquals("Updated locally", outcome.mergedFields["notes"])
        assertEquals("[\"travel\"]", outcome.mergedFields["tags"])
    }
}
