# ADR-0002: Offline-First Architecture, Exactly-One-Backend Invariant, and Local Data Protection

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Principal Mobile Architect / Security Lead

---

## 1. Local-First Principle

Mintara operates completely offline by default:
- On first launch, Mintara creates a local `Workspace` (`workspace_id = UUIDv4`) in the local database with no registration, login, or backend URL required.
- Every core finance feature (accounts, transactions, transfers, categories, budgets, reports, CSV import/export, subscriptions + CSV finder, commissions, debts/repayments, 3D print estimator, trade evaluator) reads from and writes to the local SQLite database immediately.
- Network unavailability never blocks reads, writes, edits, or deletions.
- No financial data is sent to analytics, crash reporters, or third parties by default.

## 2. Exactly-One-Remote-Backend Invariant

An installation may be in **exactly one** of three mutually exclusive `BackendConnectionMode` states:

```kotlin
sealed interface BackendConnectionState {
    data object LocalOnly : BackendConnectionState
    data class MintaraCloud(
        val baseUrl: String, // pinned official endpoint
        val accountId: String,
        val deviceId: String,
        val status: ConnectionStatus,
    ) : BackendConnectionState
    data class SelfHosted(
        val baseUrl: String, // user-configured HTTPS endpoint
        val serverFingerprint: String?,
        val accountId: String,
        val deviceId: String,
        val status: ConnectionStatus,
    ) : BackendConnectionState
}
```

### Enforcement Layers
1. **Database constraint:** `backend_connection` table uses a singleton primary key (`id INTEGER PRIMARY KEY CHECK (id = 1)`), making it physically impossible to store two active backend configurations simultaneously.
2. **Domain & Repository wiring:** A single `ActiveBackendProvider` resolves the HTTP client and sync target from the singleton `BackendConnectionState`. There is no list of remote backends and no fan-out/dual-write path.
3. **Sync engine:** The outbox tags operations with `workspace_id`. Sync only pushes when `BackendConnectionState` is `MintaraCloud` or `SelfHosted` and consent is recorded.
4. **UI state:** Settings displays the single active mode (`Local Only`, `Mintara Cloud`, or `Self-Hosted`). Connecting a different backend is blocked unless the user runs the explicit **Backend Migration Flow**.
5. **Automated tests:** Dedicated unit and integration tests verify that attempting to configure a second backend without disconnecting fails closed, and that disconnecting/signing out never deletes local financial records.

### Explicit Backend Switching / Migration Flow
Switching between `MintaraCloud` and `SelfHosted` (or between two self-hosted servers):
1. Display explicit consequences (old server stops syncing; new server receives a fresh initial sync; remote public links on the old server will not transfer automatically).
2. Require explicit user confirmation.
3. Create and verify a local encrypted/exportable backup snapshot before changing state.
4. Revoke/clear session tokens for the current backend and set state to `LocalOnly` (preserving all local data and resetting sync watermarks/checkpoints while retaining local records).
5. Validate the new backend's `/api/v1/capabilities` health and schema compatibility over HTTPS.
6. Authenticate against the new backend and run a controlled initial sync with idempotency keys.
7. Retain the pre-migration local backup until the user deletes it.
8. Report any records that failed validation or exceeded server quotas.

## 3. Sync Engine Design

- **Change capture:** Every local mutation writes to the entity table and appends an immutable `SyncOperation` row to `sync_outbox` inside the **same SQLite transaction**.
- **Idempotency:** Each `SyncOperation` has a client-generated UUIDv4 `operation_id` (idempotency key) and `entity_version` (monotonic integer / Lamport clock per entity). The server deduplicates by `(tenant_id, operation_id)`.
- **Tombstones:** Deletions set `deleted_at_utc` and `is_deleted = 1` instead of hard-deleting immediately, enqueuing a `DELETE` outbox operation. Tombstones are retained for a documented window (default 90 days after sync acknowledgement) before compaction.
- **Retry & Backoff:** Bounded exponential backoff (`2s`, `4s`, `8s`, ... capped at `5m`) with ±20% jitter; stops retrying on permanent 4xx errors and surfaces actionable user diagnostics.
- **Conflict Resolution (No Naive LWW for Financial Records):**
  - Append-only ledger mutations (transactions, repayments, commission payments) use unique IDs and rarely collide.
  - Concurrent edits to the same record (detected when server `entity_version > client_base_version`) trigger **field-level merge** for disjoint non-monetary fields (e.g., notes vs. tags).
  - Concurrent edits to **monetary amounts, currencies, accounts, or settlement statuses** are **never silently overwritten**: they create a `SyncConflict` record surfaced in the Sync Conflicts UI, allowing the user to compare Local vs. Remote values side-by-side and choose a resolution (Keep Local, Keep Remote, or Manual Merge).
- **Capability Negotiation:** Client queries `GET /api/v1/capabilities` to discover supported schema version, storage limits, payment/messaging adapters, and public request-link support. Unavailable features are clearly disabled rather than faked.

## 4. Local Data Protection & Encryption Honesty

| Data Category | Storage Mechanism | Encryption at Rest | Key Management |
|---|---|---|---|
| Session tokens, refresh tokens, sync secrets | Android Keystore-backed encrypted preferences / Apple Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) | AES-256-GCM / OS Hardware Keychain | Hardware-backed where supported; never backed up to cloud |
| Local SQLite database (financial records) | SQLite database in app-private storage (`android:allowBackup="false"`, iOS `NSURLIsExcludedFromBackupKey`) | Database encryption key stored in Android Keystore / Apple Keychain (evaluated with SQLCipher / encrypted VFS in Stack 3) | Generated locally on first launch; bound to device |
| User-initiated local backups/exports | User-selected file destination | Optional passphrase-derived encryption (Argon2id/PBKDF2 + AES-256-GCM) for `.mintara-backup`; plaintext CSV/JSON clearly labeled as unencrypted | User-held passphrase (non-recoverable if forgotten) |
| Cloud / Self-hosted server storage | PostgreSQL + isolated object storage | TLS 1.2+/1.3 in transit; disk/volume encryption at rest on host | Server-managed (NOT end-to-end encrypted in v1) |

### Explicit Honesty Statement on E2EE
**Mintara v1 does NOT claim End-to-End Encryption (E2EE) for synced cloud data.** Server-side features such as public estimate request links, webhook payment reconciliation, server-side search/quota enforcement, and multi-device sync require the server to inspect metadata and selected payloads. Users who want zero third-party server access should remain in **Local-Only Mode** or deploy a **Self-Hosted** instance they control. Any future E2EE mode will require a dedicated cryptographic protocol ADR and recovery-key design.
