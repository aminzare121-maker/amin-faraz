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
a(){ timeout 30s adb -s "$SERIAL" "$@"; }
EMU=""
cleanup(){
  rc=$?
  if [[ -n "$EMU" ]]; then
    a logcat -d -b crash > "$OUT/crash-final.log" 2>&1 || true
    a logcat -d -t 1200 > "$OUT/logcat-final.txt" 2>&1 || true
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
ORIGINAL="$INPUT/Jarvis-ARM64-UNSIGNED.apk"
sha256sum "$ORIGINAL" > "$OUT/input-sha256.txt"
SRC="$ORIGINAL"
# Verify the exact motor previously accepted by the candidate laboratory.
unzip -p "$SRC" lib/arm64-v8a/libamin_tunnel.so | sha256sum | grep -Fx "fc2a097ed1fd9187019bdc176d15a2d5071b3a1d31f2a50fdcdb8b16fdf73895  -"
echo VERIFIED_V28_NATIVE_HASH=PASS
printf '%s\n' "V28_STAGED_PAYLOAD_ONLY" > "$OUT/test-kind.txt"
printf '%s\n' "$EXPECTED_SOURCE" > "$OUT/source-commit.txt"
SDKMANAGER="$(find "$ANDROID_HOME/cmdline-tools" -type f -path '*/bin/sdkmanager' | sort -V | tail -1)"
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" --install 'platform-tools' 'emulator' 'build-tools;37.0.0' "$IMAGE"
TOOLS="$ANDROID_HOME/build-tools/37.0.0"
"$TOOLS/aapt" dump badging "$SRC" > "$OUT/badging.txt"
grep -F "package: name='com.amin.v15.jarvisreview.unified'" "$OUT/badging.txt"
grep -F "native-code: 'arm64-v8a'" "$OUT/badging.txt"
grep -F "versionCode='28'" "$OUT/badging.txt"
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
print('V28_ARM64_PAYLOAD_MATCH=PASS', len(a))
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
timeout 120s adb -s "$SERIAL" install --no-incremental --abi arm64-v8a "$TMP/test.apk" | tee "$OUT/install.txt"
if grep -qi "Performing Incremental Install" "$OUT/install.txt"; then echo "BLOCKED: unexpected incremental install"; exit 6; fi
grep -F Success "$OUT/install.txt"
PKG=com.amin.v15.jarvisreview.unified
a shell dumpsys package "$PKG" > "$OUT/installed-package.txt"
grep -F 'primaryCpuAbi=arm64-v8a' "$OUT/installed-package.txt"
P="$(a shell pm path "$PKG" | tr -d '\r' | sed -n 's/^package://p' | head -1)"
[[ -n "$P" ]]
a pull "$P" "$TMP/installed.apk" >/dev/null
cmp "$TMP/test.apk" "$TMP/installed.apk"
echo V28_INSTALLED_APK_BYTES=PASS | tee "$OUT/installed-byte-match.txt"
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
  # Inspect the exact permission dialog observed in the first API35 run.
  # Consent here is solely for the disposable, synthetic emulator, never an owner phone.
  POINT="$(python3 - "$OUT/ui-$n.xml" <<'PY'
import sys,re,xml.etree.ElementTree as ET
nodes=list(ET.parse(sys.argv[1]).getroot().iter('node'))
if not any(n.get('package','').endswith('permissioncontroller') and 'JARVIS AMIN' in n.get('text','') and 'notifications' in n.get('text','').lower() for n in nodes):
    sys.exit(0)
buttons=[n for n in nodes if n.get('package','').endswith('permissioncontroller') and n.get('resource-id','').endswith(':id/permission_allow_button')]
assert len(buttons)==1
x1,y1,x2,y2=map(int,re.findall(r'\d+',buttons[0].get('bounds')))
print((x1+x2)//2,(y1+y2)//2)
PY
)"
  if [[ -n "$POINT" ]]; then
    cp "$OUT/ui-$n.xml" "$OUT/notification-dialog-$n.xml"
    read -r x y <<< "$POINT"
    a shell input tap "$x" "$y"
    sleep 2
    a shell uiautomator dump /sdcard/jarvis-lab.xml >/dev/null
    a pull /sdcard/jarvis-lab.xml "$OUT/ui-$n.xml" >/dev/null
  fi
  # The app offers local pairing on first launch. Cancel this exact dialog
  # for the home smoke test. Pairing is exercised separately by instrumentation.
  # Never accept a real owner's grant or modify a physical device.
  POINT="$(python3 - "$OUT/ui-$n.xml" <<'PY'
import sys,re,xml.etree.ElementTree as ET
nodes=list(ET.parse(sys.argv[1]).getroot().iter('node'))
pkg='com.amin.v15.jarvisreview.unified'
if not any(n.get('package')==pkg and n.get('text')=='مجوز یکپارچه پل محلی جارویس' and n.get('resource-id')=='android:id/alertTitle' for n in nodes):
    sys.exit(0)
buttons=[n for n in nodes if n.get('package')==pkg and n.get('resource-id')=='android:id/button2' and n.get('text')=='لغو']
assert len(buttons)==1
x1,y1,x2,y2=map(int,re.findall(r'\d+',buttons[0].get('bounds')))
print((x1+x2)//2,(y1+y2)//2)
PY
)"
  if [[ -n "$POINT" ]]; then
    cp "$OUT/ui-$n.xml" "$OUT/local-consent-dialog-$n.xml"
    read -r x y <<< "$POINT"
    a shell input tap "$x" "$y"
    sleep 2
    a shell uiautomator dump /sdcard/jarvis-lab.xml >/dev/null
    a pull /sdcard/jarvis-lab.xml "$OUT/ui-$n.xml" >/dev/null
  fi
  python3 - "$OUT/ui-$n.xml" <<'PY'
import sys,xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
nodes=[n for n in root.iter('node') if n.get('package')=='com.amin.v15.jarvisreview.unified']
texts={n.get('text') for n in nodes}
for label in ('JARVIS AMIN','شروع گفتگو و اتصال','پروژه‌ها و GOAL','منشی تلفنی'):
    assert label in texts, 'missing visible home label: '+label
print('V28_HOME_UI=PASS')
PY
  a exec-out screencap -p > "$OUT/home-$n.png"
done
a logcat -d -b crash > "$OUT/crash.log"
! grep -F "Process: $PKG" "$OUT/crash.log"
# Independently prove startup and local listener in the unmodified original.
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_ENVIRONMENT:-}" == github-hosted ]]
echo STAGE_V28_NATIVE_START
unzip -p "$SRC" lib/arm64-v8a/libamin_tunnel.so > "$TMP/original-native"
a push "$TMP/original-native" /data/local/tmp/jarvis-original-native
a shell chmod 700 /data/local/tmp/jarvis-original-native
timeout 18s adb -s "$SERIAL" shell "printf '%s\\n' '{}' | timeout 10 /data/local/tmp/jarvis-original-native" | tee "$OUT/native-original-invalid.txt"
grep -Fx AMIN_CONFIG_ERROR "$OUT/native-original-invalid.txt"
echo V28_GO_MAIN_REACHED=PASS
TESTKEY="$(python3 -c 'import secrets; print(secrets.token_hex(32))')"
CONFIG="$(printf '{"mode":"local_ws","id":"","key":"%s","minutes":10}' "$TESTKEY")"
set +e
timeout 20s adb -s "$SERIAL" shell "printf '%s\\n' '$CONFIG' | timeout -s TERM 8 /data/local/tmp/jarvis-original-native" > "$OUT/native-original-local.txt" 2>&1
code=$?
set -e
unset TESTKEY CONFIG
printf '%s\n' "$code" > "$OUT/native-original-local-exit.txt"
cat "$OUT/native-original-local.txt"
a logcat -d -b crash > "$OUT/native-original-crash.txt" || true
grep -Fx AMIN_START "$OUT/native-original-local.txt"
grep -Fx AMIN_LOCAL_READY "$OUT/native-original-local.txt"
[[ "$code" == 0 || "$code" == 124 ]]
a shell rm /data/local/tmp/jarvis-original-native
echo V28_STANDALONE_LOCAL_LISTENER=PASS
a logcat -c
echo "STAGE_INSTRUMENTATION_BUILD_START"
# Run a separately built, separately signed instrumentation harness against the
# exact installed release payload (never install the Gradle-generated target APK).
# Isolated emulator and disposable certificate only. Source checkout is pinned.
LAB_SRC="$TMP/pinned-source"
git worktree add --detach "$LAB_SRC" "$EXPECTED_SOURCE"
python3 - "$LAB_SRC/unified-shell/app/src/androidTest/java/com/amin/v15/tunnelreview/UnifiedInstrumentation.java" <<'PY'
import sys,pathlib
p=pathlib.Path(sys.argv[1]);s=p.read_text()
def replace(old,new):
    global s
    assert old in s, old
    s=s.replace(old,new,1)
