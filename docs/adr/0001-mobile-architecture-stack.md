# ADR-0001: Mobile, Persistence, and Backend Architecture Stack

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Principal Mobile Architect / Mintara Engineering
- **Supersedes:** None

---

## 1. Context

Mintara is a local-first personal finance and specialist-tools application targeting **Android** and **iOS** for its initial release, with a future path to **Web** and **Wear OS**. The initial product direction mentions "Jetpack Compose / Expo + Kotlin", which are not mutually interchangeable technologies:

- **Jetpack Compose** is Android's native Kotlin UI toolkit.
- **Expo** is a React Native (TypeScript/JavaScript) toolchain.
- **Kotlin Multiplatform (KMP) + Compose Multiplatform (CMP)** shares Kotlin domain, data, sync, and UI code across Android and iOS (with future Wasm/JS web support), while keeping native platform APIs behind clean interfaces.

The repository (`/Users/lilly/Codes/mintara`) is greenfield (empty prior to Stack 0), and the local macOS workstation has:
- OpenJDK 17.0.20.1 (`Temurin-17`, arm64)
- Android SDK (`android-35`, `android-37.0`, build-tools `34.0.0`–`37.0.0`)
- Xcode 27.3 with iOS 27.2 simulators
- Docker 29.8.0

## 2. Options Considered

### Option A (Selected): Kotlin Multiplatform (KMP) + Compose Multiplatform (CMP)
- **Shared Kotlin code:** Core primitives (decimal-safe money, time), domain models/use cases, SQLDelight persistence, sync engine, auth/backend selection, and Material 3 Expressive Compose UI.
- **Platform adapters (`expect`/`actual` or DI interfaces):** Android Keystore / Encrypted storage, Apple Keychain / Secure Enclave-backed key storage, platform file pickers/share sheets, notifications, biometric/screen-lock integration, and native Google Sign-In SDK bridges.
- **Targets:** `androidTarget`, `iosArm64`, `iosSimulatorArm64` (plus `jvm` for fast headless unit/integration tests and shared contract testing with the backend).
- **Future path:** Compose Multiplatform Web (Wasm/JS) and Wear OS (Compose for Wear OS sharing `:shared:domain` and `:shared:sync`).

**Pros:**
- One coherent Kotlin codebase across Android, iOS, and backend contracts.
- Native Material 3 Expressive UI directly in Compose Multiplatform with zero JS bridge overhead.
- Exact decimal/integer minor-unit financial arithmetic shared identically across Android, iOS, and JVM backend—eliminating cross-platform rounding drift.
- Strong compile-time SQL verification via SQLDelight 2.x across Android SQLite, iOS SQLite, and JVM SQLite.

**Cons:**
- iOS platform ergonomics (navigation gestures, haptics, Keychain, share sheet) require deliberate native adapter polish.
- Requires macOS + Xcode to build and test iOS binaries (satisfied on this host).

### Option B: Native Jetpack Compose (Android) + SwiftUI (iOS) with Shared KMP Domain
- **Pros:** Maximum native iOS UI fidelity via SwiftUI.
- **Cons:** Doubles all UI implementation, theming, chart, accessibility, and UI test effort across 9+ complex feature areas (Dashboard, Ledger, Budgets, Subscriptions, Commissions, Debts, 3D Print Estimator, Trade Evaluator, Settings/Sync), delaying delivery and risking feature divergence.

### Option C: Expo / React Native (TypeScript)
- **Pros:** Large JS ecosystem; OTA updates.
- **Cons:** Incompatible with Jetpack Compose and Kotlin as the primary client stack; JS `Number` is IEEE-754 floating-point (requiring third-party decimal wrappers everywhere); adds a JS bridge and native module maintenance overhead for secure local SQLite encryption and Keystore/Keychain integration.

## 3. Decision

1. **Client Architecture:** Adopt **Kotlin Multiplatform (KMP) + Compose Multiplatform (CMP)** targeting Android and iOS. Expo is **not** part of this architecture.
2. **Local Database:** Adopt **SQLDelight 2.x** (`app.cash.sqldelight`) with explicit `.sq` schemas and `.sqm` versioned migrations.
   - *Rationale:* SQL-first gives deterministic, compile-time-verified queries for financial ledgers, balance reconciliations, reporting aggregations, tombstones, and outbox queues across Android, iOS, and JVM tests without ORM reflection or hidden queries.
3. **Backend Stack (Mintara Cloud & Self-Hosted):** Adopt **Kotlin + Ktor 3** with **PostgreSQL** (and Flyway/versioned SQL migrations), sharing DTOs, validation rules, and sync protocol contracts with the mobile client via a Kotlin multiplatform contract module (`:shared:sync-contract` / `:shared:core`).
   - *Rationale:* Single language across client and server, lightweight Docker footprint suitable for both full and Lite self-hosted profiles, strong coroutines concurrency, and shared serialization contracts (`kotlinx.serialization`).
4. **Money Arithmetic:** Implement a dedicated immutable `Money` value type in `:shared:core` backed by exact **64-bit integer minor units (`Long`)** for stored amounts + explicit **ISO 4217 currency code** (or documented custom currency) and an exact decimal calculator (`DecimalAmount` backed by arbitrary-precision scaled integer arithmetic) for intermediate rates, percentages, electricity kWh, filament grams, and compounding, with explicit `RoundingMode` (`HALF_EVEN` default, configurable per operation). Never use `Float` or `Double` for stored amounts or financial math.

## 4. Consequences

- All mobile features, domain logic, and financial math live in Kotlin Multiplatform modules and are tested on JVM + Android + iOS.
- Platform-specific security (Android Keystore, Apple Keychain, SQLCipher/encrypted SQLite integration, OS backup exclusion) is isolated in `androidMain` / `iosMain` adapters behind strict interfaces.
- Future Web (Wasm/JS) and Wear OS clients can reuse `:shared:core`, `:shared:domain`, and `:shared:sync` without rewriting business logic.
