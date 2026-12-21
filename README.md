<p align="center">
  <img src="docs/brand/mintara-logo.png" alt="Mintara Logo" width="112" />
</p>

<h1 align="center">Mintara</h1>

<p align="center">
  <strong>Offline-first personal finance, commissions, 3D print costing, trade evaluator, and owed/interest companion for Android &amp; iOS.</strong>
</p>

<p align="center">
  <a href="https://github.com/timpim-dev/Mintara-app/releases/tag/v0.1.0-beta.1"><img src="https://img.shields.io/badge/release-v0.1.0--beta.1-A8D56B?style=for-the-badge" alt="Beta Release" /></a>
  <img src="https://img.shields.io/badge/Kotlin_Multiplatform-Android_%2B_iOS-7F52FF?style=for-the-badge" alt="Kotlin Multiplatform" />
  <img src="https://img.shields.io/badge/Offline--First-SQLite_v8-235205?style=for-the-badge" alt="Offline First" />
  <img src="https://img.shields.io/badge/APK_Size-2.6_MB-064C8C?style=for-the-badge" alt="2.6 MB APK" />
</p>

---

## Screenshots

| Home | Money | Work |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-home.png" alt="Mintara Home" width="240" /> | <img src="docs/screenshots/02-money.png" alt="Mintara Money" width="240" /> | <img src="docs/screenshots/03-work.png" alt="Mintara Work" width="240" /> |

| Tools | Settings | About Mintara |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04-tools.png" alt="Mintara Tools" width="240" /> | <img src="docs/screenshots/05-settings.png" alt="Mintara Settings" width="240" /> | <img src="docs/screenshots/06-about.png" alt="Mintara About" width="240" /> |

---

## Features

- **100% Local-First & Offline Ready:** Works with zero account required. All financial records live locally in SQLite (schema v8) using exact integer minor-unit arithmetic (zero `Float`/`Double` rounding drift).
- **Money (`Accounts`, `Ledger`, `Budgets`, `Bills`):** Multi-currency accounts (create, edit, soft-delete), atomic transfers excluded from income/expense totals, CSV import/export, budgets, recurring bills, and a local subscription detector.
- **Work (`Commissions` & Optional `Request Links`):** 10-state commission tracker, quick **Approve / Pending / Deny** & full status overrides, client contact copy, built-in Maker/Client chat, and optional shareable request links when signed in.
- **Tools (`3D Print`, `Trade`, `Owed & %`):**
  - **3D Print Estimator:** Filament, power, wear, waste/failure probability models, and markup/margin pricing.
  - **Trade Evaluator:** Side-by-side item comparison with fairness verdicts (plus optional AI product price estimation on Pro / Self-Hosted).
  - **Owed & Interest:** Track who owes you (or what you owe) with optional simple/compound/fixed periodic interest schedules, period preview, and transparent disclosures.
- **Material 3 Expressive UI & Performance:** R8-shrunk **2.6 MB** release APK, GPU-cached slowly rotating ambient Home shapes, expandable real 7-day Activity Pulse, Privacy Mode, Dynamic Color, Reduced Motion, and a built-in GitHub Releases update checker.

---

## Installation Guide

