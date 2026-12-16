// Source-level integration invariants. Does not replace physical Android acceptance.
const fs=require("node:fs"),path=require("node:path"),assert=require("node:assert/strict");
const read=p=>fs.readFileSync(path.join(__dirname,"..",p),"utf8");
const manifest=read("unified-shell/app/src/main/AndroidManifest.xml");
const main=read("app/src/main/java/com/amin/v15/tunnelreview/MainActivity.java");
const browser=read("gecko-shell/app/src/main/java/com/amin/jarvis/browserreview/BrowserActivity.java");
const gradle=read("unified-shell/app/build.gradle");
assert.match(manifest,/android:name="com\.amin\.jarvis\.browserreview\.BrowserActivity" android:exported="false"/);
assert.match(gradle,/applicationId 'com\.amin\.v15\.jarvisreview\.unified'/);
assert.equal((main.match(/setClassName\(this,"com\.amin\.jarvis\.browserreview\.BrowserActivity"\)\.addFlags\(Intent\.FLAG_ACTIVITY_REORDER_TO_FRONT\)/g)||[]).length,2);
assert.match(browser,/setClassName\(this,"com\.amin\.v15\.tunnelreview\.MainActivity"\)\.addFlags\(Intent\.FLAG_ACTIVITY_REORDER_TO_FRONT\)/);
assert.match(browser,/onNewIntent\(Intent intent\)\{super\.onNewIntent\(intent\);acceptInternalPairing\(intent\);setIntent\(intent\);\}/);
assert.match(browser,/incoming\.removeExtra\("jarvis\.internal\.pair_address"\);/);
assert.match(browser,/if\(!isUnified\(\)\|\|address==null\|\|!unlocked\(\)\)return;/);
assert.match(browser,/onPause\(\)\{active=false;stopWebMicrophone\(\);refreshCaptureProtection\(\);publishVisibility\(\);if\(!unlocked\(\)\)disconnect\(\)/);
assert.match(browser,/setPositiveButton\("اتصال"/);
console.log("UNIFIED_NAVIGATION_SOURCE_CONTRACT=PASS (source assertions only)");

assert.match(browser,/candidate\.source==MediaSource\.SOURCE_MICROPHONE/);
assert.match(browser,/callback\.grant\(\(MediaSource\)null,exact\)/);
assert.match(browser,/!captureAllowedUrl\(uri\)/);
assert.match(browser,/setPositiveButton\("اجازه همین گفتگو"/);
console.log("UNIFIED_MICROPHONE_SOURCE_CONTRACT=PASS (not a live voice test)");
