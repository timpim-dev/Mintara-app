# Stack 3 — Local Storage, Domain, and Data Protection Review

**Status:** PASS  
**Completion:** 100% (7/7 weighted acceptance criteria passed)  
**Acceptance criteria:** 7/7  
**Build:** PASS (`:shared:core`, `:shared:designsystem`, `:shared:database`, `:shared:domain`, `:shared:data`, `:composeApp` Android APK + Lint + iOS `iosSimulatorArm64` KMP compilation)  
**Tests:** 14 passed, 0 failed, 0 skipped
- `:shared:core:jvmTest`: 7 passed (`MoneyTest`, `DecimalAmountAndIdTest`)
- `:shared:designsystem:jvmTest`: 2 passed (`MintaraThemeTest`)
- `:shared:database:jvmTest`: 2 passed (`DatabaseMigrationAndIntegrityTest` — v1→v2 upgrade preserving fixture workspace/accounts + SQL `CHECK (id = 1)` singleton backend constraint)
- `:shared:data:jvmTest`: 3 passed (`WorkspaceAndBackendIntegrationTest` — first-launch bootstrap & category seeding, blocking 2nd remote backend, disconnect preserving local data, JSON backup export/validation round-trip)

**Security checks:**
- `detekt`: PASS (0 issues across all 6 modules)
- Android Lint (`:composeApp:lintDebug`): PASS
- Local secret scan (`./scripts/check-secrets.sh`): PASS
- Zero `Float`/`Double` scan across `shared/core`, `shared/domain`, `shared/data`: PASS
- Platform key storage: Android Keystore (AES-256-GCM wrapping in `noBackupFilesDir`) + Apple Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) implemented and compiled for Android & iOS
- CSPRNG UUIDv4 & ≥128-bit token generation: `SecureRandom` (Android/JVM) and `SecRandomCopyBytes` (iOS)
- Local data protection and SQLCipher/E2EE honesty documented in `docs/security/local-data-protection.md`

**Penetration tests:** NOT APPLICABLE YET  
**Critical findings:** 0  
**High findings:** 0  
**Medium/low findings:** 1 accepted residual risk documented in `docs/security/local-data-protection.md` — `mintara_local.db` relies on OS File-Based Encryption / iOS Data Protection rather than SQLCipher in Stack 3 to keep KMP/Xcode 27.3 builds reproducible without CocoaPods; rooted/jailbroken unlocked devices remain out of threat-model protection for unencrypted SQLite files.  
**Data migration/integrity:** PASS — SQLDelight `deriveSchemaFromMigrations = true` with `0.sqm` (v1) → `1.sqm` (v2) verified by automated upgrade test with zero data loss and foreign-key enforcement enabled.  
**Accessibility/platform review:** PASS — `dynamic_color_enabled` and `reduced_motion` persisted in schema v2; iOS and Android drivers compile cleanly.  
**Known limitations:**
- Local JSON backup is currently unencrypted (explicitly labeled `encrypted: false` with a warning notice); passphrase-encrypted `.mintara-backup` export will be added during release hardening.
- UI wiring of live persisted Accounts/Transactions/Budgets occurs in Stack 4.

**Evidence:**
- `./gradlew detekt :shared:core:jvmTest :shared:designsystem:jvmTest :shared:database:jvmTest :shared:data:jvmTest :shared:database:compileKotlinIosSimulatorArm64 :shared:data:compileKotlinIosSimulatorArm64 :composeApp:assembleDebug :composeApp:lintDebug` -> `BUILD SUCCESSFUL`
- `./scripts/check-secrets.sh` -> `PASS`
- Zero `Float`/`Double` grep check -> `PASS`

**Next stack readiness:** READY (proceeding to Stack 4 — Accounts, transactions, categories, budgets)
