#!/usr/bin/env bash
# Fails if a built A56Cam APK asks for anything other than the camera.
# Usage: scripts/check-permissions.sh app/build/outputs/apk/release/app-release.apk
set -euo pipefail
APK="${1:?give the APK path}"
AAPT="$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/build-tools/*/ | sort -V | tail -1)aapt2"
PERMS=$("$AAPT" dump permissions "$APK" | sed -n "s/^uses-permission: name='\(.*\)'.*/\1/p" | sort)
echo "Permissions in $APK:"
echo "$PERMS" | sed 's/^/  - /'
if [ "$PERMS" != "android.permission.CAMERA" ]; then
  echo "FAIL: only android.permission.CAMERA is allowed." >&2
  exit 1
fi
echo "OK: camera only. No internet, no location, no accounts."
