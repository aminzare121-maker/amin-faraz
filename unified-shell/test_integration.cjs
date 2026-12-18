// Source-level integration invariants. Does not replace physical Android acceptance.
const fs=require("node:fs"),path=require("node:path"),assert=require("node:assert/strict");
const read=p=>fs.readFileSync(path.join(__dirname,"..",p),"utf8").replace(/\r\n/g,"\n");
const manifest=read("unified-shell/app/src/main/AndroidManifest.xml");
const main=read("app/src/main/java/com/amin/v15/tunnelreview/MainActivity.java");
const browser=read("gecko-shell/app/src/main/java/com/amin/jarvis/browserreview/BrowserActivity.java");
const gradle=read("unified-shell/app/build.gradle");
assert.match(manifest,/android:name="com\.amin\.jarvis\.browserreview\.BrowserActivity" android:exported="false"/);
assert.ok(gradle.includes("applicationId (isolated ? 'com.amin.v15.jarvisreview.unified' : 'com.amin.v15.jarvisreview.unified.owner31')"));
assert.equal((main.match(/setClassName\(this,"com\.amin\.jarvis\.browserreview\.BrowserActivity"\)\.addFlags\(Intent\.FLAG_ACTIVITY_REORDER_TO_FRONT\)/g)||[]).length,4);
assert.match(browser,/setClassName\(this,"com\.amin\.v15\.tunnelreview\.MainActivity"\)\.addFlags\(Intent\.FLAG_ACTIVITY_REORDER_TO_FRONT\)/);
assert.match(browser,/onNewIntent\(Intent intent\)\{super\.onNewIntent\(intent\);acceptInternalPairing\(intent\);acceptSelfTest\(intent\);setIntent\(intent\);\}/);
assert.match(browser,/incoming\.removeExtra\("jarvis\.internal\.pair_address"\);/);
assert.match(browser,/if\(!isUnified\(\)\|\|address==null\|\|!unlocked\(\)\)return;/);
assert.match(browser,/onPause\(\)\{active=false;cancelViewImage\(\);if\(!uploadPickerOpen\)cancelUpload\(\);stopWebMicrophone\(\);refreshCaptureProtection\(\);publishVisibility\(\);if\(!unlocked\(\)\)disconnect\(\)/);
assert.match(browser,/setPositiveButton\("اتصال"/);
console.log("UNIFIED_NAVIGATION_SOURCE_CONTRACT=PASS (source assertions only)");

assert.match(browser,/candidate\.source==MediaSource\.SOURCE_MICROPHONE/);
assert.match(browser,/callback\.grant\(\(MediaSource\)null,exact\)/);
assert.match(browser,/!captureAllowedUrl\(uri\)/);
assert.match(browser,/setPositiveButton\("اجازه همین گفتگو"/);
console.log("UNIFIED_MICROPHONE_SOURCE_CONTRACT=PASS (not a live voice test)");

assert.match(browser,/setTitle\("اجازه جداگانه خروج فایل از گوشی"\)/);
assert.match(browser,/setPositiveButton\("اجازه ارسال همین فایل‌ها"/);
assert.match(browser,/if\(!uploadAllowed\(generation\)\|\|!java\.util\.Arrays\.equals\(exact,pendingUpload\)\)/);
assert.match(browser,/uploadGeneration\+\+;pendingUpload=null;uploadConsent=null;filePrompt=null;fileResult=null;filePage=null/);
assert.match(browser,/timer\.postDelayed\(uploadExpiry,120000L\)/);
assert.equal((browser.match(/prompt\.confirm\(getApplicationContext\(\),exact\)/g)||[]).length,1);
console.log("FILE_EGRESS_EXPLICIT_CONSENT_SOURCE_CONTRACT=PASS (source assertions; device test required)");

assert.match(main,/publishLocalSelfTest\(getFilesDir\(\),nonce\)/);
assert.match(browser,/put\("op","local_self_test"\)/);
assert.match(main,/localProbe\.taskId\(\)\.equals\(a\.optString\("id"\)\)/);
console.log("LOCAL_SELF_TEST_SOURCE_CONTRACT=PASS");

const diagImage=read("app/src/main/java/com/amin/v15/tunnelreview/DiagnosticImageActivity.java");
const diagProvider=read("app/src/main/java/com/amin/v15/tunnelreview/DiagnosticImageProvider.java");
assert.match(diagImage,/card\.draw\(new Canvas\(image\)\)/);
assert.doesNotMatch(diagImage,/MediaProjection|takeScreenshot|AccessibilityService|PixelCopy/);
assert.match(diagImage,/setPositiveButton\("اجازه تحویل همین تصویر"/);
assert.match(diagImage,/if\(!allowed\(\)\|\|png!=exact\)return/);
assert.match(diagProvider,/exact=image\.clone\(\);revoke\(\)/);
assert.match(diagProvider,/getPackageUid\("com.openai.chatgpt",0\)/);
assert.match(manifest,/android:name="\.DiagnosticImageProvider"[^>]+android:exported="false" android:grantUriPermissions="true"/);
console.log("DIAGNOSTIC_IMAGE_SCOPE_SOURCE_CONTRACT=PASS (not device runtime)");

assert.match(browser,/view\.capturePixels\(\)\.accept/);
assert.match(browser,/conversationPath\(page\)!=null&&!webMicGranted&&filePrompt==null/);
assert.match(browser,/if\(!viewImageAllowed\(ticket,page\)\|\|viewImageBytes!=exact\)/);
assert.match(browser,/setTitle\("پیش‌نمایش واقعی گفتگوی جارویس"\)/);
assert.match(browser,/onPageStart\(GeckoSession source,String url\)\{cancelViewImage\(\)/);
assert.doesNotMatch(browser,/MediaProjection|takeScreenshot\(|takeScreenshotOfWindow\(/);
assert.match(manifest,/android:name="com\.amin\.jarvis\.browserreview\.BrowserImageProvider"[^>]+android:exported="false" android:grantUriPermissions="true"/);
console.log("BROWSER_SURFACE_IMAGE_SCOPE=PASS (source assertions; runtime required)");

const tunnel=read("app/src/main/java/com/amin/v15/tunnelreview/TunnelService.java");
assert.match(tunnel,/revokeOrdinaryDiagnostics\(\)\{ordinaryDiagnostics=false;localPairToken=null;\}/);
assert.match(tunnel,/AMIN_LOCAL_PEER_DISCONNECTED"\)\&\&local\)\{localPeerConnected=false;if\(!stopping&&unlocked\(\)&&ordinaryDiagnosticsEnabled\(\)\)JarvisQueue.clearOnPeerLoss\(getFilesDir\(\)\)/);
assert.match(main,/!address.equals\(TunnelService.recoveryAddress\(\)\)/);
console.log("LOCAL_RECONNECT_REVOKES_STALE_TASK=PASS (source assertions)");

const goalService=read("app/src/main/java/com/amin/v15/tunnelreview/PhoneGoalService.java");
const goalQueue=read("app/src/main/java/com/amin/v15/tunnelreview/JarvisQueue.java");
const goalNative=read("native/device_action.go");
assert.match(goalService,/GoalProject\.parse\(id,reply\.optString\("text"\),testJs\)/);
assert.match(goalQueue,/publishKind\(dir,message,"goal_project",300000L\)/);
assert.ok(goalNative.includes('return kind=="task"||((kind=="local_self_test"||kind=="connection_probe")&&action=="battery")'));
assert.doesNotMatch(goalService,/MAX_MS|elapsedRealtime\(\)<deadline/);
console.log("GOAL_PLANNER_REPLY_ONLY_SOURCE_CONTRACT=PASS");

assert.match(manifest,/android:name="\.GoalJsTestService" android:exported="false" android:isolatedProcess="true"/);
assert.match(goalService,/permitted\(\)&&materialized&&\(!spec\.testJs\(\)\|\|tests!=null&&tests\.verified\(\)\)/);
console.log("GOAL_JS_SCOPE_SOURCE_ASSERTIONS=PASS");

assert.match(goalService,/if\(!localOnly\)\{pause\(/);
assert.match(goalService,/JarvisQueue\.clearGoalProject\(getFilesDir\(\),id\);planningRequest=null;remoteRoot=id;repairRound=java\.math\.BigInteger\.ZERO;enterLocalOnly\(\)/);
assert.match(manifest,/android:name="android.permission.WAKE_LOCK"/);
console.log("LOCAL_ONLY_PROJECT_SCREEN_OFF_SCOPE=PASS (source assertions)");

assert.match(goalService,/GoalProject\.repairedFromReply\(spec,UUID\.randomUUID\(\)\.toString\(\),raw\)/);
assert.ok(goalService.includes('remoteRoot+"|"+repairRound+"|"+result.passed()+"|"+result.total()'));
assert.ok(goalService.includes('GoalRevisionLoop.run(initial,this::permitted,this::executeProjectStep)'));
assert.doesNotMatch(goalService,/repairRound\s*(?:>=|==|>|<=)/);

console.log("GOAL_REPAIR_COUNTS_ONLY_SOURCE=PASS");

assert.ok(goalService.includes('GoalRecovery.Plan.create(id,path,objective)'));
assert.ok(goalService.includes('plan.matches(objective,path)'));
assert.ok(goalQueue.includes('publishBoundPlan'));
console.log("GOAL_INITIAL_PLAN_RECOVERY_SCOPE=PASS (source assertions)");

assert.match(main,/jarvis-simple-connect/);
assert.match(main,/if\(simpleMode\)\{awaitLocalBrowser\(address,/);
assert.match(browser,/pendingPairAddress=address;pairAttempts=0/);
assert.match(browser,/tryInternalPairing\(\)/);
assert.match(browser,/pendingPairAddress=null;localReady=false/);
console.log("JARVIS_SIMPLE_INTERNAL_HANDOFF_SOURCE=PASS");

assert.match(manifest,/android:label="JARVIS AMIN"/);
assert.ok(main.includes('heading.setText("JARVIS AMIN")'));
assert.ok(browser.includes('brand.setText("JARVIS AMIN")'));
assert.ok(browser.includes('origin.setText("https://chatgpt.com")'));
const brandedContent=read("gecko-shell/app/src/main/assets/jarvis/content.js");
assert.ok(brandedContent.includes('location.origin!=="https://chatgpt.com"'));
assert.ok(brandedContent.includes('||!uiComposer())return;'));
assert.ok(brandedContent.includes('node.textContent.trim()==="ChatGPT"'));
console.log("JARVIS_AMIN_BRAND_AND_ORIGIN_CONTRACT=PASS");

assert.ok(browser.includes('boolean show=expanded||!captureSafePage;'));
assert.ok(browser.includes('shellToolbar.setVisibility(mode)'));
assert.ok(browser.includes('root.addView(view,new LinearLayout.LayoutParams(-1,0,1))'));
assert.ok(browser.includes('onBackPressed()'));
assert.ok(brandedContent.includes('node.firstChild.nodeValue="JARVIS AMIN"'));
console.log("JARVIS_ORIGINAL_WEB_VIEWPORT_AND_LABEL_ONLY=PASS (source assertions)");

assert.ok(brandedContent.includes('entry.id="jarvis-amin-plugin-entry"'));
assert.ok(brandedContent.includes('entry.textContent="افزونه جارویس"'));
assert.ok(brandedContent.includes('anchor.insertAdjacentElement("afterend",entry)'));
assert.ok(brandedContent.includes('if(!e.isTrusted||!ordinaryPage())return;'));
assert.ok(brandedContent.includes('entry?.remove();entry=null;if(!keepPanel)hideControls();return;'));
const pluginBackground=read("gecko-shell/app/src/main/assets/jarvis/background.js");
assert.ok(pluginBackground.includes('if(sender.frameId!==0||!nativeVisible||!native)return {ok:false};'));
assert.ok(browser.includes('if("open_native_tools".equals(s))'));
console.log("JARVIS_SINGLE_PLUGIN_ENTRY_AND_LOCAL_MENU_SCOPE=PASS (source assertions)");

const currentExtension=JSON.parse(read("gecko-shell/app/src/main/assets/jarvis/manifest.json"));
const previousExtension=JSON.parse(read("unified-shell/fixtures/previous-extension/jarvis-old/manifest.json"));
assert.equal(currentExtension.version,"0.1.10");assert.equal(previousExtension.version,"0.1.2");
assert.equal(currentExtension.browser_specific_settings.gecko.id,previousExtension.browser_specific_settings.gecko.id);
assert.ok(browser.includes('!EXT_VERSION.equals(ext.metaData.version)'));
assert.ok(browser.includes('boolean fallback=false;'));
assert.ok(main.includes('simple_offered_v22'));
assert.ok(brandedContent.includes('op:"page_ui_ready"'));
console.log("JARVIS_UPGRADE_VERSION_AND_FALLBACK_CONTRACT=PASS (source assertions)");

assert.ok(browser.includes('int width=fallback?android.view.ViewGroup.LayoutParams.WRAP_CONTENT'));
assert.ok(brandedContent.includes('["بپرس از ChatGPT","از JARVIS AMIN بپرس"]'));
console.log("JARVIS_FALLBACK_LABEL_AND_COMPOSER_BRAND_SOURCE=PASS");

assert.ok(brandedContent.includes('if(tickRunning)return;'));
assert.ok(brandedContent.includes('key!==uiReceipt||performance.now()-uiReceiptAt>=10000'));
console.log("JARVIS_NO_OVERLAPPING_TICKS_OR_REPEATED_UI_REFRESH=PASS");

assert.ok(browser.includes("return foreground&&conversation&&unlocked&&!sensitive;"));
assert.ok(browser.includes("pairing.hasFocus()||pairing.length()>0"));
assert.ok(browser.includes("pairing.addTextChangedListener"));
assert.ok(browser.includes("captureSafePage&&captureAllowedUrl(pageUrl)&&controls!=null"));
console.log("JARVIS_ORDINARY_PANEL_CAPTURE_POLICY_SOURCE=PASS");

assert.ok(browser.includes("onExternalResponse(GeckoSession source,WebResponse response)"));
assert.ok(browser.includes("Intent.ACTION_CREATE_DOCUMENT"));
assert.ok(browser.includes("DownloadTransfer.saveReceipt(response.body,"));
assert.ok(browser.includes("DownloadTransfer.verifySaved("));
assert.ok(browser.includes("ticket==downloadGeneration&&unlocked()"));
assert.ok(browser.includes("closeDownload(response)"));
console.log("JARVIS_OWNER_DOWNLOAD_SOURCE_CONTRACT=PASS (live website test required)");

assert.ok(browser.includes("openInitialPage(view);"));
assert.ok(browser.includes("session.open(runtime);view.setSession(session);session.loadUri"));
assert.ok(browser.includes("WebExtension.Port previous=port;port=p;"));
assert.ok(!browser.includes("if(port!=null)port.disconnect();port=p;"));
assert.ok(pluginBackground.includes("nativeRetry===null&&nativeAttempts<12"));
assert.ok(pluginBackground.includes("nativeRetry=setTimeout(connectNative,1500)"));
assert.ok(browser.indexOf("p.setDelegate(new WebExtension.PortDelegate()")<browser.indexOf("publishVisibility();\n      tryInternalPairing();"));
assert.ok(brandedContent.includes("window.addEventListener(\"pageshow\",()=>{pageActive=true;startTimers();})"));
assert.ok(brandedContent.includes("pageActive=false;scopeGeneration++"));
assert.ok(brandedContent.includes("if(ticket!==scopeGeneration)"));
assert.ok(brandedContent.includes("uiTimer=setInterval(refreshUi,800)"));
assert.ok(pluginBackground.includes("nativeAttempts=0;nativeVisible"));
assert.ok(browser.includes("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+"));
console.log("JARVIS_BOOT_ORDER_NO_STRIP_UI_RECOVERY_SOURCE=PASS (owner phone proof pending)");

assert.ok(brandedContent.includes('op:"open_native_connection"'));
assert.ok(browser.includes('"com.amin.jarvis.TASK_SESSION_BOUND"'));
assert.ok(pluginBackground.includes('current.kind==="connection_probe"'));
console.log("JARVIS_CHAT_BOUND_CONNECTION_PROBE_SOURCE=PASS (live phone pending)");

assert.ok(browser.includes("downloadPageScope(pageUrl)"));
assert.ok(browser.includes("downloadResponseAllowed(response.uri,response.statusCode)"));
assert.ok(browser.includes("jarvis-download-status"));
console.log("JARVIS_DOWNLOAD_POLICY_AND_STAGE_REPORT=PASS (not a live ChatGPT file download)");

assert.ok(brandedContent.includes("controlsTimer=setInterval(pollConnectionControls,500)"));
assert.ok(pluginBackground.includes("browser.tabs.sendMessage(exact[0].id"));
console.log("JARVIS_CONTROL_POLL_INDEPENDENT_OF_DEVICE_RPC_SOURCE=PASS");

// Optional API confirmation is one-use and is revoked before a screen exit.
const optionalApiConfirmation=fs.readFileSync(path.join(__dirname,"../app/src/main/java/com/amin/v15/tunnelreview/ApiAssistantActivity.java"),"utf8").replace(/\r\n/g,"\n");
assert.ok(optionalApiConfirmation.includes("confirmation.begin(approval,allowed()&&inFlight==null"));
assert.ok(optionalApiConfirmation.includes("confirmation.finish(approval)"));
assert.ok(optionalApiConfirmation.includes("generation++;confirmation.revoke()"));
console.log("OPTIONAL_API_SINGLE_USE_APPROVAL=PASS (source assertions; no live API)");

// Download-to-update route never treats a browser-provided digest as a signer proof.
const directDownloadUpdate=fs.readFileSync(path.join(__dirname,"../app/src/main/java/com/amin/v15/tunnelreview/DownloadUpdateEntryActivity.java"),"utf8").replace(/\r\n/g,"\n");
const directUpdateActivity=fs.readFileSync(path.join(__dirname,"../app/src/main/java/com/amin/v15/tunnelreview/UpdateApkActivity.java"),"utf8").replace(/\r\n/g,"\n");
assert.ok(directDownloadUpdate.includes("pending=null;return exact.valid()?exact:null"));
assert.ok(directUpdateActivity.includes("expectedHash!=null&&!expectedHash.equals(sha)"));
assert.ok(directUpdateActivity.includes("UpdateIdentity.validate(this,staged)"));
console.log("DOWNLOAD_TO_VERIFIED_UPDATE_ROUTE=PASS (source assertions; no live download or install)");
