package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;

/** Local, explicitly started, visible foreground goal. No network calls, arbitrary commands,
 * external app inspection, capture, or file egress. A checkpoint never grants permission. */
public final class PhoneGoalService extends Service {
 private static final String STOP="com.amin.jarvis.GOAL_STOP";
 private static final String STORE="jarvis_phone_goal",KEY="checkpoint";
 private static final int NOTICE=248;
 private static final long MAX_MS=600000L;
 private record Entry(String token,String plan,boolean resume,long deadline){}
 private static Entry pending;
 private static volatile boolean active;
 private static volatile String status="هدف فعال نیست.";
 private static volatile String reportId;
 private static final java.util.concurrent.ConcurrentMap<OwnerRecipe.Step,PhoneGoal.Receipt> report=new java.util.concurrent.ConcurrentHashMap<>();
 static String detail(String id,OwnerRecipe.Step step){if(!id.equals(reportId))return "";PhoneGoal.Receipt r=report.get(step);return r==null?"":r.state()+" | تلاش: "+r.attempts()+"\n"+r.value();}
 private static volatile PhoneGoalService instance;
 private final Object lock=new Object();
 private volatile boolean running;
 private long deadline;
 private Thread worker;
 private GoalCheckpoint.Saved saved;
 private boolean receiverRegistered;
 private final Handler h=new Handler(Looper.getMainLooper());
 static boolean active(){return active;}
 static String status(){return status;}
 static GoalCheckpoint.Saved checkpoint(Context c){
  try{return GoalCheckpoint.decode(c.getSharedPreferences(STORE,MODE_PRIVATE).getString(KEY,null));}catch(RuntimeException e){return null;}
 }
 private static synchronized Entry consume(String token){
  Entry e=pending;pending=null;
  return e!=null&&e.token().equals(token)&&SystemClock.elapsedRealtime()<e.deadline()?e:null;
 }
 static synchronized void launch(PhoneGoalActivity owner,List<OwnerRecipe.Step> plan,boolean resume){
  if(pending!=null&&SystemClock.elapsedRealtime()>=pending.deadline())pending=null;
  if(!owner.permitValid()||owner.isFinishing()||active||pending!=null)throw new IllegalStateException("no new goal permission");
  String token=UUID.randomUUID().toString();
  pending=new Entry(token,GoalCheckpoint.join(plan),resume,SystemClock.elapsedRealtime()+15000L);
  try{owner.startForegroundService(new Intent(owner,PhoneGoalService.class).putExtra("ticket",token));}
  catch(RuntimeException e){pending=null;throw e;}
 }
 static void cancel(Context c){
  synchronized(PhoneGoalService.class){pending=null;}
  PhoneGoalService service=instance;
  if(service!=null)service.pause("توقف توسط مالک؛ رسید مراحل محفوظ است.");
  c.stopService(new Intent(c,PhoneGoalService.class));
 }
 private boolean unlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);PowerManager p=getSystemService(PowerManager.class);
  return km!=null&&p!=null&&p.isInteractive()&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 private boolean permitted(){return running&&unlocked()&&SystemClock.elapsedRealtime()<deadline&&!Thread.currentThread().isInterrupted();}
 private boolean persist(GoalCheckpoint.Saved next){
  if(!getSharedPreferences(STORE,MODE_PRIVATE).edit().putString(KEY,next.encoded()).commit())return false;
  saved=next;return true;
 }
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){pause("صفحه خاموش شد؛ برای ادامه از همان نقطه یک مجوز تازه لازم است.");stopSelf();}};
 private final Runnable expiry=()->{pause("مهلت مجوز هدف پایان یافت؛ رسیدها محفوظ هستند.");stopSelf();};
 @Override public IBinder onBind(Intent intent){return null;}
 @Override public void onCreate(){
  super.onCreate();instance=this;
  NotificationManager n=getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel("jarvis_goal","اجرای GOAL محلی جارویس",NotificationManager.IMPORTANCE_LOW));
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  receiverRegistered=true;
 }
 private Notification notice(){
  PendingIntent stop=PendingIntent.getService(this,248,new Intent(this,PhoneGoalService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent open=PendingIntent.getActivity(this,249,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return new Notification.Builder(this,"jarvis_goal").setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("GOAL V15 در حال اجرا").setContentText("فقط بررسی‌های محلی مجاز؛ توقف فوری از همین اعلان").setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(null,"توقف GOAL",stop).build()).build();
 }
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null||STOP.equals(i.getAction())){pause("هدف متوقف شد.");stopSelf();return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  Entry e=consume(i.getStringExtra("ticket"));i.removeExtra("ticket");
  if(e==null||!unlocked()){stopSelf();return START_NOT_STICKY;}
  try{
   startForeground(NOTICE,notice());
   List<OwnerRecipe.Step> plan=OwnerRecipe.parse(e.plan());
   synchronized(lock){
    GoalCheckpoint.Saved old=checkpoint(this);
    GoalCheckpoint.Saved next;
    if(e.resume()){
     if(old==null||old.phase()==GoalCheckpoint.Phase.COMPLETE||!old.plan().equals(plan))throw new IllegalStateException("no matching unfinished goal");
     next=old.phase(GoalCheckpoint.Phase.RUNNING);
    }else next=GoalCheckpoint.fresh(plan);
    if(!persist(next))throw new IllegalStateException("checkpoint write failed");
    if(!next.id().equals(reportId)){report.clear();reportId=next.id();}
    deadline=SystemClock.elapsedRealtime()+MAX_MS;
    running=true;active=true;status="هدف "+saved.id()+"؛ "+saved.verified().size()+" از "+saved.plan().size()+" مرحله تأیید شده.";
   }
   h.postDelayed(expiry,MAX_MS);
   worker=new Thread(this::execute,"jarvis-goal-service");worker.start();
  }catch(RuntimeException ex){pause("شروع هدف تأیید نشد.");stopSelf();}
  return START_NOT_STICKY;
 }
 private String read(OwnerRecipe.Step s){
  return switch(s){
   case DEVICE->PhoneActions.status(this);
   case BATTERY->{String value=PhoneActions.battery(this);if(!value.matches("شارژ باتری: (?:100|[1-9]?[0-9])٪"))throw new IllegalStateException();yield value;}
   case STORAGE->PhoneActions.storage(this);
   case NETWORK->PhoneActions.connection(this);
   case APPS->PhoneActions.appState(this,SetupPlan.Dependency.CHATGPT)+" / "+PhoneActions.appState(this,SetupPlan.Dependency.GITHUB);
  };
 }
 private void execute(){
  try{
   final List<OwnerRecipe.Step> steps;
   synchronized(lock){steps=saved.remaining();}
   PhoneGoal.run(steps,this::permitted,this::read,r->{
    synchronized(lock){
     if(!permitted())return;
     if(PhoneGoal.verified(r)){
      if(!persist(saved.accept(r)))throw new IllegalStateException("receipt write failed");
      status="هدف: "+saved.verified().size()+" از "+saved.plan().size()+" مرحله تأیید شده؛ آخرین مرحله "+r.step();
     }else status="مرحله "+r.step()+" پس از "+r.attempts()+" تلاش تأیید نشد.";
     report.put(r.step(),r);
    }
   });
   synchronized(lock){
    if(running){
     if(saved.phase()==GoalCheckpoint.Phase.COMPLETE)status="تمام بررسی‌های هدف انجام و ثبت شدند؛ این نتیجه اثبات رفع خرابی یا اتصال زنده ChatGPT نیست.";
     else if(!persist(saved.phase(permitted()?GoalCheckpoint.Phase.BLOCKED:GoalCheckpoint.Phase.PAUSED)))status="ذخیره وضعیت نهایی تأیید نشد.";
     else status="هدف کامل نیست؛ مراحل تأییدشده محفوظ هستند.";
     running=false;
    }
   }
  }catch(Exception e){pause("هدف کامل تأیید نشد؛ رسیدهای ثبت‌شده محفوظ هستند.");}
  finally{h.post(this::stopSelf);}
 }
 private void pause(String why){
  synchronized(lock){
   boolean wasRunning=running;running=false;
   if(wasRunning&&saved!=null&&saved.phase()!=GoalCheckpoint.Phase.COMPLETE&&!persist(saved.phase(GoalCheckpoint.Phase.PAUSED)))status="ذخیره توقف تأیید نشد؛ آخرین رسید معتبر باقی می‌ماند.";
   else if(wasRunning||saved==null)status=why;
   if(worker!=null&&worker!=Thread.currentThread())worker.interrupt();
  }
 }
 @Override public void onDestroy(){
  pause("سرویس پایان یافت؛ مجوز اجرای جدید ذخیره نشده است.");
  h.removeCallbacks(expiry);
  if(receiverRegistered){unregisterReceiver(locked);receiverRegistered=false;}
  if(instance==this){instance=null;active=false;}
  stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
 }
}
