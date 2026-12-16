#!/usr/bin/env bash
# Reject a downgrade, equal code, other package, multiple signers or mismatched certificate.
set -euo pipefail
if [[ $# != 2 ]]; then echo "usage: check_update_identity.sh OLD_SIGNED_APK NEW_SIGNED_APK" >&2; exit 2; fi
: "${ANDROID_HOME:?SDK required}"
tools="$ANDROID_HOME/build-tools/37.0.0"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
for n in 1 2; do
 apk="$1"
 if [[ "$n" == 2 ]]; then apk="$2"; fi
 "$tools/apksigner" verify --verbose --print-certs "$apk" > "$tmp/cert$n"
 "$tools/aapt" dump badging "$apk" > "$tmp/bad$n"
 grep -q "^package: name='com.amin.v15.jarvisreview.unified' " "$tmp/bad$n"
done
cert1="$(sed -n 's/^Signer #[0-9][0-9]* certificate SHA-256 digest: //p' "$tmp/cert1")"
cert2="$(sed -n 's/^Signer #[0-9][0-9]* certificate SHA-256 digest: //p' "$tmp/cert2")"
[[ "$cert1" =~ ^[0-9a-f]{64}$ && "$cert2" == "$cert1" ]] || { echo "Update certificate mismatch" >&2; exit 1; }
code1="$(sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p" "$tmp/bad1")"
code2="$(sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p" "$tmp/bad2")"
[[ "$code1" =~ ^[1-9][0-9]{0,9}$ && "$code2" =~ ^[1-9][0-9]{0,9}$ ]] || { echo "Invalid version codes" >&2; exit 1; }
(( 10#$code2 > 10#$code1 && 10#$code2 <= 2100000000 )) || { echo "Update version must increase" >&2; exit 1; }
printf 'Verified same package and certificate; version %s -> %s\n' "$code1" "$code2"
