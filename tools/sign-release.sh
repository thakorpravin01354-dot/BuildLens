#!/usr/bin/env bash
# Local signing only. Passwords are entered directly into the JDK/Android tools.
set -euo pipefail
umask 077
dir="$HOME/.buildlens-signing"
key="$dir/BuildLens.p12"
if [[ "${1:-}" == init ]]; then
  if [[ -e "$key" ]]; then echo "An existing key is already present. Keeping it."; exit 0; fi
  mkdir -p "$dir"
  chmod 700 "$dir"
  keytool -genkeypair -storetype PKCS12 -keystore "$key" -alias buildlens -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=BuildLens Android'
  echo "Keep the key and password private. Back up $key securely before distribution."
  exit 0
fi
[[ -f "$key" && -f "${1:-}" ]] || { echo "Run init once, then pass the unsigned release APK path."; exit 1; }
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -n "$sdk" ]]; then export PATH="$sdk/build-tools/35.0.0:$PATH"; fi
for tool in zipalign apksigner aapt; do command -v "$tool" >/dev/null || { echo "Missing $tool in SDK Build Tools."; exit 1; }; done
out="${2:-BuildLens-0.3.0.apk}"
[[ ! -e "$out" ]] || { echo "Choose a new output name."; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
aapt dump badging "$1" > "$tmp/manifest"
grep -F "package: name='dev.buildlens.offline' versionCode='3' versionName='0.3.0'" "$tmp/manifest"
if grep -E '^application-debuggable|^uses-permission' "$tmp/manifest"; then exit 1; fi
zipalign -f -p 4 "$1" "$tmp/aligned.apk"
apksigner sign --ks "$key" --ks-key-alias buildlens --out "$tmp/signed.apk" "$tmp/aligned.apk"
apksigner verify --verbose --print-certs "$tmp/signed.apk"
zipalign -c -p 4 "$tmp/signed.apk"
cp -n "$tmp/signed.apk" "$out"
sha256sum "$out"
