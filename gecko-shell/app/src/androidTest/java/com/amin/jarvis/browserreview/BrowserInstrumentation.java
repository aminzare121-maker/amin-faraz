package com.amin.jarvis.browserreview;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.concurrent.atomic.AtomicReference;

/** Real GeckoView, real bundled extension and real WebSocket handshake.
 * Only for the isolated emulator package, with a synthetic loopback peer.
 */
public final class BrowserInstrumentation extends Instrumentation {
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 private String text(Activity a){
  AtomicReference<String> result=new AtomicReference<>("");
  runOnMainSync(()->{TextView v=a.findViewById(android.R.id.content).findViewWithTag("jarvis-bridge-status");if(v!=null)result.set(v.getText().toString());});
  return result.get();
 }
 private void expect(Activity a,String value,long ms)throws Exception{
  long end=SystemClock.elapsedRealtime()+ms;
  while(SystemClock.elapsedRealtime()<end){if(text(a).contains(value))return;Thread.sleep(150);}
  throw new AssertionError("Expected "+value+"; actual "+text(a));
 }
 @Override public void onStart(){
  Activity a=null;
  Bundle out=new Bundle();
  try{
   Context c=getTargetContext();
   if(!c.getPackageName().endsWith(".emulatortest")||Build.VERSION.SDK_INT!=33||!Build.SUPPORTED_ABIS[0].equals("x86_64"))throw new SecurityException("isolated API33 emulator required");
   a=startActivitySync(new Intent(c,BrowserActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   expect(a,"افزونه داخلی آماده است",30000);
   final Activity target=a;
   if(!BrowserActivity.captureAllowedUrl("https://chatgpt.com/c/fixture")||!BrowserActivity.captureAllowedUrl("https://chatgpt.com/")||BrowserActivity.captureAllowedUrl("https://chatgpt.com/auth/login")||BrowserActivity.captureAllowedUrl("https://chatgpt.com/c/test?token=secret")||BrowserActivity.captureAllowedUrl("https://chatgpt.com.evil.example/c/test")||BrowserActivity.captureAllowedUrl("http://chatgpt.com/c/test"))throw new AssertionError("capture URL policy");
   runOnMainSync(()->{if((target.getWindow().getAttributes().flags&android.view.WindowManager.LayoutParams.FLAG_SECURE)==0)throw new AssertionError("setup must remain protected");});
   Intent upload=BrowserActivity.uploadIntent(new String[]{"image/*","application/pdf"},true);
   if(!Intent.ACTION_GET_CONTENT.equals(upload.getAction())||!upload.hasCategory(Intent.CATEGORY_OPENABLE)||!upload.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false)||upload.getStringArrayExtra(Intent.EXTRA_MIME_TYPES).length!=2)throw new AssertionError("upload picker policy");
   runOnMainSync(()->{
    View root=target.findViewById(android.R.id.content);
    if(root.findViewWithTag("jarvis-pairing").isShown())throw new AssertionError("settings visible at launch");
    root.findViewWithTag("jarvis-settings-menu").performClick();
    if(!root.findViewWithTag("jarvis-pairing").isShown())throw new AssertionError("settings cannot open");
   });
   // Click the actual UI; only the synthetic token is used in this test.
   runOnMainSync(()->{
    View root=target.findViewById(android.R.id.content);
    EditText field=root.findViewWithTag("jarvis-pairing");
    field.setText("ws://127.0.0.1:18765/?token="+new String(new char[64]).replace((char)0,'a'));
    root.findViewWithTag("jarvis-pair").performClick();
   });
   waitForIdleSync();
   // This click is confined to the synthetic emulator UI, never an owner session.
   long end=SystemClock.elapsedRealtime()+5000;
   boolean clicked=false;
   while(SystemClock.elapsedRealtime()<end&&!clicked){
    android.app.UiAutomation ui=getUiAutomation();
    android.view.accessibility.AccessibilityNodeInfo node=ui.getRootInActiveWindow();
    if(node!=null){
     java.util.List<android.view.accessibility.AccessibilityNodeInfo> nodes=node.findAccessibilityNodeInfosByText("اتصال");
     for(var item:nodes)if("اتصال".contentEquals(item.getText()==null?"":item.getText())&&item.isClickable()){clicked=item.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);if(clicked)break;}
    }
    if(!clicked)Thread.sleep(150);
   }
   if(!clicked)throw new AssertionError("Synthetic pairing dialog not confirmed");
   expect(a,"پل محلی آماده",20000);
   runOnMainSync(()->target.findViewById(android.R.id.content).findViewWithTag("jarvis-disconnect").performClick());
   expect(a,"پل قطع است",5000);
   out.putString("stream","\nGECKO_ANDROID_NATIVE_PORT=PASS\nGECKO_ANDROID_LOOPBACK_WEBSOCKET=PASS\nGECKO_ANDROID_DISCONNECT=PASS\nSynthetic MCP peer; no live ChatGPT account.\n");
   finish(Activity.RESULT_OK,out);
  }catch(Throwable e){out.putString("stream","\nGECKO_ANDROID_FAILED: "+e.getClass().getName()+": "+e.getMessage()+"\n");finish(Activity.RESULT_CANCELED,out);}
  finally{if(a!=null){final Activity target=a;runOnMainSync(target::finish);}}
 }
}
