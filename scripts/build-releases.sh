#!/usr/bin/env bash
# ==============================================================================
# Mintara Release Builder
# Produces:
#   1. Google Play Store AAB  (in-app GitHub updater REMOVED via -PmintaraPlayStore=true)
#   2. GitHub Direct APK      (in-app GitHub updater ENABLED via -PmintaraPlayStore=false)
# ==============================================================================
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

KEYSTORE_FILE="${MINTARA_KEYSTORE_FILE:-$HOME/mintara-upload-key.jks}"
KEY_ALIAS="${MINTARA_KEY_ALIAS:-mintara}"

if [ ! -f "$KEYSTORE_FILE" ]; then
  echo "Error: Upload keystore not found at $KEYSTORE_FILE"
  echo "Set MINTARA_KEYSTORE_FILE=/path/to/keystore.jks and retry."
  exit 1
fi

if [ -z "${MINTARA_KEYSTORE_PASSWORD:-}" ]; then
  printf "Keystore password: "
  stty -echo
  read -r MINTARA_KEYSTORE_PASSWORD
  stty echo
  echo
fi

export MINTARA_KEYSTORE_FILE="$KEYSTORE_FILE"
export MINTARA_KEYSTORE_PASSWORD
export MINTARA_KEY_ALIAS="$KEY_ALIAS"
export MINTARA_KEY_PASSWORD="${MINTARA_KEY_PASSWORD:-$MINTARA_KEYSTORE_PASSWORD}"

echo "[1/2] Building Google Play Store AAB (in-app updater disabled)..."
./gradlew :composeApp:bundleRelease -PmintaraPlayStore=true --no-daemon

echo "[2/2] Building GitHub Direct APK (in-app updater enabled)..."
./gradlew :composeApp:assembleRelease -PmintaraPlayStore=false --no-daemon

AAB_PATH="$REPO_ROOT/composeApp/build/outputs/bundle/release/composeApp-release.aab"
APK_PATH="$REPO_ROOT/composeApp/build/outputs/apk/release/composeApp-release.apk"

echo ""
echo "=== Build Complete ==="
ls -lh "$AAB_PATH" "$APK_PATH"
echo ""
echo "Play Store AAB (NO in-app updater): $AAB_PATH"
echo "GitHub APK    (WITH in-app updater): $APK_PATH"
