#!/usr/bin/env bash
set -euo pipefail
# Usage: ECJ=/path/ecj.jar ANDROID_SDK_DIR=/path/verified-sdk bash build-cloud.sh
: "${ECJ:?set ECJ jar path}"
: "${ANDROID_SDK_DIR:?set SDK path with platform/android-13 and tools/android-13}"
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"
D="$ROOT/.deps"; mkdir -p "$D"
fetch() { local u="$1" dest="$2" sha="$3"; if [ ! -f "$dest" ]; then curl --fail --location --proto '=https' --max-time 240 "$u" -o "$dest.tmp"; mv "$dest.tmp" "$dest"; fi; echo "$sha  $dest" | sha256sum -c; }
fetch 'https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-static-link-onnxruntime-2.0.4.aar' "$D/sherpa.aar" '0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087'
fetch 'https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx' "$D/speaker.onnx" '53cab20ba8f2eb2f6e2d89ecc18e88ef3222169b61b4419cbc13666744a4574b'
fetch 'https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-tiny.tar.bz2' "$D/whisper.tar.bz2" 'c46116994e539aa165266d96b325252728429c12535eb9d8b6a2b10f129e66b1'
fetch 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.1.21/kotlin-stdlib-2.1.21.jar' "$D/kotlin-stdlib.jar" '263bdc679e1f62012db7b091796279b6d71cf36f4797a98ff1ace05835f201c8'
mkdir -p "$D/sherpa" "$D/whisper"
unzip -qo "$D/sherpa.aar" classes.jar jni/arm64-v8a/libsherpa-onnx-jni.so -d "$D/sherpa"
tar -xjf "$D/whisper.tar.bz2" -C "$D/whisper" sherpa-onnx-whisper-tiny/tiny-encoder.int8.onnx sherpa-onnx-whisper-tiny/tiny-decoder.int8.onnx sherpa-onnx-whisper-tiny/tiny-tokens.txt
W="$D/whisper/sherpa-onnx-whisper-tiny"
echo "d24fb083ae3b1041fc24e97971d60e280c9342201fbb67b0ab428a8b4a51a434  $W/tiny-encoder.int8.onnx" | sha256sum -c
echo "d2fece8dd42771f1df975c6c0445770d0c292bf7547c2cae04a6c0cc57540925  $W/tiny-decoder.int8.onnx" | sha256sum -c
echo "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126  $W/tiny-tokens.txt" | sha256sum -c
# Correct pinned tokens SHA from exact manifest below.
OUT="$(mktemp -d "$ROOT/build-output.XXXXXX")"
mkdir -p "$OUT/tests" "$OUT/classes" "$OUT/dex" "$OUT/assets/models" "$OUT/pkg/lib/arm64-v8a"
SRC=app/src/main/java/com/amin/voiceassistant
AND="$ANDROID_SDK_DIR/platform/android-13/android.jar"; BT="$ANDROID_SDK_DIR/tools/android-13"
java -jar "$ECJ" -source 8 -target 8 -proc:none -d "$OUT/tests" "$SRC/Command.java" "$SRC/SpeakerMath.java" "$SRC/ScreenGate.java" "$SRC/RoutinePlan.java" "$SRC/SmsGate.java" "$SRC/VoiceFrameGate.java" "$SRC/AppNames.java" "$SRC/SetupFlow.java" "$SRC/VoiceDiagnostics.java" "$SRC/Conversation.java" "$SRC/VoiceRoute.java" tests/*.java
java -cp "$OUT/tests" com.amin.voiceassistant.owner.CommandTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.SpeakerMathTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.AdvancedTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.ListenTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.ChatVoiceTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.SetupFlowTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.VoiceDiagnosticsTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.ConversationTest
java -cp "$OUT/tests" com.amin.voiceassistant.owner.VoiceRouteTest
java -jar "$ECJ" -source 8 -target 8 -proc:none -classpath "$AND:$D/sherpa/classes.jar:$D/kotlin-stdlib.jar" -d "$OUT/classes" "$SRC"/*.java
cp "$D/speaker.onnx" "$W"/tiny-{encoder.int8.onnx,decoder.int8.onnx,tokens.txt} "$OUT/assets/models/"
cp "$D/sherpa/jni/arm64-v8a/libsherpa-onnx-jni.so" "$OUT/pkg/lib/arm64-v8a/"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$AND" --manifest app/src/main/AndroidManifest.xml -A "$OUT/assets" -o "$OUT/base.apk" "$OUT/res.zip"
mapfile -t classes < <(find "$OUT/classes" -name '*.class' -type f)
"$BT/d8" --min-api 26 --lib "$AND" --output "$OUT/dex" "${classes[@]}" "$D/sherpa/classes.jar" "$D/kotlin-stdlib.jar"
cp "$OUT"/dex/classes*.dex "$OUT/pkg/"
(cd "$OUT/pkg" && zip -q -r "$OUT/base.apk" .)
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/unsigned.apk"
sha256sum "$OUT/unsigned.apk"
echo "$OUT/unsigned.apk"
