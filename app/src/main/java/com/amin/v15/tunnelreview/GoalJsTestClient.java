package com.amin.v15.tunnelreview;

import android.content.*;
import android.os.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

final class GoalJsTestClient {
 record Result(String state,int passed,int total){
  boolean verified(){return "passed".equals(state)&&total>0&&total<=16&&passed==total;}
  String summary(){return state+" "+passed+"/"+total;}
 }
 static Result run(Context context,String source,String tests,BooleanSupplier permit)throws Exception{
  if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("background only");
  if(!permit.getAsBoolean())return new Result("stopped",0,0);
  if(tests==null||tests.length()>32768||!java.nio.charset.StandardCharsets.UTF_8.newEncoder().canEncode(tests))return new Result("blocked",0,0);
  // Preserve the service's acceptance-suite-first behavior for ordinary
  // inputs; stop malformed or overlarge source before crossing Binder.
  // Represent invalid source as absent so the isolated worker still
  // validates the original acceptance suite first, and classifies a source
  // defect as repairable rather than incorrectly blocking a valid goal.
  final String boundedSource=source!=null&&(source.length()>65536||!java.nio.charset.StandardCharsets.UTF_8.newEncoder().canEncode(source))?null:source;
  Context app=context.getApplicationContext();
  CountDownLatch connected=new CountDownLatch(1),done=new CountDownLatch(1);
  AtomicReference<Messenger> target=new AtomicReference<>();AtomicReference<Result> result=new AtomicReference<>();
  HandlerThread receiver=new HandlerThread("goal-js-result");receiver.start();
  Messenger reply=new Messenger(new Handler(receiver.getLooper(),m->{
   if(m.what==GoalJsTestService.RESULT){
    Bundle b=m.getData();String state=b.getString("state","");
    int p=b.getInt("passed",-1),n=b.getInt("total",-1);
    if(!b.getBoolean("isolated"))result.set(new Result("security",0,0));
    else if(java.util.Set.of("passed","failed","blocked","retry","security").contains(state)&&p>=0&&n>=p&&n<=16)result.set(new Result(state,p,n));
    done.countDown();
   }return true;
  }));
  ServiceConnection connection=new ServiceConnection(){
   @Override public void onServiceConnected(ComponentName n,IBinder b){target.set(new Messenger(b));connected.countDown();}
   @Override public void onServiceDisconnected(ComponentName n){connected.countDown();done.countDown();}
   @Override public void onBindingDied(ComponentName n){connected.countDown();done.countDown();}
   @Override public void onNullBinding(ComponentName n){connected.countDown();done.countDown();}
  };
  boolean bound=false;
  try{
   Intent intent=new Intent(app,GoalJsTestService.class);
   // A fresh isolated instance per suite prevents retained script state and
   // races when consecutive goals are tested on Android 10+.
   if(Build.VERSION.SDK_INT>=29)bound=app.bindIsolatedService(intent,Context.BIND_AUTO_CREATE,"goal"+java.util.UUID.randomUUID().toString().replace("-",""),app.getMainExecutor(),connection);
   else bound=app.bindService(intent,connection,Context.BIND_AUTO_CREATE);
   if(!bound||!waitFor(connected,permit,5000L)||target.get()==null)return new Result(permit.getAsBoolean()?"retry":"stopped",0,0);
   if(!permit.getAsBoolean())return new Result("stopped",0,0);
   Message request=Message.obtain(null,GoalJsTestService.RUN);request.replyTo=reply;
   Bundle data=new Bundle();data.putString("source",boundedSource);data.putString("tests",tests);request.setData(data);
   target.get().send(request);
   if(!waitFor(done,permit,10000L)||!permit.getAsBoolean())return new Result(permit.getAsBoolean()?"retry":"stopped",0,0);
   Result r=result.get();return r!=null?r:new Result("retry",0,0);
  }catch(SecurityException e){return new Result("security",0,0);}
  catch(RemoteException|IllegalStateException e){return new Result(permit.getAsBoolean()?"retry":"stopped",0,0);}
  finally{try{if(bound)app.unbindService(connection);}finally{receiver.quitSafely();}}
 }
 private static boolean waitFor(CountDownLatch latch,BooleanSupplier permit,long ms)throws InterruptedException{
  long end=SystemClock.elapsedRealtime()+ms;
  while(permit.getAsBoolean()&&SystemClock.elapsedRealtime()<end){if(latch.await(100,TimeUnit.MILLISECONDS))return permit.getAsBoolean();}
  return false;
 }
}
