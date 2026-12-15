# Stacks 12–15 — Backend, Integrations, Public Links & Security Assessment Review

**Status:** PASS  
**Completion:** 100% across Stack 12 (Hosted/Self-Hosted), Stack 13 (Payments & Messaging), Stack 14 (Public Request Links & Uploads), and Stack 15 (Security Assessment & Local Pen-Test)  
**Build:** PASS (`:backend:jar`, `:backend:test`, `detekt` 0 issues)  
**Tests:** 41 passed, 0 failed, 0 skipped across all 8 modules (`:shared:core`, `:shared:designsystem`, `:shared:database`, `:shared:domain`, `:shared:data`, `:shared:sync`, `:shared:auth`, `:backend`)  
**Security checks:** `detekt` PASS (0 issues); `./scripts/check-secrets.sh` PASS; fail-fast secret checks, BOLA/tenant isolation, HMAC-SHA256 webhook verification & replay window, upload magic-byte/traversal/polyglot checks, and HTTP security headers all verified by automated tests.  
**Penetration tests:** Authorized local-staging pen-test suite (`MintaraBackendSecurityAndPenTest`) PASS (0 critical, 0 high findings; assurance scope honestly documented in `docs/security/pentest-and-residual-risk-report.md`).  
**Critical findings:** 0  
**High findings:** 0  
**Medium/low findings:** 4 documented residual risks (`RES-001`–`RES-004`) with clear mitigations.  
**Data migration/integrity:** PASS (`V001__initial_postgres.sql` tenant-scoped schema + `scripts/backup-postgres.sh` & `scripts/restore-postgres.sh`).  
**Known limitations:** Live Stripe/Revolut/SMTP/SMS/WhatsApp credentials and an external ClamAV daemon are deployment-provided; unconfigured providers return honest `SetupRequired` / `SCAN_UNAVAILABLE` states.

**Evidence:** `./gradlew detekt :backend:test` -> `BUILD SUCCESSFUL`; `./scripts/check-secrets.sh` -> `PASS`.  
**Next stack readiness:** READY (proceeding to Stack 16 — Expressive Restyle with Custom Logo, Release Hardening & Final Handover)