replace('if(!c.getPackageName().endsWith(".emulatortest"))throw new SecurityException();','if(!c.getPackageName().equals("com.amin.v15.jarvisreview.unified")||!Build.HARDWARE.contains("ranchu"))throw new SecurityException();')
replace('if(!c.getPackageName().equals("com.amin.v15.jarvisreview.unified.emulatortest")||Build.VERSION.SDK_INT!=33||!Build.SUPPORTED_ABIS[0].equals("x86_64"))throw new SecurityException("isolated API33 emulator required");','if(!c.getPackageName().equals("com.amin.v15.jarvisreview.unified")||!Build.HARDWARE.contains("ranchu")||(Build.VERSION.SDK_INT!=33&&Build.VERSION.SDK_INT!=35)||!java.util.Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a"))throw new SecurityException("disposable translated ARM64 emulator required");')
replace('if(!c.getSharedPreferences("jarvis_upgrade_fixture",Context.MODE_PRIVATE).getBoolean("previous_paired_v21",false))throw new AssertionError("previous APK profile not seeded");','// Fresh exact-payload test: no previous APK upgrade claimed.')
replace('UNIFIED_ANDROID_BUILTIN_EXTENSION_UPGRADE=PASS','UNIFIED_ANDROID_BUILTIN_EXTENSION_LOAD=PASS')
replace('Context c=getTargetContext();','android.util.Log.i("JarvisExactLab","INSTRUMENTATION_ENTER"); Context c=getTargetContext();')
replace('main=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));','android.util.Log.i("JarvisExactLab","MAIN_START"); main=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); android.util.Log.i("JarvisExactLab","MAIN_STARTED");')
replace('await("native listener not ready",20000,TunnelService::isReady);','android.util.Log.i("JarvisExactLab","SERVICE_REQUESTED"); await("native listener not ready",20000,TunnelService::isReady); android.util.Log.i("JarvisExactLab","NATIVE_SERVICE_READY=PASS");')
replace('final Activity target=web;','android.util.Log.i("JarvisExactLab","BROWSER_STARTED"); final Activity target=web;')
replace('Isolated API33 x86_64 emulator; no physical phone, live account, call, or final signing.','Exact version 28 staged ARM64 payload, disposable test certificate and translated emulator; no physical phone, actual upgrade, live account, call, or final signing.')
# Add checkpoint log messages only after the original assertions succeed.
for old,new in [
('String nonce=RoundTripProbe.nonce()', 'android.util.Log.i("JarvisExactLab","LOCAL_NATIVE_GECKO=PASS");\n   String nonce=RoundTripProbe.nonce()'),
('// Verify the same-app binding', 'android.util.Log.i("JarvisExactLab","BATTERY_NONCE_RECEIPT=PASS");\n   // Verify the same-app binding'),
('// No old task may survive explicit revocation.', 'android.util.Log.i("JarvisExactLab","SCOPED_QUEUE=PASS");\n   // No old task may survive explicit revocation.'),
('// Exercise the new service', 'android.util.Log.i("JarvisExactLab","REVOCATION=PASS");\n   // Exercise the new service'),
('testMonthlyMerchant(c);','android.util.Log.i("JarvisExactLab","GOAL_AND_JS=PASS");\n   testMonthlyMerchant(c);\n   android.util.Log.i("JarvisExactLab","MERCHANT_FIXTURE=PASS");'),
('testProjectRevision(c);','testProjectRevision(c);\n   android.util.Log.i("JarvisExactLab","GOAL_REVISION=PASS");'),
('testAutomaticAlternative(c);','testAutomaticAlternative(c);\n   android.util.Log.i("JarvisExactLab","GOAL_ALTERNATIVE=PASS");'),
('testLocalRecovery(c);','testLocalRecovery(c);\n   android.util.Log.i("JarvisExactLab","LOCAL_RECOVERY=PASS");')
]: replace(old,new)
# Trace the precise blocking substep of automatic alternative selection.
a=s.index(' private void testAutomaticAlternative(Context c)')
b=s.index(' private void testLocalRecovery(Context c)',a)
part=s[a:b]
def mark(old,new):
    global part
    assert part.count(old)==1,old
    part=part.replace(old,new,1)
