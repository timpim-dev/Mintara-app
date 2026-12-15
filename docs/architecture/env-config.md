# Mintara Environment & Configuration Strategy

## 1. Local-First Mobile Client
- **Zero required environment variables or secrets** to build, run, or use Mintara locally on Android or iOS.
- Android SDK path is provided via local, gitignored `local.properties` (`sdk.dir=...`) or `ANDROID_HOME` in CI.
- Release signing keystores (`*.jks`, `*.keystore`, `secrets.properties`) are strictly excluded by `.gitignore` and injected via CI secrets or local developer environment variables outside source control.
- Mobile builds **never** embed server secrets, Stripe secret keys, SMTP passwords, or database credentials.

## 2. Backend & Self-Hosted Configuration (Introduced in Stack 12)
- All backend configuration is provided via environment variables documented in `.env.example`.
- The server fails fast on startup if required secrets (`MINTARA_DB_PASSWORD`, `MINTARA_JWT_SECRET`, `MINTARA_ADMIN_BOOTSTRAP_TOKEN`) are unset or left at placeholder values.
- Hosted tier quotas (sync storage, upload size/count, device limits) are configured centrally on the server via environment variables and exposed to clients via `GET /api/v1/capabilities`.
