package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;

/** Real unified APK, native ARM-equivalent x86 binary, GeckoView and Android APIs.
 * Only an isolated disposable Android 13 emulator with synthetic pairing and no account. */
public final class UnifiedInstrumentation extends Instrumentation {
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 private void await(String name,long ms,BooleanSupplier ready)throws Exception{
  long end=SystemClock.elapsedRealtime()+ms;
  while(SystemClock.elapsedRealtime()<end){if(ready.getAsBoolean())return;Thread.sleep(150);}
  throw new AssertionError(name);
 }
 private View tagged(Activity a,String tag){return a.findViewById(android.R.id.content).findViewWithTag(tag);}
 private String label(Activity a,String tag){
  AtomicReference<String> result=new AtomicReference<>("");
  runOnMainSync(()->{View v=tagged(a,tag);if(v instanceof TextView t)result.set(t.getText().toString());});return result.get();
 }
 private void testSipArchive(Context c)throws Exception{
  java.nio.file.Path dir=java.nio.file.Files.createTempDirectory(c.getCacheDir().toPath(),"sip-archive-fixture-");
  try{
   byte[] audio=new byte[8044];
   java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(audio).order(java.nio.ByteOrder.LITTLE_ENDIAN);
   b.putInt(0x46464952).putInt(audio.length-8).putInt(0x45564157).putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1).putInt(8000).putInt(16000).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(8000);
   String id=java.util.UUID.randomUUID().toString();
   var item=new ForwardedInboxClient.Item(id,1700000000000L,0.5,audio.length,ForwardedInboxClient.sha(audio));
   ForwardedInboxClient.verifyWav(item,audio);
   byte[] trailing=java.util.Arrays.copyOf(audio,audio.length+1);
   java.nio.ByteBuffer.wrap(trailing).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(4,trailing.length-8);
   var malformed=new ForwardedInboxClient.Item(id,item.time(),0.5,trailing.length,ForwardedInboxClient.sha(trailing));
   try{ForwardedInboxClient.verifyWav(malformed,trailing);throw new AssertionError("unparsed WAV suffix");}catch(java.io.IOException expected){}
   java.nio.file.Files.write(dir.resolve("audio"),audio);
   JSONObject record=new JSONObject().put("source","forwarded_sip").put("consent","explicit_dtmf_1").put("consent_owner_attested",true).put("source_id",id).put("time",item.time()).put("bytes",item.bytes()).put("audio_sha256",item.sha());
   java.nio.file.Files.write(dir.resolve("record.json"),record.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
   ForwardedInboxClient.verifyExisting(item,dir.toFile(),()->true);
   try{ForwardedInboxClient.verifyExisting(item,dir.toFile(),()->false);throw new AssertionError("revoked archive accepted");}catch(java.io.IOException expected){}
   audio[44]=1;java.nio.file.Files.write(dir.resolve("audio"),audio);
   try{ForwardedInboxClient.verifyExisting(item,dir.toFile(),()->true);throw new AssertionError("corrupt duplicate accepted");}catch(java.io.IOException expected){}
   audio[44]=0;java.nio.file.Files.write(dir.resolve("audio"),audio);
   java.nio.file.Files.write(dir.resolve("record.json"),record.put("consent","missing").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
   try{ForwardedInboxClient.verifyExisting(item,dir.toFile(),()->true);throw new AssertionError("duplicate without consent accepted");}catch(java.io.IOException expected){}
  }finally{try(var files=java.nio.file.Files.walk(dir)){for(var p:files.sorted(java.util.Comparator.reverseOrder()).collect(java.util.stream.Collectors.toList()))java.nio.file.Files.deleteIfExists(p);}}
 }
 private void testMonthlyMerchant(Context c)throws Exception{
  // Disposable emulator only. Do not remove or migrate a physical customer's database.
  if(!c.getPackageName().endsWith(".emulatortest"))throw new SecurityException();
  String filename="jarvis-merchant-review.db";
  if(c.getDatabasePath(filename).exists())throw new AssertionError("fixture needs a fresh test database");
  long now=System.currentTimeMillis();
  String customer="00000000-0000-0000-0000-000000000001";
  try{
   try(android.database.sqlite.SQLiteDatabase db=c.openOrCreateDatabase(filename,Context.MODE_PRIVATE,null)){
    db.execSQL("CREATE TABLE customers(id TEXT PRIMARY KEY,mobile TEXT NOT NULL UNIQUE,name TEXT NOT NULL,source TEXT NOT NULL,created INTEGER NOT NULL,updates INTEGER NOT NULL DEFAULT 0 CHECK(updates IN(0,1)))");
    db.execSQL("CREATE TABLE quotes(id TEXT PRIMARY KEY,customer TEXT NOT NULL REFERENCES customers(id) ON DELETE CASCADE,model TEXT NOT NULL,rate INTEGER NOT NULL,amount INTEGER NOT NULL CHECK(amount=rate*7),created INTEGER NOT NULL,expires INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN('review_quote','receipt_claim','cancelled')),receipt TEXT)");
    db.execSQL("INSERT INTO customers VALUES(?,?,?,?,?,?)",new Object[]{customer,"+989000000001","fixture","direct",now-1000,0});
    db.execSQL("INSERT INTO quotes VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{"legacy",customer,"fixture",100000,700000,now-1000,now+60000,"receipt_claim","synthetic"});
    db.setVersion(1);
   }
   String fixture="{\"data\":[{\"symbol\":\"USDT\",\"coin_type\":\"COIN\",\"is_active\":true,\"is_buy_active\":true,\"price_buy\":\"270536.25\",\"price_sell\":\"268610\"}]}";
   var rate=AbanRateSource.parse(fixture,now);
   if(rate.amount()!=1082145L||!rate.toman().equals("270536.25"))throw new AssertionError("ask direction or Toman rounding");
   for(String invalid:new String[]{"{\"data\":[]} ",fixture.replace("270536.25","200000"),fixture.replace("\"is_active\":true","\"is_active\":false"),fixture.replace("\"price_buy\"","\"missing\"")}){
    try{AbanRateSource.parse(invalid,now);throw new AssertionError("invalid quote accepted");}catch(Exception expected){}
   }
   try(MerchantLedger ledger=new MerchantLedger(c)){
    String newId=ledger.quote(customer,"fixture",33,"arm64-v8a",true,rate);
    String address="0x"+"1".repeat(40);
    String usdt=ledger.projectQuote(customer,"fixture project",2,"usdt_bsc",address,null);
    String toman=ledger.projectQuote(customer,"fixture project",1,"toman","fixture payment instructions",rate);
    try(android.database.Cursor projects=ledger.projectQuotes(customer)){
     boolean crypto=false,local=false;while(projects.moveToNext()){
      if(usdt.equals(projects.getString(0)))crypto=projects.getInt(2)==2&&projects.getLong(3)==10&&address.equals(projects.getString(5))&&projects.isNull(6);
      if(toman.equals(projects.getString(0)))local=projects.getLong(3)==5&&projects.getLong(6)==1352682L&&projects.getLong(9)==27053625L;
     }
     if(!crypto||!local)throw new AssertionError("daily tariff or destination snapshot");
    }
    ledger.projectReceipt(usdt,"fixture_project_tx");
    try{ledger.receipt(newId,"fixture_project_tx");throw new AssertionError("receipt reused across services");}catch(IllegalStateException expected){}
    try{ledger.projectReceipt(toman,"synthetic");throw new AssertionError("legacy receipt reused");}catch(IllegalStateException expected){}
    try{ledger.projectQuote(customer,"fixture project",1,"toman","fixture",null);throw new AssertionError("missing rate");}catch(IllegalArgumentException expected){}
    try(android.database.Cursor rows=ledger.quotes(customer)){
     boolean old=false,monthly=false;
     while(rows.moveToNext()){
      if(rows.getString(0).equals("legacy"))old=rows.getLong(2)==700000L&&rows.getInt(5)==7&&rows.getInt(6)==365&&rows.getString(7).equals("legacy_manual")&&rows.getString(4).equals("receipt_claim");
      if(rows.getString(0).equals(newId))monthly=rows.getLong(2)==1082145L&&rows.getInt(5)==4&&rows.getInt(6)==30&&rows.getString(7).equals(MerchantRules.RATE_SOURCE)&&rows.getLong(8)==27053625L;
     }
     if(!old||!monthly)throw new AssertionError("merchant migration or new quote");
    }
    try{ledger.quote(customer,"fixture",33,"arm64-v8a",true,MerchantRules.observed("100000","99000",now-180000L));throw new AssertionError("stale quote accepted");}catch(IllegalArgumentException expected){}
    try{ledger.quote(customer,"fixture",33,"arm64-v8a",true,null);throw new AssertionError("missing quote accepted");}catch(IllegalArgumentException expected){}
   }
  }finally{c.deleteDatabase(filename);}
 }
 private void testProjectRevision(Context c)throws Exception{
  String cases="{\"cases\":[{\"args\":[2,3],\"expected\":5},{\"args\":[0,1],\"expected\":1}]}";
  String originalId=java.util.UUID.randomUUID().toString();
  var original=GoalProject.parse(originalId,"=== main.js ===\nfunction solve(a,b){return 0;}\n=== goal-tests.json ===\n"+cases,true);
  Activity first=startActivitySync(ProtectedReviewActivity.permittedIntent(c,PhoneGoalActivity.class,120000L).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  runOnMainSync(()->{PhoneGoalService.launchProject((PhoneGoalActivity)first,original);first.finish();});
  await("failed test project did not retain pending state",25000,()->{
   var pending=PhoneGoalService.pendingProject(c);
   return pending!=null&&pending.equals(original)&&!PhoneGoalService.active()&&PhoneGoalService.status().contains("failed");
  });
  if(originalId.equals(PhoneGoalService.lastProject(c)))throw new AssertionError("failed project marked complete");
  Activity edit=startActivitySync(ProtectedReviewActivity.permittedIntent(c,PhoneGoalActivity.class,120000L).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  AtomicReference<GoalProject.Spec> revision=new AtomicReference<>();
  AtomicReference<Exception> error=new AtomicReference<>();
  runOnMainSync(()->{
   try{
    var next=PhoneGoalService.revisePending((PhoneGoalActivity)edit,originalId,"function solve(a,b){return a+b;}");
    revision.set(next);
    if(!PhoneGoalService.recoverable(c)||!next.equals(PhoneGoalService.pendingProject(c)))throw new AssertionError("manual revision not durably recoverable");
    // Simulate interruption between approved revision save and service start.
    // Use the ordinary local recovery entry, not a new approval or remote call.
   }catch(Exception e){error.set(e);}finally{edit.finish();}
  });
  if(error.get()!=null)throw error.get();
  var next=revision.get();if(next==null||next.id().equals(originalId)||!GoalProject.fileText(next,"goal-tests.json").equals(cases))throw new AssertionError("revision changed acceptance cases");
  runOnMainSync(()->PhoneGoalService.recoverLocal(c));
  await("revised project not completed",25000,()->!PhoneGoalService.active()&&next.id().equals(PhoneGoalService.lastProject(c))&&PhoneGoalService.pendingProject(c)==null);
  if(!"passed 2/2".equals(PhoneGoalService.lastTestReceipt(c,next.id())))throw new AssertionError("missing test receipt");
  java.nio.file.Path base=new java.io.File(c.getFilesDir(),"goal-projects").toPath();
  String pin=PhoneGoalService.lastManifest(c,next.id());
  if(!pin.matches("[0-9a-f]{64}")||!GoalProject.review(base,next.id(),pin).contains("return a+b"))throw new AssertionError("missing completion pin");
  if(!new String(java.nio.file.Files.readAllBytes(base.resolve(originalId).resolve("main.js")),java.nio.charset.StandardCharsets.UTF_8).contains("return 0"))throw new AssertionError("prior source overwritten");
 }
 private void testAutomaticAlternative(Context c)throws Exception{
  String cases="{\"cases\":[{\"args\":[2,3],\"expected\":5},{\"args\":[0,1],\"expected\":1}]}";
  String originalId=java.util.UUID.randomUUID().toString();
  var original=GoalProject.parse(originalId,"=== main.js ===\nfunction solve(a,b){return 0;}\n=== main.alt1.js ===\nfunction solve(a,b){return a-b;}\n=== main.alt2.js ===\nfunction solve(a,b){return a+b;}\n=== goal-tests.json ===\n"+cases,true);
  Activity first=startActivitySync(ProtectedReviewActivity.permittedIntent(c,PhoneGoalActivity.class,120000L).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  String previous=PhoneGoalService.lastProject(c);
  runOnMainSync(()->{PhoneGoalService.launchProject((PhoneGoalActivity)first,original);first.finish();});
  await("automatic candidate revision failed",60000,()->!PhoneGoalService.active()&&PhoneGoalService.pendingProject(c)==null&&!PhoneGoalService.lastProject(c).equals(previous));
  String selected=PhoneGoalService.lastProject(c);
  if(selected.equals(originalId)||!"passed 2/2".equals(PhoneGoalService.lastTestReceipt(c,selected)))throw new AssertionError("automatic revision receipt");
  java.nio.file.Path base=new java.io.File(c.getFilesDir(),"goal-projects").toPath();
  if(!new String(java.nio.file.Files.readAllBytes(base.resolve(selected).resolve("main.js")),java.nio.charset.StandardCharsets.UTF_8).equals("function solve(a,b){return a+b;}"))throw new AssertionError("wrong candidate selected");
  if(!new String(java.nio.file.Files.readAllBytes(base.resolve(selected).resolve("goal-tests.json")),java.nio.charset.StandardCharsets.UTF_8).equals(cases))throw new AssertionError("acceptance cases changed");
  if(!new String(java.nio.file.Files.readAllBytes(base.resolve(originalId).resolve("main.js")),java.nio.charset.StandardCharsets.UTF_8).contains("return 0"))throw new AssertionError("original overwritten");
 }
 private void testLocalRecovery(Context c)throws Exception{
  // Exercise the real service recovery entry with a disposable private fixture.
  // This is not a physical reboot, force-stop bypass, or remote session recovery.
  String id=java.util.UUID.randomUUID().toString();
  var spec=GoalProject.parse(id,"=== README.md ===\nrecovered private project");
  var prefs=c.getSharedPreferences("jarvis_phone_goal",Context.MODE_PRIVATE);
  if(!prefs.edit().putString("pending_local_project",GoalProject.encode(spec)).putString("local_recovery_pin",GoalRecovery.pin(spec)).commit())throw new AssertionError("fixture checkpoint");
  if(!PhoneGoalService.recoverable(c))throw new AssertionError("valid recovery scope not recognized");
  var notification=getUiAutomation();
  notification.grantRuntimePermission(c.getPackageName(),android.Manifest.permission.POST_NOTIFICATIONS);
  runOnMainSync(()->PhoneGoalService.recoverLocal(c));
  await("local service recovery did not finish",25000,()->id.equals(PhoneGoalService.lastProject(c))&&PhoneGoalService.pendingProject(c)==null&&!PhoneGoalService.active());
  if(PhoneGoalService.recoverable(c))throw new AssertionError("completed goal restart still armed");
  var pending=GoalProject.parse(java.util.UUID.randomUUID().toString(),"=== README.md ===\nstopped");
  if(!prefs.edit().putString("pending_local_project",GoalProject.encode(pending)).putString("local_recovery_pin",GoalRecovery.pin(pending)).commit())throw new AssertionError("fixture checkpoint");
  runOnMainSync(()->PhoneGoalService.cancel(c));
  if(PhoneGoalService.recoverable(c)||!pending.equals(PhoneGoalService.pendingProject(c)))throw new AssertionError("stop must disarm while preserving pending spec");
  runOnMainSync(()->PhoneGoalService.recoverLocal(c));Thread.sleep(750);
  if(PhoneGoalService.active()||!pending.equals(PhoneGoalService.pendingProject(c)))throw new AssertionError("stopped goal restarted");
  prefs.edit().remove("pending_local_project").commit();
 }
 private void testInstalledUpdateIdentity(Context c)throws Exception{
  var current=UpdateIdentity.installed(c);
  var apk=new java.io.File(c.getApplicationInfo().sourceDir);
  var actual=UpdateIdentity.archive(c,apk);
  if(!current.equals(actual)||!current.signer().matches("[0-9a-f]{64}"))throw new AssertionError("installed APK identity readback");
  try{UpdateIdentity.validate(c,apk);throw new AssertionError("same version APK accepted");}catch(IllegalArgumentException expected){}
 }
 @Override public void onStart(){
  Bundle out=new Bundle();Activity main=null,web=null;
  try{
   Context c=getTargetContext();
   if(!c.getPackageName().equals("com.amin.v15.jarvisreview.unified.emulatortest")||Build.VERSION.SDK_INT!=33||!Build.SUPPORTED_ABIS[0].equals("x86_64"))throw new SecurityException("isolated API33 emulator required");
   if(!c.getSharedPreferences("jarvis_upgrade_fixture",Context.MODE_PRIVATE).getBoolean("previous_paired_v30",false))throw new AssertionError("previous APK profile not seeded");
   if(c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode()!=34L)throw new AssertionError("unexpected installed patch revision; expected 34");
   c.getSharedPreferences("jarvis_setup_entry",Context.MODE_PRIVATE).edit().putBoolean("offered",true).commit();
   main=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   final Activity owner=main;
   String token="a".repeat(64);
   runOnMainSync(()->owner.startForegroundService(new Intent(c,TunnelService.class).putExtra("id","").putExtra("key",token).putExtra("mode","local_ws").putExtra("minutes",10).putExtra("ordinary_diagnostics",true)));
   await("native listener not ready",20000,TunnelService::isReady);
   web=startActivitySync(new Intent().setClassName(c,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("jarvis.internal.pair_address","ws://127.0.0.1:18765/?token="+token));
   final Activity target=web;
   byte[] downloadFixture=new byte[]{0,1,2,127,-1};
   var downloadOut=new java.io.ByteArrayOutputStream();
   if(com.amin.jarvis.browserreview.BrowserActivity.copyDownload(new java.io.ByteArrayInputStream(downloadFixture),downloadOut,5)!=5||!java.util.Arrays.equals(downloadFixture,downloadOut.toByteArray()))throw new AssertionError("download byte mismatch");
   try{com.amin.jarvis.browserreview.BrowserActivity.copyDownload(new java.io.ByteArrayInputStream(downloadFixture),new java.io.ByteArrayOutputStream(),4);throw new AssertionError("oversized download accepted");}catch(java.io.IOException expected){}
   String safeName=com.amin.jarvis.browserreview.BrowserActivity.safeDownloadName("../private\\\\file.apk");
   if(safeName.contains("/")||safeName.contains("\\\\"))throw new AssertionError("unsafe download filename");
   // Download-only policy: query/fragment in official chat, same-origin Blob and strict complete response.
   String downloadScope=com.amin.jarvis.browserreview.BrowserActivity.downloadPageScope("https://chatgpt.com/c/fixture-one?model=test#reply");
   if(!"/c/fixture-one".equals(downloadScope)||com.amin.jarvis.browserreview.BrowserActivity.downloadPageScope("https://chatgpt.com.evil.invalid/c/fixture-one")!=null||com.amin.jarvis.browserreview.BrowserActivity.downloadPageScope("https://chatgpt.com/account?x=1")!=null)throw new AssertionError("download origin policy");
   if(!com.amin.jarvis.browserreview.BrowserActivity.downloadResponseAllowed("blob:https://chatgpt.com/12121212-1212-1212-1212-121212121212",0)||!com.amin.jarvis.browserreview.BrowserActivity.downloadResponseAllowed("https://example.invalid/file",200)||com.amin.jarvis.browserreview.BrowserActivity.downloadResponseAllowed("blob:https://evil.invalid/12121212-1212-1212-1212-121212121212",0)||com.amin.jarvis.browserreview.BrowserActivity.downloadResponseAllowed("https://example.invalid/file",206)||com.amin.jarvis.browserreview.BrowserActivity.downloadResponseAllowed("https://example.invalid/file",403))throw new AssertionError("download response policy");
   // Screenshot policy matrix: only owner-visible ordinary conversation controls, no secret input.
   for(int mask=0;mask<16;mask++){boolean a=(mask&1)!=0,b=(mask&2)!=0,u=(mask&4)!=0,s=(mask&8)!=0;
    if(com.amin.jarvis.browserreview.BrowserActivity.ordinaryCaptureAllowed(a,b,u,s)!=(mask==7))throw new AssertionError("capture policy "+mask);}
   runOnMainSync(()->{if((target.getWindow().getAttributes().flags&android.view.WindowManager.LayoutParams.FLAG_SECURE)==0)throw new AssertionError("non-conversation window not protected");});
   // Owner-authorized internal handoff must pair without copy, paste or a second local pairing prompt.
   await("simple home missing",5000,()->{AtomicReference<Boolean> found=new AtomicReference<>(false);runOnMainSync(()->found.set(tagged(owner,"jarvis-simple-connect")!=null&&tagged(owner,"jarvis-advanced")!=null));return found.get();});
   await("same-id built-in extension upgrade did not verify",45000,()->"0.1.19".equals(label(target,"jarvis-extension-version")));
   await("browser/real native listener not connected",25000,()->TunnelService.hasLocalPeer()&&label(target,"jarvis-bridge-status").contains("پل محلی آماده"));
   String nonce=RoundTripProbe.nonce(),id=JarvisQueue.publishLocalSelfTest(c.getFilesDir(),nonce);
   runOnMainSync(()->target.startActivity(new Intent().setClassName(c,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("jarvis.internal.self_test_id",id)));
   await("actual private queue reply not returned",45000,()->{
    JSONObject q=JarvisQueue.current(c.getFilesDir()),r=JarvisQueue.reply(c.getFilesDir(),q);
    return r!=null&&id.equals(r.optString("id"))&&nonce.equals(r.optString("text"));
   });
   JSONObject receipt=JarvisQueue.read(new java.io.File(c.getFilesDir(),DeviceActionBridge.RESULT));
   if(receipt==null||!id.equals(receipt.optString("id"))||!"battery".equals(receipt.optString("action"))||!"completed".equals(receipt.optString("state"))||!receipt.optString("text").equals(PhoneActions.battery(c)))throw new AssertionError("real Android battery receipt mismatch");
   // Verify the same-app binding actually creates a scoped challenge in the native queue.
   runOnMainSync(()->new GoalSessionReceiver().onReceive(c,new Intent("com.amin.jarvis.TASK_SESSION_BOUND").putExtra("conversation","/c/fixture-one")));
   JSONObject probeQ=JarvisQueue.current(c.getFilesDir());
   if(probeQ==null||!"connection_probe".equals(probeQ.optString("kind"))||!"/c/fixture-one".equals(probeQ.optString("conversation"))||!probeQ.optString("text").matches("[a-f0-9-]{36}")||JarvisQueue.reply(c.getFilesDir(),probeQ)!=null)throw new AssertionError("fresh bound connection challenge missing");
   // No old task may survive explicit revocation.
   runOnMainSync(()->{TunnelService.revokeOrdinaryDiagnostics();JarvisQueue.clear(c.getFilesDir());c.stopService(new Intent(c,TunnelService.class));});
   await("native service not stopped",10000,()->!TunnelService.active&&!TunnelService.hasLocalPeer());
   if(JarvisQueue.current(c.getFilesDir())!=null||TunnelService.recoveryAddress()!=null)throw new AssertionError("revocation incomplete");
   // Invoke the real button listeners; intercept only the navigation in the lab.
   runOnMainSync(()->tagged(target,"jarvis-disconnect").performClick());
   if(!label(target,"jarvis-apk-version").equals("نسخه برنامه: 0.1.33-unified-review"))throw new AssertionError("APK version label mismatch");
   AtomicReference<Intent> connectIntent=new AtomicReference<>();
   ActivityMonitor monitor=new ActivityMonitor(){
    @Override public ActivityResult onStartActivity(Intent intent){
     if(intent.getComponent()!=null&&MainActivity.class.getName().equals(intent.getComponent().getClassName())){
      connectIntent.set(new Intent(intent));return new ActivityResult(Activity.RESULT_CANCELED,null);
     }
     return null;
    }
   };
   addMonitor(monitor);
   try{
    runOnMainSync(()->{View v=tagged(target,"jarvis-toolbar-connect");if(v==null||!v.performClick())throw new AssertionError("toolbar click not handled");});
    Intent launched=connectIntent.get();
    if(launched==null||!c.getPackageName().equals(launched.getComponent().getPackageName())||!launched.getBooleanExtra("jarvis.internal.connect_requested",false))throw new AssertionError("toolbar did not request native owner authorization");
    connectIntent.set(null);
    runOnMainSync(()->{View v=tagged(target,"jarvis-pair");if(v==null||!v.performClick())throw new AssertionError("local connect click not handled");});
    launched=connectIntent.get();
    if(launched==null||!launched.getBooleanExtra("jarvis.internal.connect_requested",false))throw new AssertionError("empty local connect did not request native authorization");
   }finally{removeMonitor(monitor);}
   // Real native panel and focus handoff. No external account or secret fields.
   runOnMainSync(()->{
    View panel=tagged(target,"jarvis-tools-scroll");
    View menu=tagged(target,"jarvis-settings-menu");
    View gecko=tagged(target,"jarvis-web-input");
    if(panel==null||menu==null||gecko==null)throw new AssertionError("input controls missing");
    if(panel.getVisibility()!=View.VISIBLE)menu.performClick();
   });
   await("tools panel not bounded",5000,()->{
    AtomicReference<Boolean> ok=new AtomicReference<>(false);
    runOnMainSync(()->{View panel=tagged(target,"jarvis-tools-scroll"),gecko=tagged(target,"jarvis-web-input");ok.set(panel.getVisibility()==View.VISIBLE&&panel.getHeight()>0&&panel.getHeight()<=target.getResources().getDisplayMetrics().heightPixels/3&&gecko.getHeight()>0);});
    return ok.get();
   });
   runOnMainSync(()->tagged(target,"jarvis-return-chat").performClick());
   await("focus did not return to conversation",5000,()->{
    AtomicReference<Boolean> ok=new AtomicReference<>(false);
    runOnMainSync(()->ok.set(tagged(target,"jarvis-tools-scroll").getVisibility()==View.GONE&&tagged(target,"jarvis-web-input").hasFocus()));
    return ok.get();
   });
   // Exercise the new service from a genuine private activity on the isolated emulator.
   final Activity goal=startActivitySync(ProtectedReviewActivity.permittedIntent(c,PhoneGoalActivity.class,120000L).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   final var plan=OwnerRecipe.parse("BATTERY,STORAGE");
   runOnMainSync(()->{PhoneGoalService.launch((PhoneGoalActivity)goal,plan,false);goal.finish();});
   await("GOAL service did not finish after leaving activity",25000,()->{
    var cp=PhoneGoalService.checkpoint(c);return cp!=null&&cp.plan().equals(plan)&&cp.phase()==GoalCheckpoint.Phase.COMPLETE&&!PhoneGoalService.active();
   });
   var cp=PhoneGoalService.checkpoint(c);
   if(cp.verified().size()!=2||!cp.remaining().isEmpty()||!PhoneGoalService.detail(cp.id(),OwnerRecipe.Step.BATTERY).contains(PhoneActions.battery(c)))throw new AssertionError("GOAL evidence mismatch");
   final Activity projectActivity=startActivitySync(ProtectedReviewActivity.permittedIntent(c,PhoneGoalActivity.class,120000L).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   final var projectSpec=GoalProject.parse(java.util.UUID.randomUUID().toString(),"=== README.md ===\nAndroid local project\n=== main.py ===\nprint(123)");
   runOnMainSync(()->{PhoneGoalService.launchProject((PhoneGoalActivity)projectActivity,projectSpec);projectActivity.finish();});
   await("GOAL project service did not finish",25000,()->{
    java.io.File manifest=new java.io.File(c.getFilesDir(),"goal-projects/"+projectSpec.id()+"/manifest.sha256");
    return manifest.isFile()&&!PhoneGoalService.active()&&PhoneGoalService.pendingProject(c)==null;
   });
   java.io.File projectDir=new java.io.File(c.getFilesDir(),"goal-projects/"+projectSpec.id());
   if(!new String(java.nio.file.Files.readAllBytes(new java.io.File(projectDir,"main.py").toPath()),java.nio.charset.StandardCharsets.UTF_8).equals("print(123)"))throw new AssertionError("project file mismatch");
   // Actual script evaluation under an isolated UID, no host Java access.
   String cases="{\"cases\":[{\"args\":[2,3],\"expected\":5},{\"args\":[0,1],\"expected\":1}]}";
   var js=GoalJsTestClient.run(c,"function solve(a,b){return a+b;}",cases,()->true);
   if(!js.verified())throw new AssertionError("isolated JS evaluation not verified: "+js.summary());
   var wrong=GoalJsTestClient.run(c,"function solve(a,b){return 0;}",cases,()->true);
   if(wrong.verified()||!"failed".equals(wrong.state()))throw new AssertionError("incorrect result accepted");
   var denied=GoalJsTestClient.run(c,"function solve(a,b){return java.lang.System.getProperty('user.home');}",cases,()->true);
   if(denied.verified())throw new AssertionError("host Java access accepted");
   var syntax=GoalJsTestClient.run(c,"function solve( {",cases,()->true);
   if(!"failed".equals(syntax.state())||syntax.total()!=2||syntax.passed()!=0)throw new AssertionError("source syntax not repairable: "+syntax.summary());
   var missing=GoalJsTestClient.run(c,null,cases,()->true);
   if(!"failed".equals(missing.state())||missing.total()!=2)throw new AssertionError("missing source not repairable");
   var oversized=GoalJsTestClient.run(c,"x".repeat(65537),cases,()->true);
   if(!"failed".equals(oversized.state())||oversized.verified())throw new AssertionError("oversized source classification");
   var malformedSource=GoalJsTestClient.run(c,String.valueOf((char)0xd800),cases,()->true);
   if(!"failed".equals(malformedSource.state())||malformedSource.verified())throw new AssertionError("malformed source classification");
   var invalid=GoalJsTestClient.run(c,"function solve(){return 5;}","{\"cases\":[{\"args\":[],\"expected\":5},{\"args\":[]}]}",()->true);
   if(!"blocked".equals(invalid.state()))throw new AssertionError("invalid acceptance suite not held");
   testSipArchive(c);
   testMonthlyMerchant(c);
   testProjectRevision(c);
   testAutomaticAlternative(c);
   testLocalRecovery(c);
   testInstalledUpdateIdentity(c);
   String preflight=ReleasePreflight.run(c,()->true,x->{});
   var probes=new org.json.JSONObject(preflight).getJSONObject("probes");
   for(String probe:new String[]{"repair","files","privacy","tariff","identity"})if(!"VERIFIED".equals(probes.getJSONObject(probe).optString("state")))throw new AssertionError("preflight "+probe);
   if(ReleaseCompletionPlan.ITEMS.size()!=12||!preflight.equals(ReleasePreflight.previous(c))||!ReleasePreflight.render(preflight).contains("باقی‌مانده"))throw new AssertionError("preflight receipt or plan");
   out.putString("stream","\nUNIFIED_ANDROID_PANEL_FOCUS=PASS (native panel bounded and web focus restored; physical keyboard not tested)\nUNIFIED_ANDROID_TOOLBAR_CONNECT_ROUTE=PASS (actual button listener; native authorization intent intercepted only in lab; not live login)\nUNIFIED_ANDROID_RELEASE_PREFLIGHT=PASS (local probes only; 12 acceptance items remain open)\nUNIFIED_ANDROID_UPDATE_IDENTITY=PASS (actual installed archive; no install)\nUNIFIED_ANDROID_GOAL_LOCAL_RECOVERY=PASS (recovery entry, not reboot)\nUNIFIED_ANDROID_GOAL_AUTO_ALTERNATIVE=PASS\nUNIFIED_ANDROID_GOAL_REVISION=PASS\nUNIFIED_ANDROID_SIP_ARCHIVE_INTEGRITY=PASS (synthetic audio; no live call)\nUNIFIED_ANDROID_PROJECT_DAILY_QUOTES=PASS (synthetic rate and destination; actual SQLite)\nUNIFIED_ANDROID_MONTHLY_MERCHANT_MIGRATION=PASS (synthetic rate fixture; actual SQLite)\nUNIFIED_ANDROID_GOAL_REPAIR_CLASSIFICATION=PASS\nUNIFIED_ANDROID_GOAL_JS_TEST=PASS\nUNIFIED_ANDROID_GOAL_PROJECT=PASS\nUNIFIED_ANDROID_GOAL_SERVICE=PASS\nUNIFIED_ANDROID_BUILTIN_EXTENSION_UPGRADE=PASS\nUNIFIED_ANDROID_DOWNLOAD_STREAM=PASS (byte copy, limit, filename, origin and Blob status policy; live download not tested)\nUNIFIED_ANDROID_ORDINARY_CAPTURE_POLICY=PASS (policy matrix and non-conversation secure flag)\nUNIFIED_ANDROID_NATIVE_GECKO_BATTERY=PASS\nUNIFIED_ANDROID_NONCE_RECEIPT=PASS\nUNIFIED_ANDROID_CHAT_BOUND_PROBE_QUEUE=PASS (native queue only, real ChatGPT account pending)\nUNIFIED_ANDROID_REVOKE=PASS\nIsolated API33 x86_64 emulator; no physical phone, live account, call, or final signing.\n");
   finish(Activity.RESULT_OK,out);
  }catch(Throwable e){out.putString("stream","\nUNIFIED_ANDROID_FAILED: "+e.getClass().getName()+": "+e.getMessage()+"\n");finish(Activity.RESULT_CANCELED,out);}
  finally{if(web!=null){final Activity a=web;runOnMainSync(a::finish);}if(main!=null){final Activity a=main;runOnMainSync(a::finish);}}
 }
}
