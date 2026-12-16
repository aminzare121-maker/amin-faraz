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
 @Override public void onStart(){
  Bundle out=new Bundle();Activity main=null,web=null;
  try{
   Context c=getTargetContext();
   if(!c.getPackageName().equals("com.amin.v15.jarvisreview.unified.emulatortest")||Build.VERSION.SDK_INT!=33||!Build.SUPPORTED_ABIS[0].equals("x86_64"))throw new SecurityException("isolated API33 emulator required");
   c.getSharedPreferences("jarvis_setup_entry",Context.MODE_PRIVATE).edit().putBoolean("offered",true).commit();
   main=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   final Activity owner=main;
   String token="a".repeat(64);
   runOnMainSync(()->owner.startForegroundService(new Intent(c,TunnelService.class).putExtra("id","").putExtra("key",token).putExtra("mode","local_ws").putExtra("minutes",10).putExtra("ordinary_diagnostics",true)));
   await("native listener not ready",20000,TunnelService::isReady);
   web=startActivitySync(new Intent().setClassName(c,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("jarvis.internal.pair_address","ws://127.0.0.1:18765/?token="+token));
   final Activity target=web;
   await("native Gecko port not ready",30000,()->label(target,"jarvis-bridge-status").contains("افزونه داخلی آماده است"));
   runOnMainSync(()->{
    EditText field=(EditText)tagged(target,"jarvis-pairing");field.setText("ws://127.0.0.1:18765/?token="+token);
    if(!field.isShown())tagged(target,"jarvis-settings-menu").performClick();
    tagged(target,"jarvis-pair").performClick();
   });
   // The synthetic consent is confined to this disposable test package.
   await("pairing dialog not clicked",6000,()->{
    var node=getUiAutomation().getRootInActiveWindow();if(node==null)return false;
    for(var item:node.findAccessibilityNodeInfosByText("اتصال")){
     if(item.isClickable()&&"اتصال".contentEquals(item.getText()==null?"":item.getText())&&item.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))return true;
    }return false;
   });
   await("browser/real native listener not connected",25000,()->TunnelService.hasLocalPeer()&&label(target,"jarvis-bridge-status").contains("پل محلی آماده"));
   String nonce=RoundTripProbe.nonce(),id=JarvisQueue.publishLocalSelfTest(c.getFilesDir(),nonce);
   runOnMainSync(()->target.startActivity(new Intent().setClassName(c,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("jarvis.internal.self_test_id",id)));
   await("actual private queue reply not returned",45000,()->{
    JSONObject q=JarvisQueue.current(c.getFilesDir()),r=JarvisQueue.reply(c.getFilesDir(),q);
    return r!=null&&id.equals(r.optString("id"))&&nonce.equals(r.optString("text"));
   });
   JSONObject receipt=JarvisQueue.read(new java.io.File(c.getFilesDir(),DeviceActionBridge.RESULT));
   if(receipt==null||!id.equals(receipt.optString("id"))||!"battery".equals(receipt.optString("action"))||!"completed".equals(receipt.optString("state"))||!receipt.optString("text").equals(PhoneActions.battery(c)))throw new AssertionError("real Android battery receipt mismatch");
   // No old task may survive explicit revocation.
   runOnMainSync(()->{TunnelService.revokeOrdinaryDiagnostics();JarvisQueue.clear(c.getFilesDir());c.stopService(new Intent(c,TunnelService.class));});
   await("native service not stopped",10000,()->!TunnelService.active&&!TunnelService.hasLocalPeer());
   if(JarvisQueue.current(c.getFilesDir())!=null||TunnelService.recoveryAddress()!=null)throw new AssertionError("revocation incomplete");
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
   out.putString("stream","\nUNIFIED_ANDROID_GOAL_JS_TEST=PASS\nUNIFIED_ANDROID_GOAL_PROJECT=PASS\nUNIFIED_ANDROID_GOAL_SERVICE=PASS\nUNIFIED_ANDROID_NATIVE_GECKO_BATTERY=PASS\nUNIFIED_ANDROID_NONCE_RECEIPT=PASS\nUNIFIED_ANDROID_REVOKE=PASS\nIsolated API33 x86_64 emulator; no physical phone, live account, call, or final signing.\n");
   finish(Activity.RESULT_OK,out);
  }catch(Throwable e){out.putString("stream","\nUNIFIED_ANDROID_FAILED: "+e.getClass().getName()+": "+e.getMessage()+"\n");finish(Activity.RESULT_CANCELED,out);}
  finally{if(web!=null){final Activity a=web;runOnMainSync(a::finish);}if(main!=null){final Activity a=main;runOnMainSync(a::finish);}}
 }
}
