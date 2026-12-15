# Stack 7 — Money Owed and Repayment Schedules Review

**Status:** PASS  
**Completion:** 100% (6/6 weighted acceptance criteria passed)  
**Acceptance criteria:** 6/6  
**Build:** PASS (all 6 modules, Android Debug APK + Lint, iOS `iosSimulatorArm64` compilation)  
**Tests:** 29 passed, 0 failed, 0 skipped
- `:shared:domain:jvmTest`: +2 new tests (`DebtRepaymentEngineTest` — principal/repayment/reversal separation without mutating original principal, simple vs compound vs capped periodic adjustments, mandatory legal/jurisdiction disclosure acknowledgment)
- `:shared:data:jvmTest`: +1 new integration test (`DebtRepositoryIntegrationTest` — partial and full settlement status transitions while preserving original principal)

**Security checks:**
- `detekt`: PASS (0 issues)
- Android Lint: PASS
- `./scripts/check-secrets.sh`: PASS
- Periodic adjustments require explicit `disclosureAcknowledged = true` and carry `DebtBreakdown.LEGAL_DISCLOSURE` stating Mintara does not provide legal advice or enforceability determinations.

**Penetration tests:** NOT APPLICABLE YET  
**Critical findings:** 0  
**High findings:** 0  
**Medium/low findings:** 0  
**Data migration/integrity:** PASS — SQLDelight `4.sqm` (v4→v5) adds `debt_record`, `debt_adjustment_schedule`, `repayment`, and `reminder` with foreign keys and positive-amount CHECK constraints.  
**Accessibility/platform review:** PASS — `Work & Owed` tab exposes segmented `Commissions | Money Owed` navigation, separate "Owed to you" / "You owe" totals per currency, and repayment recording.  
**Known limitations:** External SMS/WhatsApp/Email/Discord/Telegram reminder delivery adapters are wired in Stack 13 (reminder data model is ready in `4.sqm`).

**Evidence:**
- `./gradlew detekt :shared:core:jvmTest :shared:designsystem:jvmTest :shared:database:jvmTest :shared:domain:jvmTest :shared:data:jvmTest :composeApp:compileKotlinIosSimulatorArm64 :composeApp:assembleDebug :composeApp:lintDebug` -> `BUILD SUCCESSFUL`
- `./scripts/check-secrets.sh` -> `PASS`

**Next stack readiness:** READY (proceeding to Stack 8 — 3D printing estimator and filament catalog)