mark('  Activity first=startActivitySync(', '  android.util.Log.i("JarvisExactLab","ALT_ACTIVITY_START");\n  Activity first=startActivitySync(')
mark('  String previous=PhoneGoalService.lastProject(c);','  android.util.Log.i("JarvisExactLab","ALT_ACTIVITY_STARTED");\n  String previous=PhoneGoalService.lastProject(c);')
mark('  runOnMainSync(()->{PhoneGoalService.launchProject((PhoneGoalActivity)first,original);first.finish();});','  android.util.Log.i("JarvisExactLab","ALT_LAUNCH_START");\n  runOnMainSync(()->{PhoneGoalService.launchProject((PhoneGoalActivity)first,original);first.finish();});\n  android.util.Log.i("JarvisExactLab","ALT_LAUNCH_RETURNED");')
mark('  String selected=PhoneGoalService.lastProject(c);','  android.util.Log.i("JarvisExactLab","ALT_SERVICE_COMPLETED");\n  String selected=PhoneGoalService.lastProject(c);')
# Watchdog runs only in this disposable test process and records stack locations,
# not thread-local values, credentials or real user information.
part=part.replace('  String cases=', '''  final Thread testThread=Thread.currentThread();
  final Thread mainThread=android.os.Looper.getMainLooper().getThread();
  final java.util.concurrent.atomic.AtomicBoolean done=new java.util.concurrent.atomic.AtomicBoolean(false);
  Thread watchdog=new Thread(()->{
   for(int i=0;i<6&&!done.get();i++){
    try{Thread.sleep(10000);}catch(InterruptedException e){return;}
    if(done.get())return;
    for(Thread t:new Thread[]{testThread,mainThread}){
     android.util.Log.i("JarvisExactLab","ALT_WATCHDOG "+t.getName()+" "+t.getState());
     for(StackTraceElement frame:t.getStackTrace())android.util.Log.i("JarvisExactLab","  "+frame);
    }
   }
  },"lab-alt-watchdog");
  watchdog.setDaemon(true);watchdog.start();
  try{
  String cases=''',1)
