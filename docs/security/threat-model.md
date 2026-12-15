# Mintara STRIDE Threat Model & Security Policy

**Methodology:** STRIDE (Spoofing, Tampering, Repudiation, Information Disclosure, Denial of Service, Elevation of Privilege) mapped to **OWASP MASVS v2**, **OWASP ASVS v4**, and **OWASP API Security Top 10 (2023)**.

**Assurance Level (Stack 0):** Architecture-phase threat model. Controls listed here are design requirements to be implemented and verified in Stacks 1–15.

---

## 1. Assets & Trust Boundaries

### Critical Assets
1. Local financial ledger (accounts, transactions, balances, receipts, debts, commissions, client contacts).
2. Session credentials, OAuth/OIDC tokens, and local database encryption keys.
3. Payment provider API keys and webhook signing secrets (server-side only).
4. Public estimate request tokens and customer-uploaded 3D model files (`.stl`, `.3mf`, `.obj`) / reference images.
5. Multi-tenant PostgreSQL database on Mintara Cloud / self-hosted servers.

### Trust Boundaries
- **TB-1:** Mobile OS / other installed apps ↔ Mintara app sandbox & Keystore/Keychain.
- **TB-2:** Mobile client ↔ Single active remote backend (Mintara Cloud OR Self-Hosted) over TLS.
- **TB-3:** Unauthenticated public internet ↔ Public estimate request endpoints (`/public/r/{token}`).
- **TB-4:** External payment/messaging providers ↔ Backend webhook endpoints (`/api/v1/webhooks/{provider}`).
- **TB-5:** Backend application ↔ PostgreSQL & isolated non-executable object storage.

---

## 2. STRIDE Threat Matrix (All 17 Required Threat Areas)

