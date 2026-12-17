#!/usr/bin/env bash
# Exact staged production payload; disposable Android emulator only.
# A temporary TEST certificate is deliberately different from the owner's.
# Never publish the test-signed APK or mark it as an owner update.
set -euo pipefail
umask 077
INPUT="$(realpath "$1")"
mkdir -p "$2"
OUT="$(realpath "$2")"
TMP="$(mktemp -d)"
export ANDROID_USER_HOME="$TMP/android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
unset ANDROID_SDK_HOME
export PATH="$ANDROID_HOME/platform-tools:$PATH"
SERIAL=emulator-5554
a(){ adb -s "$SERIAL" "$@"; }
EMU=""
cleanup(){
  rc=$?
  if [[ -n "$EMU" ]]; then
    a logcat -d -b crash > "$OUT/crash.log" 2>&1 || true
    a logcat -d -t 1200 > "$OUT/logcat.txt" 2>&1 || true
    a emu kill >/dev/null 2>&1 || true
    kill "$EMU" 2>/dev/null || true
  fi
  printf 'exit_code=%s\n' "$rc" > "$OUT/lab-exit.txt"
  rm -rf "$TMP"
  exit "$rc"
}
trap cleanup EXIT
: "${EXPECTED_SOURCE:?expected source pin required}"
: "${LAB_API:?API required}"
: "${LAB_TARGET:?system image target required}"
case "$LAB_API:$LAB_TARGET" in 33:google_apis_playstore|35:google_apis) ;; *) exit 2;; esac
IMAGE="system-images;android-$LAB_API;$LAB_TARGET;x86_64"
printf '%s\n' "$IMAGE" > "$OUT/system-image.txt"
# Only the known staged artifact from an actual completed build is eligible.
[[ "$EXPECTED_SOURCE" =~ ^[a-f0-9]{40}$ ]]
[[ "$(cat "$INPUT/source-commit.txt")" == "$EXPECTED_SOURCE" ]]
(cd "$INPUT"; sha256sum --check SHA256SUMS) | tee "$OUT/input-integrity.txt"
SRC="$INPUT/Jarvis-ARM64-UNSIGNED.apk"
sha256sum "$SRC" > "$OUT/input-sha256.txt"
printf '%s\n' "$EXPECTED_SOURCE" > "$OUT/source-commit.txt"
SDKMANAGER="$(find "$ANDROID_HOME/cmdline-tools" -type f -path '*/bin/sdkmanager' | sort -V | tail -1)"
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" --install 'platform-tools' 'emulator' 'build-tools;37.0.0' "$IMAGE"
TOOLS="$ANDROID_HOME/build-tools/37.0.0"
"$TOOLS/aapt" dump badging "$SRC" > "$OUT/badging.txt"
grep -F "package: name='com.amin.v15.jarvisreview.unified'" "$OUT/badging.txt"
grep -F "native-code: 'arm64-v8a'" "$OUT/badging.txt"
# Signing is mandatory for installation. This is a laboratory copy only.
keytool -genkeypair -keystore "$TMP/lab.p12" -storetype PKCS12 -storepass lab-only-123 -keypass lab-only-123 -alias lab -keyalg RSA -keysize 2048 -validity 2 -dname 'CN=Disposable Jarvis APK laboratory' >/dev/null 2>&1
"$TOOLS/zipalign" -f -P 16 4 "$SRC" "$TMP/aligned.apk"
"$TOOLS/apksigner" sign --ks "$TMP/lab.p12" --ks-key-alias lab --ks-pass pass:lab-only-123 --key-pass pass:lab-only-123 --out "$TMP/test.apk" "$TMP/aligned.apk"
"$TOOLS/apksigner" verify --verbose --print-certs "$TMP/test.apk" > "$OUT/test-signature.txt"
# Compare every non-signature entry by its uncompressed bytes; no rebuild,
# no ABI replacement and no modification to application code or resources.
python3 - "$SRC" "$TMP/test.apk" <<'PY' | tee "$OUT/payload-comparison.txt"
import sys, zipfile, hashlib, re
def payload(p):
    with zipfile.ZipFile(p) as z:
        names = [n for n in z.namelist() if not n.endswith('/') and not re.fullmatch(r'META-INF/(?:MANIFEST\.MF|[^/]+\.(?:SF|RSA|DSA|EC))', n, re.I)]
        assert len(names) == len(set(names)), 'duplicate entries'
        return {n: hashlib.sha256(z.read(n)).hexdigest() for n in names}