end=part.rfind(' }')
assert end>=0
part=part[:end]+'  }finally{done.set(true);watchdog.interrupt();}\n'+part[end:]
s=s[:a]+part+s[b:]
replace('   testInstalledUpdateIdentity(c);','   android.util.Log.i("JarvisExactLab","UPDATE_IDENTITY_START");\n   testInstalledUpdateIdentity(c);\n   android.util.Log.i("JarvisExactLab","UPDATE_IDENTITY=PASS");')
replace('   String preflight=ReleasePreflight.run(c,()->true,x->{});','   android.util.Log.i("JarvisExactLab","PREFLIGHT_START");\n   final long preflightDeadline=android.os.SystemClock.elapsedRealtime()+90000L;\n   String preflight=ReleasePreflight.run(c,()->android.os.SystemClock.elapsedRealtime()<preflightDeadline,x->android.util.Log.i("JarvisExactLab","PREFLIGHT "+x));\n   android.util.Log.i("JarvisExactLab","PREFLIGHT_RUN_RETURNED");')
replace('   if(ReleaseCompletionPlan.ITEMS.size()!=12||!preflight.equals(ReleasePreflight.previous(c))','   android.util.Log.i("JarvisExactLab","PREFLIGHT_RECEIPT_READ_START");\n   if(ReleaseCompletionPlan.ITEMS.size()!=12||!preflight.equals(ReleasePreflight.previous(c))')
replace('   out.putString("stream","\\nUNIFIED_ANDROID_RELEASE_PREFLIGHT=PASS','   android.util.Log.i("JarvisExactLab","PREFLIGHT_RECEIPT=PASS");\n   out.putString("stream","\\nUNIFIED_ANDROID_RELEASE_PREFLIGHT=PASS')
replace('   finish(Activity.RESULT_OK,out);','   android.util.Log.i("JarvisExactLab","ALL_ASSERTIONS_PASSED");\n   finish(Activity.RESULT_OK,out);')
p.write_text(s)
PY
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" --channel=3 'platforms;android-37.2'
(cd "$LAB_SRC/unified-shell"; bash "$LAB_SRC/scripts/gradle_maven_retry.sh" :app:assembleDebugAndroidTest)
HARNESS="$LAB_SRC/unified-shell/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
test -f "$HARNESS"
"$TOOLS/zipalign" -f -P 16 4 "$HARNESS" "$TMP/harness-aligned.apk"
"$TOOLS/apksigner" sign --ks "$TMP/lab.p12" --ks-key-alias lab --ks-pass pass:lab-only-123 --key-pass pass:lab-only-123 --out "$TMP/harness.apk" "$TMP/harness-aligned.apk"
"$TOOLS/apksigner" verify "$TMP/harness.apk"
timeout 120s adb -s "$SERIAL" install --no-incremental "$TMP/harness.apk" | tee "$OUT/harness-install.txt"
if grep -qi "Performing Incremental Install" "$OUT/harness-install.txt"; then echo "BLOCKED: unexpected incremental harness install"; exit 6; fi
# Pre-grant only notification permission to the already-consented test app.
a shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS
a shell am force-stop "$PKG"
echo STAGE_INSTRUMENTATION_RUN_START
# Preserve stage markers even if instrumentation never returns.
timeout 315s adb -s "$SERIAL" logcat -s JarvisExactLab:I '*:S' > "$OUT/exact-checkpoints-live.txt" 2>&1 &
LOGGER=$!
set +e
timeout 300s adb -s "$SERIAL" shell am instrument -w -r "$PKG.test/com.amin.v15.tunnelreview.UnifiedInstrumentation" | tee "$OUT/exact-instrumentation.txt"
rc=${PIPESTATUS[0]}
set -e
kill "$LOGGER" 2>/dev/null || true
a logcat -d -s JarvisExactLab:I '*:S' > "$OUT/exact-checkpoints.txt" || true
a logcat -d -b crash > "$OUT/instrumentation-crash.txt" || true
cat "$OUT/exact-checkpoints-live.txt"
printf '%s\n' "$rc" > "$OUT/instrumentation-exit.txt"
[[ "$rc" == 0 ]] || { echo "BLOCKED: instrumentation failed or exceeded 300 seconds"; exit 5; }
grep -F UNIFIED_ANDROID_BUILTIN_EXTENSION_LOAD=PASS "$OUT/exact-instrumentation.txt"
for marker in DOWNLOAD_STREAM ORDINARY_CAPTURE_POLICY NATIVE_GECKO_BATTERY NONCE_RECEIPT CHAT_BOUND_PROBE_QUEUE REVOKE GOAL_SERVICE GOAL_PROJECT GOAL_JS_TEST GOAL_REVISION GOAL_AUTO_ALTERNATIVE GOAL_LOCAL_RECOVERY MONTHLY_MERCHANT_MIGRATION UPDATE_IDENTITY RELEASE_PREFLIGHT; do
  grep -F "UNIFIED_ANDROID_${marker}=PASS" "$OUT/exact-instrumentation.txt"
done
grep -F 'INSTRUMENTATION_CODE: -1' "$OUT/exact-instrumentation.txt"
! grep -F UNIFIED_ANDROID_FAILED "$OUT/exact-instrumentation.txt"
# Recheck exact payload after instrumentation; no target rebuild was installed.
a pull "$P" "$TMP/installed-after.apk" >/dev/null
cmp "$TMP/test.apk" "$TMP/installed-after.apk"
echo V28_PAYLOAD_INSTRUMENTATION=PASS | tee "$OUT/exact-payload-test.txt"
# This is intentionally NOT a full release acceptance receipt.
printf 'ANDROID_API=%s\n' "$LAB_API" > "$OUT/result.txt"
cat >> "$OUT/result.txt" <<'EOF'
V28_INSTALL_AND_HOME=PASS
ARM64_EXECUTION=translated on x86_64 emulator, not physical ARM64
OWNER_SIGNATURE=NOT_TESTED
LIVE_CHATGPT_ACCOUNT_BINDING=NOT_TESTED
LIVE_DOWNLOAD=NOT_TESTED
FULL_RELEASE_GATE=BLOCKED
EOF
cat "$OUT/result.txt"
