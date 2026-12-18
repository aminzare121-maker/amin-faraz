#!/usr/bin/env bash
# Stable, owner-controlled browser release. Never generate or commit a signing key.
set -euo pipefail
umask 077
if [[ $# != 2 && $# != 3 ]]; then echo "usage: sign_owner_unified.sh UNSIGNED_APK OUTPUT_APK [PREVIOUS_OWNER_SIGNED_APK]" >&2; exit 2; fi
: "${ANDROID_HOME:?SDK required}"
if [[ -n "${JARVIS_RELEASE_KEYSTORE_FILE:-}" && -n "${JARVIS_RELEASE_KEYSTORE_B64:-}" ]]; then
 echo "Select exactly one owner keystore source" >&2; exit 2
fi
if [[ -z "${JARVIS_RELEASE_KEYSTORE_FILE:-}" && -z "${JARVIS_RELEASE_KEYSTORE_B64:-}" ]]; then
 echo "Existing owner keystore required" >&2; exit 2
fi
: "${JARVIS_RELEASE_STORE_PASS:?owner keystore password required}"
: "${JARVIS_RELEASE_KEY_PASS:?owner key password required}"
: "${JARVIS_RELEASE_ALIAS:?owner key alias required}"
: "${JARVIS_RELEASE_CERT_SHA256:?owner certificate pin required}"
PIN="${JARVIS_RELEASE_CERT_SHA256,,}"
[[ "$PIN" =~ ^[0-9a-f]{64}$ ]] || { echo "Invalid certificate pin" >&2; exit 2; }
[[ -f "$1" && ! -e "$2" ]] || { echo "Invalid input or output already exists" >&2; exit 2; }
TOOLS="$ANDROID_HOME/build-tools/37.0.0"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
"$TOOLS/aapt" dump badging "$1" > "$tmp/input.txt"
grep -q "^package: name='com.amin.v15.jarvisreview.unified.owner31' " "$tmp/input.txt"
unzip -l "$1" | grep -F 'lib/arm64-v8a/libxul.so' > /dev/null
unzip -l "$1" | grep -F 'lib/arm64-v8a/libamin_tunnel.so' > /dev/null
if [[ -n "${JARVIS_RELEASE_KEYSTORE_FILE:-}" ]]; then
 [[ -f "$JARVIS_RELEASE_KEYSTORE_FILE" && ! -L "$JARVIS_RELEASE_KEYSTORE_FILE" ]] || { echo "Invalid local keystore path" >&2; exit 2; }
 cp -- "$JARVIS_RELEASE_KEYSTORE_FILE" "$tmp/owner.p12"
else
 printf '%s' "$JARVIS_RELEASE_KEYSTORE_B64" | base64 --decode > "$tmp/owner.p12"
fi
unset JARVIS_RELEASE_KEYSTORE_B64 JARVIS_RELEASE_KEYSTORE_FILE
"$TOOLS/zipalign" -f -P 16 4 "$1" "$tmp/aligned.apk"
"$TOOLS/apksigner" sign --ks "$tmp/owner.p12" --ks-key-alias "$JARVIS_RELEASE_ALIAS" \
 --ks-pass env:JARVIS_RELEASE_STORE_PASS --key-pass env:JARVIS_RELEASE_KEY_PASS \
 --out "$tmp/signed.apk" "$tmp/aligned.apk"
unset JARVIS_RELEASE_STORE_PASS JARVIS_RELEASE_KEY_PASS
"$TOOLS/apksigner" verify --verbose --print-certs "$tmp/signed.apk" > "$tmp/verification.txt"
actual="$(bash "$(dirname "$0")/read_signer_digest.sh" "$tmp/verification.txt")"
[[ "$actual" == "$PIN" ]] || { echo "Owner signing certificate mismatch; artifact rejected" >&2; exit 1; }
"$TOOLS/aapt" dump badging "$tmp/signed.apk" > "$tmp/badging.txt"
cmp "$tmp/input.txt" "$tmp/badging.txt"
"$TOOLS/zipalign" -c -P 16 4 "$tmp/signed.apk"
if [[ $# == 3 ]]; then
 bash "$(dirname "$0")/check_update_identity.sh" "$3" "$tmp/signed.apk"
fi
cp "$tmp/signed.apk" "$2"
sha256sum "$2"
printf 'Owner unified certificate pin verified: %s\n' "$PIN"
