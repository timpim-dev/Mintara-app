# Mintara Architecture Overview & Reconnaissance Baseline

## 1. Repository Inventory & Environment Baseline (Stack 0)

- **Repository path:** `/Users/lilly/Codes/mintara`
- **Initial state:** Empty directory (greenfield). Initialized Git repository on `main` with `.gitignore` excluding build outputs, IDE files, keystores, `.env`, and mobile service credentials.
- **Existing build/test status:** No prior code, builds, or tests existed before Stack 0.
- **Verified Local Toolchain (macOS arm64):**
  - **JDK:** OpenJDK `17.0.20.1` (`Temurin-17.0.20.1+1`) at `/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home`
  - **System Gradle:** `9.7.1` (project will pin a Gradle Wrapper version in Stack 1)
  - **Android SDK:** `~/Library/Android/sdk` — platforms `android-35`, `android-37.0`; build-tools `34.0.0`, `35.0.0`, `36.0.0`, `37.0.0`
  - **Xcode:** `27.3` (`27C47`) with iOS `27.2` simulators (`iPhone 18 Pro`, `iPhone 17`, `iPad Pro`, etc.)
  - **Docker:** `29.8.0`
  - **ADB:** `/opt/homebrew/bin/adb` (0 devices attached at reconnaissance time)
  - **Global security CLIs:** `gitleaks`, `trivy`, `semgrep`, `ktlint`, `detekt` not globally installed; static analysis (`detekt`/`ktlint`) will be integrated via Gradle plugins in Stack 1, and CI workflows will run `gitleaks`, `trivy`, and dependency checks.

---

## 2. System Architecture Diagram

```mermaid
flowchart TD
    subgraph MobileClient["Mintara Mobile Client (KMP + Compose Multiplatform)"]
        UI["Presentation Layer\n(Material 3 Expressive UI, Adaptive Nav)"]
        Features["Feature Modules\n(Dashboard, Money, Budgets, Subscriptions,\nCommissions, Debts, Print Estimator, Trade Evaluator, Settings)"]
        Domain["Shared Domain\n(Use Cases, Decimal Money, Recurrence, Calculators)"]
        Data["Shared Data & Repositories\n(Local-First Repositories, CSV Import/Export)"]
        DB["Local Encrypted SQLite\n(SQLDelight 2.x + Outbox + Tombstones)"]
        Sync["Sync Engine\n(Outbox, Idempotency, Conflict Resolution, Backoff)"]
        Auth["Auth & Backend Selector\n(Singleton Backend Invariant: Local | Cloud | Self-Hosted)"]
        Platform["Platform Adapters\n(Android Keystore / iOS Keychain, Files, Notifications)"]
    end

    subgraph RemoteBackend["Exactly ONE Optional Remote Backend (Ktor 3 + PostgreSQL)"]
        API["Versioned REST API (/api/v1)\nAuth, Capabilities, Sync, Public Links, Webhooks"]
        Svc["Tenant-Isolated Services\n(Quotas, File Scanner Hook, Payment & Messaging Adapters)"]
        PG["PostgreSQL\n(Tenant-Scoped Tables, Audit Log, Webhook Dedupe)"]
        Obj["Isolated Object Storage\n(Non-executable, Random UUID Keys, Quarantined Uploads)"]
    end

    UI --> Features
    Features --> Domain
    Domain --> Data
    Data --> DB
    Data --> Sync
    Sync --> DB
    Sync --> Auth
    Auth --> Platform
    Data --> Platform
    Sync -. "HTTPS (Optional, User-Consented)" .-> API
    API --> Svc
    Svc --> PG
    Svc --> Obj
```

---

## 3. Module Boundaries

We avoid creating empty placeholder modules upfront; modules are introduced in the stack that needs them while keeping strict dependency direction (outer layers depend inward; `:shared:domain` has zero framework or network dependencies).

| Module | Purpose | Allowed Dependencies | Introduced In |
|---|---|---|---|
| `:shared:core` | Decimal-safe `Money`, `CurrencyCode`, `DecimalAmount`, `Clock`, `IdGenerator`, `Result`, validation primitives | Kotlin stdlib, `kotlinx-datetime`, `kotlinx-serialization` | Stack 1 / 3 |
| `:shared:designsystem` | Material 3 Expressive theme, typography, shapes, color tokens, reusable components, charts, adaptive nav | Compose Multiplatform | Stack 2 |
| `:shared:database` | SQLDelight `.sq` schemas, `.sqm` migrations, platform SQLite drivers, key management hooks | `:shared:core`, SQLDelight | Stack 3 |
| `:shared:domain` | Pure business models, repository interfaces, financial calculators (ledger, budgets, recurrence, commissions, debts, 3D print, trade fairness) | `:shared:core` | Stack 3+ |
| `:shared:data` | Local-first repository implementations, CSV import/export, backup/restore | `:shared:core`, `:shared:domain`, `:shared:database` | Stack 3+ |
| `:shared:sync` | Outbox processor, idempotency, conflict engine, retry/backoff, Ktor sync client | `:shared:core`, `:shared:domain`, `:shared:database`, Ktor Client | Stack 10 |
| `:shared:auth` | Provider-neutral auth interfaces, email & Google Sign-In adapters, singleton backend state, migration workflow | `:shared:core`, `:shared:database`, Ktor Client | Stack 11 |
| `:composeApp` (Android + iOS entry) | App shell, DI graph, adaptive navigation wiring, feature screens (split into `:feature:*` modules as features grow) | `:shared:*`, `:feature:*` | Stack 1 / 2 |
| `:iosApp` | Thin SwiftUI / Xcode host project embedding Compose Multiplatform `MainViewController` + iOS entitlements & Keychain hooks | `:composeApp` framework | Stack 1 |
| `:backend` | Ktor 3 server for both Mintara Cloud and Self-Hosted (full + Lite Docker profiles), PostgreSQL, public links, payment/messaging adapters | `:shared:core`, Ktor Server, Exposed/SQL, PostgreSQL | Stack 12 |

---

## 4. Dependency & Version Policy

All dependency versions are centrally pinned in `gradle/libs.versions.toml` (Gradle Version Catalog). No dynamic (`+`, `latest.release`) or unverified experimental versions are permitted.

### Verified Pinned Versions (locked in `gradle/libs.versions.toml`)
- **Gradle Wrapper:** `8.14.2`
- **Kotlin / KGP / Compose Compiler:** `2.2.20`
- **Compose Multiplatform:** `1.10.0` (explicit artifact coordinates)
- **Android Gradle Plugin (AGP):** `8.11.1` (JDK 17 baseline)
- **SQLDelight:** `2.1.0` (Android, Native/iOS, JVM SQLite drivers + Coroutines extensions)
- **Ktor:** `3.2.3` (Client + Server)
- **kotlinx-serialization:** `1.8.1`
- **kotlinx-datetime:** `0.6.2`
- **kotlinx-coroutines:** `1.10.2`
- **Detekt:** `1.23.8`
- **Android SDK targets:** `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26` (Android 8.0+ for reliable Keystore/TLS/java.time support)
- **iOS deployment target:** `iOS 16.0+`

### Version Governance Rules
1. Pin exact versions in `gradle/libs.versions.toml`.
2. Any new third-party dependency requires justification (license compatibility, maintenance health, KMP target support, security posture).
3. Never include provider secret SDKs or server-only credentials in mobile modules.
4. Run dependency vulnerability checks in CI and before each release gate.