| ID | Threat Area | STRIDE | Impact | Mitigations & Required Controls | Verification Stack |
|---|---|---|---|---|---|
| **TM-01** | Lost or stolen device | I, T | Unauthorized access to local finances | Encrypt DB key in Android Keystore / Apple Keychain (`ThisDeviceOnly`); disable Android cloud backup (`allowBackup=false`) & iOS iCloud backup exclusion; optional biometric/PIN lock; mask sensitive amounts in app-switcher snapshots and notifications. | Stacks 2, 3, 15 |
| **TM-02** | Malicious local app/process | I, E | Data exfil via IPC/deep links/clipboard | Zero unnecessarily exported Android components; strict deep-link URI validation; no financial data written to world-readable storage or external SD; avoid copying sensitive tokens to clipboard; release builds strip debuggable flag & verbose logs. | Stacks 1, 3, 15 |
| **TM-03** | Account takeover | S, E | Full access to synced financial history | Standards-based email auth (Argon2id password hashing or magic-link/PKCE) + official Google Sign-In ID token verification server-side; brute-force rate limiting & lockout; session listing & remote revocation; audit events on login/password change. | Stacks 11, 15 |
| **TM-04** | Credential/token theft | S, I | Session hijacking | Short-lived access tokens + rotating refresh tokens stored only in Keystore/Keychain; TLS 1.2+/1.3 enforced (ATS on iOS, Network Security Config on Android rejecting cleartext HTTP except explicit localhost dev); never log tokens. | Stacks 11, 15 |
| **TM-05** | Broken access control (BOLA/IDOR) | E, I | Reading/modifying another user's records | Every protected endpoint enforces auth middleware + `WHERE tenant_id = :authenticated_tenant_id`; UUIDv4 IDs; automated cross-tenant BOLA integration tests on every route. | Stacks 12, 15 |
| **TM-06** | Cross-user/tenant data exposure | I | Tenant leak in queries, caches, or exports | Mandatory tenant scoping in repository/DAO layer; no shared mutable in-memory caches across tenants; strict per-tenant object storage key prefixes; separate DB roles where feasible. | Stacks 12, 15 |
| **TM-07** | Insecure local storage | I, T | Plaintext DB/prefs readable on rooted/jailbroken devices or backups | Encrypted local storage strategy (SQLCipher / encrypted VFS + Keystore/Keychain key); no secrets in `SharedPreferences`/`NSUserDefaults`; documented residual risk on compromised/rooted OS. | Stacks 3, 15 |
| **TM-08** | Sync replay & conflict abuse | T, R | Duplicate transactions, balance corruption, silent overwrites | Per-operation UUIDv4 idempotency keys deduplicated server-side; monotonic `entity_version` optimistic locking; monetary conflicts never silently overwritten (surfaced in `sync_conflict`); signed/authenticated device IDs. | Stacks 10, 12, 15 |
| **TM-09** | Malicious public link submissions | D, T, I | Spam, XSS, phishing, private data enumeration | High-entropy ≥256-bit random tokens stored as SHA-256 hash; strict IP + token rate limits; expiration, max-request caps, instant revocation; output encoding + strict CSP; public payload strictly whitelisted (zero internal costs/client data). | Stacks 14, 15 |
| **TM-10** | File upload attacks (3D models / images) | T, E, D | RCE, path traversal, zip-bomb (3MF), polyglots, malware | Strict allowlist (`PNG`, `JPEG`, `PDF`, `STL`, `3MF`, `OBJ`); magic-byte & structural parser validation (bounded 3MF zip expansion ratio); max file size & tenant quotas; random UUID keys outside webroot; `Content-Disposition: attachment` + `X-Content-Type-Options: nosniff`; malware scanner hook + quarantine state; never execute or render untrusted 3D files server-side. | Stacks 14, 15 |
| **TM-11** | Webhook spoofing & replay | S, T, R | Fake "Paid" status on commissions/debts | Verify provider HMAC/Ed25519 signatures over raw request body with constant-time compare; enforce timestamp tolerance window (e.g., 5 min); deduplicate `(provider, provider_event_id)` in PostgreSQL. | Stacks 13, 15 |
| **TM-12** | Payment link manipulation | T, R | Underpayment or marking unpaid items settled | Server-side amount/currency binding when creating checkout links; opening a link sets `OPENED` only—never `PAID_VERIFIED`; settlement occurs only on verified webhook or explicit manual user confirmation. | Stacks 13, 15 |
| **TM-13** | Injection attacks (SQLi, CSV, Command, XSS) | T, E | DB compromise, formula injection in Excel exports, script execution | Parameterized SQLDelight & PostgreSQL queries exclusively; CSV export neutralizes leading `=`, `+`, `-`, `@` formula characters; zero shell command interpolation; strict CSP & HTML escaping on public web form. | Stacks 3, 4, 12, 14 |
| **TM-14** | Dependency / supply-chain compromise | T, E | Malicious library or vulnerable transitive dep | Version catalog pinning (`libs.versions.toml`); Gradle lockfiles/verification where practical; automated dependency vulnerability scanning in CI; minimal dependency footprint; no unverified binaries. | Stacks 1, 15 |
| **TM-15** | Denial of service & resource exhaustion | D | API outage, storage exhaustion, mobile OOM | Server-side rate limiting, request body size caps, pagination limits, configurable hosted quotas (storage, files, devices), bounded CSV/3MF parsing limits, bounded exponential backoff on clients. | Stacks 12, 14, 15 |
| **TM-16** | Privacy leaks (logs, notifications, backups, analytics) | I | Exposure of balances, payees, or client PII | Redacting logger (never logs amounts, emails, tokens, or notes); generic notification previews by default ("Upcoming reminder" without amounts); analytics off by default; unencrypted CSV/JSON exports display explicit privacy warning. | Stacks 2, 3, 5, 16 |
| **TM-17** | Self-hosted misconfiguration | I, E, T | Default passwords, exposed DB port, HTTP without TLS | No default hardcoded admin/DB credentials (fail-fast startup if secrets missing or weak); PostgreSQL bound to internal Docker network only; non-root container users; documented reverse-proxy TLS guide & secure bootstrap token flow. | Stacks 12, 15 |

---

## 3. Automated Security Tooling Policy (Stack-Appropriate)

| Category | Chosen Tool / Mechanism | Scope |
|---|---|---|
| Static Analysis & Kotlin Security Lint | `detekt` + `ktlint` (Gradle plugins) + Android Lint | All Kotlin, KMP, Android, and Ktor modules |
| Secret Scanning | `gitleaks` (CI workflow + local pre-commit script / regex check) | Full git repository |
| Dependency Vulnerability Scanning | OWASP Dependency-Check / OSV-Scanner / Trivy FS (CI) | Gradle dependencies & Dockerfiles |
| Container & IaC Scanning | `trivy image` + `trivy config` | Backend Dockerfile & Docker Compose (full + Lite) |
| API Authorization & BOLA Tests | JUnit / Ktor `testApplication` security test suite | Every backend endpoint (cross-tenant, unauth, replay, upload abuse) |
| Mobile Security Checks | Android Manifest / Network Security Config / iOS Info.plist & Entitlements automated checks + OWASP MASVS checklist | Android & iOS builds |
| Authorized Staging Pen-Test | Local/staging non-destructive test suite against synthetic data only (Stack 15) | Local/staging Ktor server + mobile builds |
