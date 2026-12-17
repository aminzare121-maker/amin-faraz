package com.amin.v15.tunnelreview;

import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
import org.mozilla.javascript.*;

/** Pure-function JS test worker. Non-exported, isolated UID, no permissions,
 * no app data paths, Java bridge, network, or Android context passed to code. */
public final class GoalJsTestService extends Service {
 static final int RUN=1,RESULT=2;
 private static final long LIMIT_MS=7000L;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final AtomicBoolean started=new AtomicBoolean(),finished=new AtomicBoolean();
 private HandlerThread thread;
 private Messenger channel;
 private boolean isolated(){
  return android.os.Process.myUid()!=getApplicationInfo().uid
    &&checkSelfPermission(android.Manifest.permission.INTERNET)!=PackageManager.PERMISSION_GRANTED
    &&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED;
 }
 @Override public void onCreate(){
  super.onCreate();
  thread=new HandlerThread("goal-js-isolated");thread.start();
  channel=new Messenger(new Handler(thread.getLooper(),this::request));
 }
 @Override public IBinder onBind(Intent intent){return channel.getBinder();}
 private boolean request(Message m){
  if(m.what!=RUN||m.replyTo==null||!started.compareAndSet(false,true))return true;
  if(!isolated()){send(m.replyTo,"security",0,0,"isolated permission check failed");finished.set(true);return true;}
  main.postDelayed(()->{if(!finished.get()&&isolated())android.os.Process.killProcess(android.os.Process.myPid());},LIMIT_MS+1000L);
  try{
   Bundle data=m.getData();String js=data.getString("source"),tests=data.getString("tests");
   if(tests==null||tests.length()>32768)throw new IllegalArgumentException();
   JSONObject suite=new JSONObject(tests);
   if(suite.length()!=1||!suite.has("cases"))throw new IllegalArgumentException();
   JSONArray cases=suite.getJSONArray("cases");
   if(cases.length()<1||cases.length()>16)throw new IllegalArgumentException();
   int passed=0,total=cases.length();
   Object[][] inputs=new Object[total][];
   Object[] expectedValues=new Object[total];
   // Validate every acceptance case before executing any candidate. An invalid
   // acceptance suite cannot be repaired by changing the acceptance criteria.
   for(int i=0;i<total;i++){
    JSONObject test=cases.getJSONObject(i);
    if(test.length()!=2||!test.has("args")||!test.has("expected"))throw new IllegalArgumentException();
    JSONArray input=test.getJSONArray("args");if(input.length()>8)throw new IllegalArgumentException();
    Object[] args=new Object[input.length()];
    for(int j=0;j<input.length();j++)args[j]=scalar(input.get(j));
    inputs[i]=args;expectedValues[i]=scalar(test.get("expected"));
   }
   if(js==null||js.isBlank()||js.length()>65536){send(m.replyTo,"failed",0,total,"missing or invalid source");return true;}
   long deadline=SystemClock.elapsedRealtime()+LIMIT_MS;
   for(int i=0;i<total;i++){
    final Object[] args=inputs[i];Object expected=expectedValues[i];Object value;
    try{value=new RestrictedFactory(deadline).call(cx->{
     ScriptableObject scope=cx.initSafeStandardObjects();
     for(String n:new String[]{"Packages","java","javax","org","com","edu","net","JavaAdapter","JavaImporter","getClass","importClass","importPackage","load","loadClass","readFile","readUrl","quit","XML","XMLList","Continuation"})ScriptableObject.deleteProperty(scope,n);
     cx.evaluateString(scope,js,"goal-source",1,null);
     Object fn=ScriptableObject.getProperty(scope,"solve");
     if(!(fn instanceof Function))throw new IllegalArgumentException();
     return ((Function)fn).call(cx,scope,scope,args);
    });
    }catch(Limit|RhinoException|IllegalArgumentException ex){
     // Code errors are correctable; never broaden the runtime or its permissions.
     send(m.replyTo,"failed",passed,total,"source evaluation failed");return true;
    }catch(SecurityException ex){send(m.replyTo,"security",0,0,"security policy");return true;}
    if(!same(expected,value)){send(m.replyTo,"failed",passed,total,"case "+(i+1)+" did not match");return true;}
    passed++;
   }
   send(m.replyTo,"passed",passed,total,"all specified cases matched");
  }catch(JSONException|IllegalArgumentException e){
   send(m.replyTo,"blocked",0,0,"invalid acceptance suite");
  }catch(SecurityException e){send(m.replyTo,"security",0,0,"security policy");}
  catch(Throwable e){
   // No stack trace, paths or arbitrary text. Unknown runtime defects are
   // not source failures and do not authorize any additional capability.
   send(m.replyTo,"retry",0,0,"isolated runtime unavailable");
  }finally{finished.set(true);}
  return true;
 }
 private static Object scalar(Object x){
  if(x==JSONObject.NULL)return null;
  if(x instanceof Boolean)return x;
  if(x instanceof String&&((String)x).length()<=1024)return x;
  if(x instanceof Number&&Double.isFinite(((Number)x).doubleValue()))return ((Number)x).doubleValue();
  throw new IllegalArgumentException();
 }
 private static boolean same(Object expected,Object actual){
  if(expected==null)return actual==null;
  if(expected instanceof Double&&actual instanceof Number)return Double.isFinite(((Number)actual).doubleValue())&&Double.compare((Double)expected,((Number)actual).doubleValue())==0;
  if(expected instanceof Boolean)return expected.equals(actual);
  if(expected instanceof String&&actual instanceof CharSequence&&((CharSequence)actual).length()<=1024)return expected.equals(actual.toString());
  return false;
 }
 private static final class Limit extends Error{}
 private static final class RestrictedFactory extends ContextFactory{
  final long deadline;int instructions;
  RestrictedFactory(long deadline){this.deadline=deadline;}
  @Override protected Context makeContext(){
   Context c=super.makeContext();c.setOptimizationLevel(-1);c.setLanguageVersion(Context.VERSION_ES6);
   c.setClassShutter(name->false);c.setInstructionObserverThreshold(10000);
   return c;
  }
  @Override protected void observeInstructionCount(Context c,int count){
   instructions+=count;if(instructions>1000000||SystemClock.elapsedRealtime()>=deadline||Thread.currentThread().isInterrupted())throw new Limit();
  }
 }
 private void send(Messenger reply,String state,int passed,int total,String reason){
  try{
   Message m=Message.obtain(null,RESULT);Bundle b=new Bundle();b.putString("state",state);b.putInt("passed",passed);b.putInt("total",total);b.putString("reason",reason);b.putBoolean("isolated",isolated());m.setData(b);reply.send(m);
  }catch(RemoteException ignored){}
 }
 @Override public void onDestroy(){
  main.removeCallbacksAndMessages(null);
  if(started.get()&&!finished.get()&&isolated())android.os.Process.killProcess(android.os.Process.myPid());
  if(thread!=null)thread.quitSafely();super.onDestroy();
 }
}
