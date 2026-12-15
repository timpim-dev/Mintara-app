# Stack 1 — Build Foundation and CI Review

**Status:** PASS  
**Completion:** 100% (7/7 weighted acceptance criteria passed)  
**Acceptance criteria:** 7/7  
**Build:** PASS (Android Debug APK, Android Lint, iOS Simulator `ComposeApp.framework`, and Xcode `iosApp.app` for iPhone 17 Simulator all succeeded)  
**Tests:** 4 passed, 0 failed, 0 skipped (`:shared:core:jvmTest` — `MoneyTest`)  
**Security checks:**
- `detekt` static analysis: PASS (0 issues)
- Android Lint (`:composeApp:lintDebug`): PASS
- Android Manifest hardening: `allowBackup="false"`, `fullBackupContent="false"`, `dataExtractionRules` excluding DB/prefs/files, `networkSecurityConfig` disallowing cleartext HTTP
- iOS `Info.plist` hardening: `NSAppTransportSecurity` with `NSAllowsArbitraryLoads = false`
- Local secret scan (`./scripts/check-secrets.sh`): PASS (0 secrets)
- CI workflow (`.github/workflows/ci.yml`): configured with Gitleaks secret scan, Trivy dependency/config scan, Detekt, JVM tests, Android build/lint, and iOS framework build

**Penetration tests:** NOT APPLICABLE YET  
**Critical findings:** 0  
**High findings:** 0  
**Medium/low findings:** 0 (note: Compose Multiplatform 1.10.0 logs deprecation warnings for `compose.*` shortcut accessors in `composeApp/build.gradle.kts`; these will be replaced with direct coordinates once `material3` version catalog alignment is pinned in Stack 2)  
**Data migration/integrity:** NOT APPLICABLE YET (persistence begins in Stack 3; decimal-safe `Money` primitive verified by unit tests in `:shared:core`)  
**Accessibility/platform review:** Verified live installation and launch on physical Pixel 9a (`58231JEBF07158`) via ADB and clean Xcode Simulator build for `iPhone 17`  
**Known limitations:**
- GitHub Actions CI workflow is authored and validated syntactically, but will execute remotely once pushed to GitHub.
- Global `gitleaks` and `trivy` binaries are not installed locally; local secret checks run via `scripts/check-secrets.sh`.

**Evidence:**
- `./gradlew detekt :shared:core:jvmTest :composeApp:assembleDebug :composeApp:lintDebug :composeApp:linkDebugFrameworkIosSimulatorArm64` -> `BUILD SUCCESSFUL`
- `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 17' -configuration Debug build CODE_SIGNING_ALLOWED=NO` -> `** BUILD SUCCEEDED **`
- `adb -s 58231JEBF07158 install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk` -> `Success` + activity launched
- `./scripts/check-secrets.sh` -> `PASS`

**Next stack readiness:** READY (proceeding to Stack 2 — Design system and app shell)
