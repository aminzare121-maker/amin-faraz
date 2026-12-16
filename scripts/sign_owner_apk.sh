#!/usr/bin/env bash
# Sign with an explicitly provisioned owner key; never generate a release key here.
set -euo pipefail
umask 077
if [[ $# != 2 ]]; then echo "usage: sign_owner_apk.sh UNSIGNED_APK OUTPUT_APK" >&2; exit 2; fi
: "${ANDROID_HOME:?SDK required}"
: "${JARVIS_RELEASE_KEYSTORE_B64:?owner keystore required}"
: "${JARVIS_RELEASE_STORE_PASS:?owner keystore password required}"
: "${JARVIS_RELEASE_KEY_PASS:?owner key password required}"
: "${JARVIS_RELEASE_ALIAS:?owner key alias required}"
: "${JARVIS_RELEASE_CERT_SHA256:?owner certificate pin required}"
PIN="${JARVIS_RELEASE_CERT_SHA256,,}"
[[ "$PIN" =~ ^[0-9a-f]{64}$ ]] || { echo "Invalid certificate pin" >&2; exit 2; }
[[ -f "$1" && ! -e "$2" ]] || { echo "Unsigned input or output invalid" >&2; exit 2; }
TOOLS="$ANDROID_HOME/build-tools/35.0.0"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
printf '%s' "$JARVIS_RELEASE_KEYSTORE_B64" | base64 --decode > "$tmp/owner.p12"
unset JARVIS_RELEASE_KEYSTORE_B64
"$TOOLS/zipalign" -f -P 16 4 "$1" "$tmp/aligned.apk"
"$TOOLS/apksigner" sign --ks "$tmp/owner.p12" --ks-key-alias "$JARVIS_RELEASE_ALIAS" \
 --ks-pass env:JARVIS_RELEASE_STORE_PASS --key-pass env:JARVIS_RELEASE_KEY_PASS \
 --out "$tmp/signed.apk" "$tmp/aligned.apk"
unset JARVIS_RELEASE_STORE_PASS JARVIS_RELEASE_KEY_PASS
"$TOOLS/apksigner" verify --verbose --print-certs "$tmp/signed.apk" > "$tmp/verification.txt"
actual="$(sed -n 's/^Signer #[0-9][0-9]* certificate SHA-256 digest: //p' "$tmp/verification.txt")"
[[ "$actual" == "$PIN" ]] || { echo "Owner signing certificate mismatch; artifact rejected" >&2; exit 1; }
"$TOOLS/aapt" dump badging "$tmp/signed.apk" > "$tmp/badging.txt"
grep -q "^package: name='com.amin.v15.jarvisreview' " "$tmp/badging.txt"
unzip -p "$tmp/signed.apk" lib/arm64-v8a/libamin_tunnel.so | cmp - app/src/main/jniLibs/arm64-v8a/libamin_tunnel.so
"$TOOLS/zipalign" -c -P 16 4 "$tmp/signed.apk"
cp "$tmp/signed.apk" "$2"
printf 'Owner certificate pin verified: %s\n' "$PIN"
