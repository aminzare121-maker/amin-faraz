#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/src"
D="$ROOT/deps"; M="$ROOT/models"; A="$ROOT/src/app/src/main/assets/semantic"
: "${ECJ:=$D/ecj.jar}" "${ANDROID_SDK_DIR:=$D}"
AND="$ANDROID_SDK_DIR/platform/android-13/android.jar"; BT="$ANDROID_SDK_DIR/bt/android-13"
SRC=app/src/main/java/com/amin/voiceassistant
OUT="$(mktemp -d "$ROOT/build-result.XXXXXX")"
mkdir -p "$OUT"/{classes,tests,dex,pkg/assets/models,pkg/assets/semantic,pkg/lib/arm64-v8a}
check(){ echo "$1  $2" | sha256sum -c; }
check 0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087 "$D/sherpa.aar"
check 263bdc679e1f62012db7b091796279b6d71cf36f4797a98ff1ace05835f201c8 "$D/kotlin.jar"
check 04a4617a9c797cf49225595e45b5546081cb34c86ac817581141577d3b7dbfe2 "$D/ort.aar"
(cd "$ROOT"; sha256sum -c research/model-hashes.txt)
java -jar "$ECJ" -source 8 -target 8 -proc:none -d "$OUT/tests" "$SRC/Command.java" "$SRC/SpeakerMath.java" "$SRC/ScreenGate.java" "$SRC/RoutinePlan.java" "$SRC/SmsGate.java" "$SRC/VoiceFrameGate.java" "$SRC/AppNames.java" "$SRC/SetupFlow.java" "$SRC/VoiceDiagnostics.java" "$SRC/Conversation.java" "$SRC/VoiceRoute.java" "$SRC/PersianTokenizer.java" "$SRC/SemanticRank.java" "$SRC/CorrectionPolicy.java" "$SRC/SpeechTextGate.java" "$SRC/BridgeProbePolicy.java" "$SRC/UiUpdatePolicy.java" "$SRC/SpeechContextBuffer.java" "$SRC/RemoteArmPolicy.java" "$SRC/FastDocParser.java" "$SRC/DotWakePolicy.java" tests/*.java
for c in CommandTest SpeakerMathTest AdvancedTest ListenTest ChatVoiceTest SetupFlowTest VoiceDiagnosticsTest ConversationTest VoiceRouteTest CorrectionPolicyTest SpeechTextGateTest SharedRepositoryTest BridgeProbePolicyTest UiUpdatePolicyTest ScreenOwnerTest SpeechContextTest RemoteArmPolicyTest FastDocParserTest DotWakePolicyTest; do java -cp "$OUT/tests" com.amin.voiceassistant.owner."$c"; done
java -cp "$OUT/tests" com.amin.voiceassistant.owner.PersianTokenizerTest "$A/vocab.tsv" "$ROOT/research/semantic-tokenizer-fixtures.tsv"
java -cp "$OUT/tests" com.amin.voiceassistant.owner.SemanticRankTest "$A/bank.tsv" "$ROOT/research/semantic-rank-fixtures.tsv"
java -jar "$ECJ" -source 8 -target 8 -proc:none -classpath "$AND:$D/sherpa/classes.jar:$D/kotlin.jar:$D/ort/classes.jar" -d "$OUT/classes" "$SRC"/*.java
cp "$M/selected"/fa-{encoder.int8.onnx,decoder.int8.onnx,tokens.txt} "$M/speaker.onnx" "$M/vad/silero_vad.onnx" "$OUT/pkg/assets/models/"
cp "$ROOT/private-owner-config/owner-shared-repository.txt" "$ROOT/private-owner-config/owner-shared-mailbox.txt" "$OUT/pkg/assets/"
cp "$A"/{vocab,bank}.tsv "$A/NOTICE.txt" "$A/APACHE-2.0.txt" "$A/WHISPER-MIT.txt" "$M/semantic/model_qint8_arm64.onnx" "$OUT/pkg/assets/semantic/"
cp "$D/sherpa/jni/arm64-v8a/libsherpa-onnx-jni.so" "$D/ort/jni/arm64-v8a/"*.so "$OUT/pkg/lib/arm64-v8a/"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$AND" --manifest app/src/main/AndroidManifest.xml -o "$OUT/base.apk" "$OUT/res.zip"
mapfile -t classes < <(find "$OUT/classes" -name '*.class' -type f)
"$BT/d8" --min-api 26 --lib "$AND" --output "$OUT/dex" "${classes[@]}" "$D/sherpa/classes.jar" "$D/kotlin.jar" "$D/ort/classes.jar"
cp "$OUT"/dex/classes*.dex "$OUT/pkg/"
(cd "$OUT/pkg" && zip -q -1 -r "$OUT/base.apk" .)
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/unsigned.apk"
sha256sum "$OUT/unsigned.apk"; echo "$OUT/unsigned.apk"
