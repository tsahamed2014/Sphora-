#!/usr/bin/env bash
set -euo pipefail

# Sphora Play Store Release Build Script
# Supply upload keystore credentials via environment variables (never hardcode or commit keys):
#   export KEYSTORE_PATH="/secure/path/my-upload-key.jks"
#   export STORE_PASSWORD="<store-password>"
#   export KEY_PASSWORD="<key-password>"

if [[ -z "${KEYSTORE_PATH:-}" && ! -f "./my-upload-key.jks" ]]; then
  echo "ERROR: Upload keystore not found. Set KEYSTORE_PATH or place my-upload-key.jks in the project root."
  exit 1
fi

echo "1. Running Unit & Robolectric Tests..."
./gradlew :app:testDebugUnitTest

echo "2. Building Signed Release App Bundle (.aab)..."
./gradlew :app:bundleRelease

echo "3. Building Signed Release APK (.apk)..."
./gradlew :app:assembleRelease

echo "Release outputs generated:"
echo " - Signed AAB: app/build/outputs/bundle/release/app-release.aab"
echo " - Signed APK: app/build/outputs/apk/release/app-release.apk"
