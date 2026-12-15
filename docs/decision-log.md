# Mintara Engineering Decision Log

This log records architectural decisions, alternatives evaluated, trade-offs, assumptions, and open questions across all stacks.

---

## Decisions

| ID | Date | Stack | Decision | Alternatives Considered | Trade-offs & Rationale |
|---|---|---|---|---|---|
| **DEC-001** | 2026-12-15 | Stack 0 | Use **Kotlin Multiplatform (KMP) + Compose Multiplatform (CMP)** for Android and iOS. | Native Jetpack Compose + SwiftUI; Expo / React Native | Single Kotlin codebase for financial math, persistence, sync, and Material 3 Expressive UI; eliminates JS floating-point risks and UI duplication; Expo is explicitly excluded. |
| **DEC-002** | 2026-12-15 | Stack 0 | Use **SQLDelight 2.x** for local mobile persistence. | Room KMP 3.x | SQL-first `.sq`/`.sqm` files give exact control over financial ledger queries, balance reconciliation, tombstones, and outbox transactions across Android, iOS, and JVM tests. |
| **DEC-003** | 2026-12-15 | Stack 0 | Use **Kotlin + Ktor 3 + PostgreSQL** for Mintara Cloud and Self-Hosted backend. | Go, Node/TypeScript, Spring Boot | Shares Kotlin domain/sync contracts with mobile client; low memory footprint fits the Lite Docker Compose profile; coroutines-native. |
| **DEC-004** | 2026-12-15 | Stack 0 | Store monetary amounts as **64-bit integer minor units (`Long`) + explicit currency code**, and use exact `DecimalAmount` for rates/percentages/print math. | `Double`, `BigDecimal` (JVM-only) | `Float`/`Double` banned for financial math; custom KMP `DecimalAmount` works identically across Android, iOS, and JVM without platform drift. |
| **DEC-005** | 2026-12-15 | Stack 0 | Enforce **exactly-one-remote-backend** via SQL singleton constraint (`CHECK (id = 1)`), sealed domain state, and explicit migration flow. | Multiple concurrent sync targets | Prevents accidental data leakage, split-brain sync, or silent dual-writes between Mintara Cloud and a self-hosted server. |
| **DEC-006** | 2026-12-15 | Stack 0 | **No E2EE claim in v1** for synced cloud data; use TLS in transit, Keystore/Keychain + encrypted local storage on device, and honest documentation. | Claiming E2EE without full recovery/key-exchange protocol | Server-side public links, webhook reconciliation, and quotas require server inspection of selected records; privacy-maximalist users have full Local-Only or Self-Hosted modes. |

---

## Assumptions

1. **ASM-001:** Local development runs on macOS arm64 with JDK 17, Android SDK 35/37, Xcode 27.3, and Docker 29.8.0.
2. **ASM-002:** External paid/credentialed services (Stripe, Revolut, Google OAuth client IDs, SMS/WhatsApp/Telegram/Discord/SMTP gateways) will not have live production credentials committed; Mintara will implement real adapters with verifiable mock/sandbox tests and honest "Setup Required" UX states.
3. **ASM-003:** Minimum OS targets are **Android 8.0 (API 26)** and **iOS 16.0** to guarantee modern TLS, Keystore/Keychain, and Compose Multiplatform stability.

---

## Open Questions / Future Considerations

- **OQ-001 (Stack 3):** Confirm exact SQLCipher / encrypted SQLite driver compatibility with SQLDelight 2.4.1 on both Android and iOS (`iosArm64` / `iosSimulatorArm64`); if native SQLCipher linking introduces build friction on Xcode 27.3, document exact fallback/mitigation before passing Stack 3 gate.
- **OQ-002 (Stack 12):** Default configurable limits for Mintara Cloud Free Tier (e.g., max sync storage, max uploaded files, max devices) will be externalized via environment variables with conservative defaults and "Pro plan coming soon" messaging.
