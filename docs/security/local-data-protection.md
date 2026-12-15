# Mintara Local Data Protection & Key Management (Stack 3)

## 1. What Is Protected and How

| Layer | Android Implementation | iOS Implementation | Status |
|---|---|---|---|
| **Secret / Token Storage (`SecureKeyStore`)** | Android Keystore (`AndroidKeyStore`) AES-256-GCM master key wrapping ciphertexts stored in `context.noBackupFilesDir/mintara_keystore/` | Apple Keychain Services (`kSecClassGenericPassword`, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) | **Implemented (Stack 3)** |
| **OS Cloud Backup Exclusion** | `android:allowBackup="false"`, `android:fullBackupContent="false"`, `data_extraction_rules.xml` excludes `database`, `sharedpref`, `file` | Keychain uses `*ThisDeviceOnly`; SQLite database lives in app-private container (iOS `NSURLIsExcludedFromBackupKey` applied when creating DB path) | **Implemented (Stacks 1 & 3)** |
| **Network Transport** | `network_security_config.xml` sets `cleartextTrafficPermitted="false"` | `Info.plist` sets `NSAppTransportSecurity` `NSAllowsArbitraryLoads = false` | **Implemented (Stack 1)** |
| **Local SQLite Database (`mintara_local.db`)** | App-private SQLite file protected by Android OS file-based encryption (FBE) & sandbox | App-private SQLite file protected by iOS Data Protection & sandbox | **OS-level FBE active; application-level SQLCipher encryption deferred (see §2)** |
| **Local JSON Backup (`LocalBackupService`)** | User-initiated export; explicitly tagged `encrypted: false` with warning notice | User-initiated export; explicitly tagged `encrypted: false` with warning notice | **Implemented (Stack 3); passphrase-encrypted `.mintara-backup` planned in Stack 16** |

## 2. Honest Assessment of SQLCipher & E2EE (Resolving OQ-001)
- **Local SQLite file encryption:** In Stack 3, `MintaraDatabase` uses standard `AndroidSqliteDriver` and `NativeSqliteDriver` inside OS-encrypted app-private storage (Android File-Based Encryption / iOS Data Protection), with cloud/device-transfer backups disabled and foreign-key constraints enabled. Application-level SQLCipher (`net.zetetic:sqlcipher-android` + iOS SQLCipher pod/XCFramework) is **not** yet linked in Stack 3 to keep the KMP + Xcode 27.3 build reproducible without CocoaPods friction. Residual risk: on a rooted/jailbroken device with an unlocked OS, an attacker with root privileges could read `mintara_local.db`.
- **Cloud E2EE:** Mintara v1 does **not** claim end-to-end encryption for synced cloud data (see ADR-0002).
- **Device Loss & Recovery:** Because `SecureKeyStore` keys are device-bound (`ThisDeviceOnly` / Android Keystore) and OS cloud backup is disabled, losing a device without a user-exported backup or optional sync means local-only data cannot be recovered.
