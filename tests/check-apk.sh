#!/usr/bin/env bash
set -euo pipefail
apk=app/build/outputs/apk/debug/app-debug.apk
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
"$tools/apksigner" verify "$apk"
permissions=$("$tools/aapt" dump permissions "$apk")
for permission in CAMERA NFC; do
  grep -Fq "name='android.permission.$permission'" <<<"$permissions"
done
if grep -Fq 'android.permission.INTERNET' <<<"$permissions"; then
  echo 'Unexpected Internet permission' >&2
  exit 1
fi
echo 'APK signature verified. Camera and NFC present. Internet absent.'
