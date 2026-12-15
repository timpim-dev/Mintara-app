# Mintara Self-Hosting & Lite Deployment Guide

## 1. Prerequisites
- Docker Engine 24+ and Docker Compose v2.
- A TLS-terminating reverse proxy (Caddy, Nginx, or Traefik) in front of `127.0.0.1:8080`. **Never expose Mintara over plain HTTP on the public internet.**

## 2. Configuration
1. Copy `.env.example` to `.env` (`chmod 600 .env`).
2. Generate strong random secrets for:
   - `MINTARA_DB_PASSWORD`
   - `MINTARA_JWT_SECRET` (at least 32 random bytes, e.g., `openssl rand -hex 32`)
   - `MINTARA_ADMIN_BOOTSTRAP_TOKEN`
   The backend **refuses to start** if secrets are missing or left at `CHANGE_ME` placeholders.

## 3. Running Full vs. Lite Profiles
- **Full self-hosted profile:**
  ```bash
  docker compose -f deploy/docker-compose.yml up -d --build
  ```
- **Lite profile** (modest RAM/CPU limits: 256MB Postgres + 384MB Backend, no observability stack, full security preserved):
  ```bash
  docker compose -f deploy/docker-compose.lite.yml up -d --build
  ```
- Verify health: `curl -fsS http://127.0.0.1:8080/health` and `curl -fsS http://127.0.0.1:8080/api/v1/capabilities`.

## 4. Backup, Restore & Updates
- **Backup PostgreSQL (0600 permissions):** `./scripts/backup-postgres.sh`
- **Restore PostgreSQL:** `./scripts/restore-postgres.sh <backup.sql.gz>`
- **Updates:** Pull latest release, back up PostgreSQL first, then run `docker compose -f deploy/docker-compose.yml up -d --build`.

## 5. Third-Party Credentials
Self-hosting does **not** require a Mintara Cloud subscription. Optional payment links (Stripe/Revolut), Google Sign-In, or external messaging (SMTP/Telegram/Discord/SMS/WhatsApp) require your own provider accounts and server-side environment variables.