a,b=map(payload,sys.argv[1:])
assert a==b, 'APK payload modified'
assert 'lib/arm64-v8a/libxul.so' in a
assert 'lib/arm64-v8a/libamin_tunnel.so' in a
assert not any(n.startswith('lib/x86') for n in a)
print('EXACT_ARM64_PAYLOAD_MATCH=PASS', len(a))
PY
test -e /dev/kvm
sudo chmod a+rw /dev/kvm
mkdir -p "$ANDROID_AVD_HOME"
printf 'no\n' | "$(dirname "$SDKMANAGER")/avdmanager" create avd --force -n exact_api33 --package "$IMAGE" -p "$ANDROID_AVD_HOME/exact_api33.avd"
"$ANDROID_HOME/emulator/emulator" -avd exact_api33 -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -partition-size 2048 -gpu swiftshader_indirect -cores 2 -memory 3072 > "$OUT/emulator.log" 2>&1 &
EMU=$!
adb start-server
for i in $(seq 1 180); do
  kill -0 "$EMU"
  if [[ "$(a shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 2
done
[[ "$(a shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]
[[ "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == "$LAB_API" ]]
a shell getprop ro.product.cpu.abilist | tee "$OUT/abi.txt"
a shell getprop ro.dalvik.vm.native.bridge | tee "$OUT/native-bridge.txt"
grep -Eq '(^|,)arm64-v8a(,|$)' "$OUT/abi.txt" || { echo 'BLOCKED: selected image does not advertise ARM64 translation'; exit 3; }
a shell input keyevent 82
a install --abi arm64-v8a "$TMP/test.apk" | tee "$OUT/install.txt"
grep -F Success "$OUT/install.txt"
PKG=com.amin.v15.jarvisreview.unified
a shell dumpsys package "$PKG" > "$OUT/installed-package.txt"
grep -F 'primaryCpuAbi=arm64-v8a' "$OUT/installed-package.txt"
P="$(a shell pm path "$PKG" | tr -d '\r' | sed -n 's/^package://p' | head -1)"
[[ -n "$P" ]]
a pull "$P" "$TMP/installed.apk" >/dev/null
cmp "$TMP/test.apk" "$TMP/installed.apk"
echo EXACT_INSTALLED_APK_BYTES=PASS | tee "$OUT/installed-byte-match.txt"
a logcat -c
for n in 1 2; do
  a shell am force-stop "$PKG"
  a shell am start -W -n "$PKG/com.amin.v15.tunnelreview.MainActivity" | tee "$OUT/start-$n.txt"
  grep -F 'Status: ok' "$OUT/start-$n.txt"
  sleep 5
  a shell pidof "$PKG" | tee "$OUT/pid-$n.txt"
  [[ -s "$OUT/pid-$n.txt" ]]
  a shell uiautomator dump /sdcard/jarvis-lab.xml >/dev/null
  a pull /sdcard/jarvis-lab.xml "$OUT/ui-$n.xml" >/dev/null
  python3 - "$OUT/ui-$n.xml" <<'PY'
import sys,xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
nodes=[n for n in root.iter('node') if n.get('package')=='com.amin.v15.jarvisreview.unified']
texts={n.get('text') for n in nodes}
for label in ('JARVIS AMIN','شروع گفتگو و اتصال','پروژه‌ها و GOAL','منشی تلفنی'):
    assert label in texts, 'missing visible home label: '+label
print('EXACT_APK_HOME_UI=PASS')
PY
  a exec-out screencap -p > "$OUT/home-$n.png"
done
a logcat -d -b crash > "$OUT/crash.log"
! grep -F "Process: $PKG" "$OUT/crash.log"
# This is intentionally NOT a full release acceptance receipt.
printf 'ANDROID_API=%s\n' "$LAB_API" > "$OUT/result.txt"
cat >> "$OUT/result.txt" <<'EOF'
EXACT_APK_INSTALL_AND_HOME=PASS
ARM64_EXECUTION=translated on x86_64 emulator, not physical ARM64
OWNER_SIGNATURE=NOT_TESTED
LIVE_CHATGPT_ACCOUNT_BINDING=NOT_TESTED
LIVE_DOWNLOAD=NOT_TESTED
FULL_RELEASE_GATE=BLOCKED
EOF
cat "$OUT/result.txt"