### Option 1: Install Android Beta APK (Fastest)
1. Download **`mintara-v0.1.0-beta.1-android.apk`** from the [GitHub Releases page](https://github.com/timpim-dev/Mintara-app/releases/tag/v0.1.0-beta.1).
2. *(Optional)* Verify integrity against `SHA256SUMS.txt`:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
3. Open the downloaded `.apk` on Android 8.0+ (allow installing from your browser/files app if prompted), or install via ADB:
   ```bash
   adb install -r mintara-v0.1.0-beta.1-android.apk
   ```
4. Future updates can be checked right inside the app via **Settings → About Mintara → Check for Updates**.

### Option 2: Build Android from Source
Prerequisites: **JDK 17** and **Android SDK** (`compileSdk 35`, `minSdk 26`).

```bash
git clone https://github.com/timpim-dev/Mintara-app.git
cd Mintara-app

# Build R8-optimized release APK (~2.6 MB)
./gradlew :composeApp:assembleRelease

# Install onto a connected Android device
adb install -r composeApp/build/outputs/apk/release/composeApp-release.apk
```

### Option 3: Build iOS from Source (macOS + Xcode)
Prerequisites: **macOS**, **Xcode**, **JDK 17**, and **[XcodeGen](https://github.com/yonaskolb/XcodeGen)** (`brew install xcodegen`).

```bash
git clone https://github.com/timpim-dev/Mintara-app.git
cd Mintara-app

# Generate Xcode project (links ComposeApp framework + sqlite3)
(cd iosApp && xcodegen generate)

# Open in Xcode to run on iOS Simulator or a physical iPhone
open iosApp/iosApp.xcodeproj
```

---

## Optional Cloud Sync & Self-Hosting

Mintara enforces a **strict single-backend invariant**: stay **Local-Only** forever, connect **Mintara Cloud**, or connect your own **Self-Hosted Backend** ([Mintara-backend](https://github.com/timpim-dev/Mintara-backend)). Cloud-only features stay hidden until you sign in via the **Home account button** or **Settings → Sign In or Create Account**.

| Feature | Offline (Local-Only) | Mintara Cloud Free | Pro (Monthly / Yearly) &amp; Self-Hosted |
| --- | :---: | :---: | :---: |
| Finance Ledger, Budgets, 3D Print, Owed &amp; % | Full | Full | Full |
| Shareable Request Links | Hidden | Up to **5** links | Up to **50** links |
| Commissions per Request Link | — | Up to **10** / link | Up to **200** / link |
| Commission Chat Message Length | Local notes | **200** chars | **500** chars |
| Commission Image Uploads | — | — | Enabled |
| AI Product Price Estimation (Trade) | — | — | Enabled |
| Cloud Storage Quota | Local device | **25 MB** | **500 MB+** *(admin customizable)* |

---

## Verification & Quality Checks

```bash
./gradlew detekt :shared:core:jvmTest :shared:designsystem:jvmTest :shared:database:jvmTest :shared:domain:jvmTest :shared:data:jvmTest :shared:sync:jvmTest :shared:auth:jvmTest :backend:test
./scripts/check-secrets.sh
```

---

## Developer

## Participating & Contributing

We welcome bug reports, feature ideas, translations, and pull requests!

### Ways to Participate
- **Star the repository** if Mintara helps you: [timpim-dev/Mintara-app](https://github.com/timpim-dev/Mintara-app)
- **Report a Bug:** [Open a Bug Report](https://github.com/timpim-dev/Mintara-app/issues/new?labels=bug&title=%5BBug%5D%20) — include your Android/iOS version, Mintara version (`Settings → About Mintara`), and steps to reproduce.
- **Request a Feature:** [Open a Feature Request](https://github.com/timpim-dev/Mintara-app/issues/new?labels=enhancement&title=%5BFeature%5D%20) — describe the workflow you want and why it helps.
- **Add or Improve Translations:** Edit [`MintaraLocalization.kt`](composeApp/src/commonMain/kotlin/app/mintara/MintaraLocalization.kt) to add or refine languages.
- **Direct Support:** [cloud-minitra.felixx.dev/support](https://cloud-minitra.felixx.dev/support)

### Submitting Code (Pull Requests)
1. Fork the repository and create a feature branch from `main` (e.g., `git checkout -b feat/my-improvement`).
2. Keep Mintara **privacy-first**: never add ad SDKs, third-party trackers, or unconsented telemetry.
3. Never commit API keys, `.env` files, or `.jks` keystores.
4. Run all verification checks before opening a PR:
   ```bash
   ./gradlew detekt :shared:data:jvmTest :backend:test :composeApp:assembleDebug --no-daemon
   ./scripts/check-secrets.sh
   git diff --check
   ```
5. Open a Pull Request describing what changed and how you tested it.

---

Created by **7_starred_wix** • Backend &amp; Self-Hosting repo: [timpim-dev/Mintara-backend](https://github.com/timpim-dev/Mintara-backend)
