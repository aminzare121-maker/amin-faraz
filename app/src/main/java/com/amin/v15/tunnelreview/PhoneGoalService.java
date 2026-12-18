package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.io.File;

/** Local, explicitly started, visible foreground goal. No network calls, arbitrary commands,
 * external app inspection, capture, or file egress. A checkpoint never grants permission. */
public final class PhoneGoalService extends Service {
 private static final String STOP="com.amin.jarvis.GOAL_STOP";
 private static final String STORE="jarvis_phone_goal",KEY="checkpoint",PROJECT="pending_local_project",LAST_PROJECT="last_verified_project",LAST_TEST="last_project_test_receipt",LAST_MANIFEST="last_project_manifest_receipt";
 private static final int NOTICE=248;
 private static final String RECOVER="com.amin.jarvis.GOAL_RECOVER_LOCAL",RECOVERY="local_recovery_pin",OBJECTIVE="pending_objective",REMOTE="pending_remote_origin",RESUME_REMOTE="com.amin.jarvis.GOAL_RESUME_REMOTE",PLAN_ORIGIN="pending_plan_origin",RESUME_PLAN="com.amin.jarvis.GOAL_RESUME_PLAN";
 private static volatile String boundGoalPath;
 private static android.content.SharedPreferences store(Context c){return c.getSharedPreferences(STORE,MODE_PRIVATE);}
 static GoalRecovery.Objective pendingObjective(Context c){
  try{return GoalRecovery.Objective.decode(store(c).getString(OBJECTIVE,null));}catch(RuntimeException e){return null;}
 }
 static boolean recoverable(Context c){return GoalRecovery.matches(pendingProject(c),store(c).getString(RECOVERY,null));}
 static synchronized void recoverLocal(Context c){
  if(active||pending!=null||!recoverable(c)||!notificationsAllowed(c)||!ProjectBilling.allows(c))return;
  try{c.startForegroundService(new Intent(c,PhoneGoalService.class).setAction(RECOVER));}
  catch(RuntimeException e){status="پروژه محفوظ است؛ سیستم شروع خودکار را فعلاً مجاز ندانست.";}
 }
 private static boolean notificationsAllowed(Context c){
  return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)
   &&c.getSystemService(NotificationManager.class)!=null&&c.getSystemService(NotificationManager.class).areNotificationsEnabled();
 }
 private static void disarm(Context c){store(c).edit().remove(RECOVERY).commit();}
 private static void disarmRemote(Context c){store(c).edit().remove(REMOTE).remove(PLAN_ORIGIN).commit();boundGoalPath=null;}
 private static GoalRecovery.Plan planOrigin(Context c){try{return GoalRecovery.Plan.decode(store(c).getString(PLAN_ORIGIN,null));}catch(RuntimeException e){return null;}}
 static boolean hasBoundGoal(){return GoalRecovery.conversation(boundGoalPath)&&TunnelService.hasLocalPeer()&&TunnelService.ordinaryDiagnosticsEnabled();}
 private static GoalRecovery.Remote remote(Context c){
  try{return GoalRecovery.Remote.decode(store(c).getString(REMOTE,null));}catch(RuntimeException e){return null;}
 }
 static synchronized void resumeRemote(Context c,String path){
  if(!GoalRecovery.conversation(path)||!TunnelService.ordinaryDiagnosticsEnabled())return;
  boundGoalPath=path;
  if(!ProjectBilling.allows(c)){status="اعتبار خدمات پروژه فعال نیست؛ هدف محفوظ است.";return;}
  var origin=remote(c);var project=pendingProject(c);
  if(project==null){
   var plan=planOrigin(c);var objective=pendingObjective(c);
   if(!active&&pending==null&&plan!=null&&plan.matches(objective,path)&&notificationsAllowed(c)){
    try{c.startForegroundService(new Intent(c,PhoneGoalService.class).setAction(RESUME_PLAN).putExtra("conversation",path));}
    catch(RuntimeException e){status="هدف اولیه محفوظ است؛ بازیابی نشست فعلاً مجاز نیست.";}
   }
   return;
  }
  if(origin==null||!origin.matches(project,path)||pending!=null||!notificationsAllowed(c)||!TunnelService.ordinaryDiagnosticsEnabled())return;
  var service=instance;
  if(active){
   if(service!=null&&service.localOnly)synchronized(service.lock){if(service.running&&service.unlocked()){service.remoteRoot=origin.root();service.remotePath=origin.path();service.repairRound=origin.round();}}
   return;
  }
  try{c.startForegroundService(new Intent(c,PhoneGoalService.class).setAction(RESUME_REMOTE).putExtra("conversation",path));}
  catch(RuntimeException e){status="هدف محفوظ است؛ سیستم شروع بازیابی را فعلاً مجاز ندانست.";}
 }
 private static boolean savePlanned(Context c,GoalProject.Spec spec,String path)throws Exception{
  var original=GoalRecovery.Mission.create(spec,pendingObjective(c));
  var edit=store(c).edit().putString(MISSION,original.encode()).putString(PROJECT,GoalProject.encode(spec)).putString(RECOVERY,GoalRecovery.pin(spec)).remove(OBJECTIVE).remove(PLAN_ORIGIN);
  if(GoalRecovery.conversation(path))edit.putString(REMOTE,new GoalRecovery.Remote(spec.id(),path,java.math.BigInteger.ZERO,GoalRecovery.pin(spec)).encode());else edit.remove(REMOTE);
  return edit.commit();
 }
 private boolean saveRevision(GoalProject.Spec prior,GoalProject.Spec next)throws Exception{
  var original=mission(this);
  if(original==null)original=GoalRecovery.Mission.create(prior,null);
  if(!original.accepts(prior)||!original.accepts(next))throw new SecurityException("acceptance changed");
  String archivePin=GoalRevisionArchive.save(new File(getFilesDir(),"goal-revisions").toPath(),prior);
  var edit=store(this).edit().putString(MISSION,original.encode()).putString("revision_pin_"+prior.id(),archivePin).putString(PROJECT,GoalProject.encode(next)).putString(RECOVERY,GoalRecovery.pin(next));
  var origin=remote(this);
  if(origin!=null&&origin.matches(prior,origin.path()))edit.putString(REMOTE,origin.forProject(next).encode());else edit.remove(REMOTE);
  return edit.commit();
 }
 private static boolean saveLocal(Context c,GoalProject.Spec spec)throws Exception{
  var original=pendingProject(c)==null?null:mission(c);
  if(original==null)original=GoalRecovery.Mission.create(spec,null);
  if(!original.accepts(spec))throw new SecurityException("acceptance changed");
  return store(c).edit().putString(MISSION,original.encode()).putString(PROJECT,GoalProject.encode(spec)).putString(RECOVERY,GoalRecovery.pin(spec)).remove(OBJECTIVE).remove(PLAN_ORIGIN).commit();
 }
 private record Entry(String token,String plan,boolean resume,long deadline,GoalProject.Spec project,String request,boolean testJs){}
 private static Entry pending;
 private static volatile boolean active;
 private static volatile String status="هدف فعال نیست.";
 private static volatile String reportId;
 private static final java.util.concurrent.ConcurrentMap<OwnerRecipe.Step,PhoneGoal.Receipt> report=new java.util.concurrent.ConcurrentHashMap<>();
 static String detail(String id,OwnerRecipe.Step step){if(!id.equals(reportId))return "";PhoneGoal.Receipt r=report.get(step);return r==null?"":r.state()+" | تلاش: "+r.attempts()+"\n"+r.value();}
 private static volatile PhoneGoalService instance;
 private final Object lock=new Object();
 private volatile boolean running,localOnly,billable,creditInterrupted;
 private static boolean renewalPending;
 private PowerManager.WakeLock localWake;
 private Thread worker;
 private volatile String planningRequest;
 private long runtimeDelay=500L;
 private static final String REPAIR_RECEIPT="last_repair_decision",MISSION="pending_mission",LAST_MISSION="last_verified_mission";
 private static GoalRecovery.Mission mission(Context c){try{return GoalRecovery.Mission.decode(store(c).getString(MISSION,null));}catch(RuntimeException e){return null;}}
 static String repairDecision(Context c){
  try{var r=GoalRepairPolicy.Receipt.decode(store(c).getString(REPAIR_RECEIPT,null));return r.decision().basis()+" / "+r.decision().route();}catch(RuntimeException e){return "";}
 }
 private void decision(GoalProject.Spec spec,GoalRepairPolicy.Basis basis,GoalRepairPolicy.Route route)throws Exception{
  var receipt=new GoalRepairPolicy.Receipt(GoalRecovery.pin(spec),new GoalRepairPolicy.Decision(basis,route));
  if(!store(this).edit().putString(REPAIR_RECEIPT,receipt.encode()).commit())throw new IllegalStateException("repair decision checkpoint");
 }
 // Memory-only identity of the original model plan, not a persisted external grant.
 private volatile String remoteRoot,remotePath;
 private volatile java.math.BigInteger repairRound=java.math.BigInteger.ZERO;
 private GoalCheckpoint.Saved saved;
 private boolean receiverRegistered;
 private final Handler h=new Handler(Looper.getMainLooper());
 static boolean active(){return active;}
 static String status(){return status;}
 static GoalCheckpoint.Saved checkpoint(Context c){
  try{return GoalCheckpoint.decode(c.getSharedPreferences(STORE,MODE_PRIVATE).getString(KEY,null));}catch(RuntimeException e){return null;}
 }
 static String lastProject(Context c){return c.getSharedPreferences(STORE,MODE_PRIVATE).getString(LAST_PROJECT,"");}
 static String lastTestReceipt(Context c,String id){
  String value=c.getSharedPreferences(STORE,MODE_PRIVATE).getString(LAST_TEST,"");
  return value.startsWith(id+"|")?value.substring(id.length()+1):"";
 }
 static String lastManifest(Context c,String id){
  String value=c.getSharedPreferences(STORE,MODE_PRIVATE).getString(LAST_MANIFEST,"");
  return value.startsWith(id+"|")?value.substring(id.length()+1):"";
 }
 static synchronized GoalProject.Spec revisePending(PhoneGoalActivity owner,String oldId,String source)throws Exception{
  if(!owner.permitValid()||owner.isFinishing()||active||pending!=null)throw new IllegalStateException("revision not authorized");
  GoalProject.Spec prior=pendingProject(owner);
  if(prior==null||!prior.id().equals(oldId))throw new IllegalStateException("project changed");
  GoalProject.Spec next=GoalProject.revisedJs(prior,UUID.randomUUID().toString(),source);
  var prefs=owner.getSharedPreferences(STORE,MODE_PRIVATE);
  // Preserve the original acceptance and atomically pin the newly approved
  // revision before the Activity can be interrupted between save and start.
  String rawMission=prefs.getString(MISSION,null);
  var original=rawMission==null?GoalRecovery.Mission.create(prior,null):GoalRecovery.Mission.decode(rawMission);
  if(!original.accepts(prior)||!original.accepts(next))throw new SecurityException("acceptance changed");
  String archivePin=GoalRevisionArchive.save(new File(owner.getFilesDir(),"goal-revisions").toPath(),prior);
  if(!prefs.edit().putString(MISSION,original.encode()).putString("revision_pin_"+prior.id(),archivePin).putString(PROJECT,GoalProject.encode(next)).putString(RECOVERY,GoalRecovery.pin(next)).remove(REMOTE).commit())throw new IllegalStateException("revision checkpoint");
  return next;
 }
 static GoalProject.Spec pendingProject(Context c){
  try{return GoalProject.decode(c.getSharedPreferences(STORE,MODE_PRIVATE).getString(PROJECT,null));}catch(RuntimeException e){return null;}
 }
 private static synchronized Entry consume(String token){
  Entry e=pending;
  if(e==null||!e.token().equals(token))return null;
  pending=null;return e;
 }
 static synchronized void launch(PhoneGoalActivity owner,List<OwnerRecipe.Step> plan,boolean resume){
  if(pending!=null&&SystemClock.elapsedRealtime()>=pending.deadline()){if(pending.request()!=null)JarvisQueue.clearGoalProject(owner.getFilesDir(),pending.request());pending=null;}
  if(!owner.permitValid()||owner.isFinishing()||active||pending!=null)throw new IllegalStateException("no new goal permission");
  String token=UUID.randomUUID().toString();
  pending=new Entry(token,GoalCheckpoint.join(plan),resume,SystemClock.elapsedRealtime()+15000L,null,null,false);
  try{owner.startForegroundService(new Intent(owner,PhoneGoalService.class).putExtra("ticket",token));}
  catch(RuntimeException e){pending=null;throw e;}
 }
 static synchronized void launchProject(PhoneGoalActivity owner,GoalProject.Spec project){
  if(pending!=null&&SystemClock.elapsedRealtime()>=pending.deadline()){if(pending.request()!=null)JarvisQueue.clearGoalProject(owner.getFilesDir(),pending.request());pending=null;}
  if(!owner.permitValid()||owner.isFinishing()||active||pending!=null||project==null||!ProjectBilling.allows(owner))throw new IllegalStateException("no project permission or paid access");
  String token=UUID.randomUUID().toString();
  pending=new Entry(token,"",false,SystemClock.elapsedRealtime()+15000L,project,null,project.testJs());
  try{owner.startForegroundService(new Intent(owner,PhoneGoalService.class).putExtra("ticket",token));}
  catch(RuntimeException e){pending=null;throw e;}
 }
 static synchronized void launchPlanner(PhoneGoalActivity owner,String goal,boolean testJs)throws Exception{
  if(pending!=null&&SystemClock.elapsedRealtime()>=pending.deadline()){if(pending.request()!=null)JarvisQueue.clearGoalProject(owner.getFilesDir(),pending.request());pending=null;}
  if(!owner.permitValid()||owner.isFinishing()||active||pending!=null||pendingProject(owner)!=null||!hasBoundGoal()||!ProjectBilling.allows(owner))throw new IllegalStateException("planner unavailable");
  if(goal==null||goal.isBlank()||goal.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2048)throw new IllegalArgumentException("goal text");
  var objective=new GoalRecovery.Objective(goal,testJs);
  String path=boundGoalPath,id=UUID.randomUUID().toString();
  var plan=GoalRecovery.Plan.create(id,path,objective);
  if(!store(owner).edit().putString(OBJECTIVE,objective.encode()).putString(PLAN_ORIGIN,plan.encode()).commit())throw new IllegalStateException("objective checkpoint");
  JarvisQueue.publishBoundPlan(owner.getFilesDir(),plan,objective);
  String token=UUID.randomUUID().toString();
  pending=new Entry(token,"",false,SystemClock.elapsedRealtime()+15000L,null,id,testJs);
  try{owner.startForegroundService(new Intent(owner,PhoneGoalService.class).putExtra("ticket",token));}
  catch(RuntimeException e){pending=null;JarvisQueue.clearGoalProject(owner.getFilesDir(),id);throw e;}
 }
 static void cancel(Context c){
  synchronized(PhoneGoalService.class){renewalPending=false;if(pending!=null&&pending.request()!=null)JarvisQueue.clearGoalProject(c.getFilesDir(),pending.request());pending=null;}
  PhoneGoalService service=instance;
  if(service!=null)service.pause("توقف توسط مالک؛ رسید مراحل محفوظ است.");
  disarm(c);disarmRemote(c);
  c.stopService(new Intent(c,PhoneGoalService.class));
 }
 private boolean unlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);PowerManager p=getSystemService(PowerManager.class);
  return km!=null&&p!=null&&p.isInteractive()&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 private boolean permitted(){
  if(!running||Thread.currentThread().isInterrupted()||(!localOnly&&!unlocked()))return false;
  if(billable&&!ProjectBilling.allows(this))creditInterrupted=true;
  return !creditInterrupted;
 }
 private boolean awaitingCredit(){if(billable&&!ProjectBilling.allows(this))creditInterrupted=true;return creditInterrupted;}
 static synchronized void creditRenewed(Context c){
  if(!ProjectBilling.allows(c))return;
  if(active){renewalPending=true;return;}
  renewalPending=false;
  if(hasBoundGoal()&&GoalRecovery.conversation(boundGoalPath))resumeRemote(c,boundGoalPath);else recoverLocal(c);
 }
 private boolean persist(GoalCheckpoint.Saved next){
  if(!getSharedPreferences(STORE,MODE_PRIVATE).edit().putString(KEY,next.encoded()).commit())return false;
  saved=next;return true;
 }
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){
  if(!localOnly){pause("صفحه خاموش شد؛ ارتباط بیرونی و بررسی گوشی متوقف شد.");stopSelf();}
 }};
 private void enterLocalOnly(){
  // Only previously approved app-private file work and isolated JS tests.
  PowerManager power=getSystemService(PowerManager.class);
  if(power!=null&&localWake==null){
   localWake=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"jarvis:local-project");
   localWake.setReferenceCounted(false);
   localWake.acquire(120000L);
  }
  localOnly=true;
 }
 private void releaseLocalOnly(){
  localOnly=false;
  if(localWake!=null){if(localWake.isHeld())localWake.release();localWake=null;}
 }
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
  return new Notification.Builder(this,"jarvis_goal").setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("GOAL V15 در حال اجرا").setContentText("فقط هدف محلی مجاز؛ توقف فوری از همین اعلان").setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(null,"توقف GOAL",stop).build()).build();
 }
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i!=null&&STOP.equals(i.getAction())){synchronized(PhoneGoalService.class){renewalPending=false;}pause("هدف به درخواست مالک متوقف شد.");disarm(this);disarmRemote(this);stopSelf();return START_NOT_STICKY;}
  if(running)return localOnly?START_STICKY:START_NOT_STICKY;
  if(i!=null&&RESUME_PLAN.equals(i.getAction())){
   var plan=planOrigin(this);var objective=pendingObjective(this);String path=i.getStringExtra("conversation");i.removeExtra("conversation");
   if(plan==null||!plan.matches(objective,path)||pendingProject(this)!=null||!unlocked()||!notificationsAllowed(this)||!TunnelService.ordinaryDiagnosticsEnabled()||!ProjectBilling.allows(this)){stopSelf();return START_NOT_STICKY;}
   try{
    startForeground(NOTICE,notice());
    synchronized(lock){billable=true;JarvisQueue.publishBoundPlan(getFilesDir(),plan,objective);planningRequest=plan.id();running=true;active=true;status="بازیابی هدف اولیه در همان گفتگو";}
    worker=new Thread(()->awaitPlan(plan.id(),objective.testJs()),"jarvis-planner-resume");worker.start();return START_NOT_STICKY;
   }catch(Exception e){pause("هدف اولیه محفوظ است؛ بازیابی فعلاً تأیید نشد.");stopSelf();return START_NOT_STICKY;}
  }
  if(i!=null&&RESUME_REMOTE.equals(i.getAction())){
   var project=pendingProject(this);var origin=remote(this);String path=i.getStringExtra("conversation");i.removeExtra("conversation");
   if(origin==null||!origin.matches(project,path)||!unlocked()||!notificationsAllowed(this)||!TunnelService.ordinaryDiagnosticsEnabled()||!ProjectBilling.allows(this)){stopSelf();return START_NOT_STICKY;}
   try{
    startForeground(NOTICE,notice());
    synchronized(lock){billable=true;remoteRoot=origin.root();remotePath=origin.path();repairRound=origin.round();enterLocalOnly();running=true;active=true;status="ادامه خودکار پروژه در همان گفتگوی دوباره مجاز شده";}
    worker=new Thread(()->executeProject(project),"jarvis-remote-resume");worker.start();return START_STICKY;
   }catch(RuntimeException e){pause("بازیابی ارتباط فعلاً ممکن نیست؛ پروژه محفوظ است.");stopSelf();return START_NOT_STICKY;}
  }
  if(i==null||RECOVER.equals(i.getAction())){
   var project=pendingProject(this);
   if(!recoverable(this)||project==null||!notificationsAllowed(this)||!ProjectBilling.allows(this)){stopSelf();return START_NOT_STICKY;}
   try{
    startForeground(NOTICE,notice());
    synchronized(lock){billable=true;enterLocalOnly();running=true;active=true;status="بازیابی خودکار پروژه محلی "+project.id();}
    worker=new Thread(()->executeProject(project),"jarvis-recovered-project");worker.start();return START_STICKY;
   }catch(RuntimeException e){pause("بازیابی محلی فعلاً ممکن نیست؛ پروژه محفوظ است.");stopSelf();return START_NOT_STICKY;}
  }
  Entry e=consume(i.getStringExtra("ticket"));i.removeExtra("ticket");
  if(e==null||!unlocked()||SystemClock.elapsedRealtime()>=e.deadline()||((e.project()!=null||e.request()!=null)&&!ProjectBilling.allows(this))){
   if(e!=null&&e.request()!=null)JarvisQueue.clearGoalProject(getFilesDir(),e.request());
   status="مجوز شروع هدف معتبر نیست؛ اجرا نشده.";stopSelf();return START_NOT_STICKY;
  }
  try{
   billable=e.project()!=null||e.request()!=null;
   if(e.request()!=null)planningRequest=e.request();
   startForeground(NOTICE,notice());
   if(e.request()!=null){
    synchronized(lock){planningRequest=e.request();running=true;active=true;status="در انتظار طرح همین هدف از گفتگوی مجاز ChatGPT؛ هیچ نتیجه‌ای هنوز تأیید نشده.";}
    worker=new Thread(()->awaitPlan(e.request(),e.testJs()),"jarvis-goal-planner");worker.start();return START_NOT_STICKY;
   }
   if(e.project()!=null){
    synchronized(lock){
     var previous=pendingProject(this);
     if(previous!=null&&!previous.equals(e.project()))throw new IllegalStateException("unfinished project");
     try{if(!saveLocal(this,e.project()))throw new IllegalStateException("project checkpoint write failed");}catch(Exception ex){throw new IllegalStateException("project checkpoint write failed",ex);}
     enterLocalOnly();running=true;active=true;status="پروژه محلی "+e.project().id()+" در حال اجرا؛ فقط فایل‌های جدید فضای خصوصی";
    }
    worker=new Thread(()->executeProject(e.project()),"jarvis-project-goal");worker.start();return START_STICKY;
   }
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
    running=true;active=true;status="هدف "+saved.id()+"؛ "+saved.verified().size()+" از "+saved.plan().size()+" مرحله تأیید شده.";
   }
   worker=new Thread(this::execute,"jarvis-goal-service");worker.start();
  }catch(RuntimeException ex){if(e.request()!=null)JarvisQueue.clearGoalProject(getFilesDir(),e.request());pause("شروع هدف تأیید نشد.");stopSelf();}
  return START_NOT_STICKY;
 }
 private String read(OwnerRecipe.Step s)throws Exception{
  return switch(s){
   case DEVICE->PhoneActions.status(this);
   case BATTERY->{String value=PhoneActions.battery(this);if(!BatteryReading.valid(value))throw new GoalGraph.Retryable("battery reading temporarily unavailable");yield value;}
   case STORAGE->PhoneActions.storage(this);
   case NETWORK->PhoneActions.connection(this);
   case APPS->PhoneActions.appState(this,SetupPlan.Dependency.CHATGPT)+" / "+PhoneActions.appState(this,SetupPlan.Dependency.GITHUB);
  };
 }
 private void awaitPlan(String id,boolean testJs){
  try{
   while(permitted()){
    var q=JarvisQueue.current(getFilesDir());
    if(q==null||!id.equals(q.optString("id"))||!"goal_project".equals(q.optString("kind"))){
     pause("درخواست طرح دیگر معتبر نیست؛ هدف انجام نشده. ارسال دوباره خودکار نیست.");break;
    }
    var reply=JarvisQueue.reply(getFilesDir(),q);
    if(reply!=null){
     if(!id.equals(reply.optString("id"))||!permitted())break;
     // The reply is inert text, never an executable command or a new permission.
     if("BLOCKED".equals(reply.optString("text").trim())){disarmRemote(this);pause("طرح به مانع واقعی گزارش‌شده رسید؛ هدف محفوظ است.");break;}
     var spec=GoalProject.parse(id,reply.optString("text"),testJs);
     synchronized(lock){
      if(!permitted()||!id.equals(planningRequest)||pendingProject(this)!=null)break;
      String path=reply.optString("conversation");
      var origin=planOrigin(this);
      if(origin!=null&&(!id.equals(origin.id())||!origin.matches(pendingObjective(this),path))){disarmRemote(this);throw new SecurityException("wrong plan origin");}
      if(!savePlanned(this,spec,path))throw new IllegalStateException("project checkpoint");
      remotePath=GoalRecovery.conversation(path)?path:null;
      JarvisQueue.clearGoalProject(getFilesDir(),id);planningRequest=null;remoteRoot=id;repairRound=java.math.BigInteger.ZERO;enterLocalOnly();
     }
     executeProject(spec);return;
    }
    if(!unlocked()||!TunnelService.ordinaryDiagnosticsEnabled()||!JarvisQueue.renewGoal(getFilesDir(),id)){pause("نشست بیرونی معتبر نیست؛ هدف محفوظ است.");break;}
    Thread.sleep(500L);
   }
  }catch(IllegalArgumentException|SecurityException e){disarmRemote(this);pause("طرح معتبر و قابل اجرا دریافت نشد؛ هیچ کد یا فرمان خارجی اجرا نشده است.");}
  catch(Exception e){pause("ارتباط یا ذخیره طرح تأیید نشد؛ هدف محفوظ است.");}
  finally{if(awaitingCredit())status="اعتبار پروژه پایان یافته؛ هدف اولیه برای تمدید محفوظ است.";JarvisQueue.clearGoalProject(getFilesDir(),id);planningRequest=null;h.post(this::stopSelf);}
 }
 // Only counts and an opaque ID go back to the conversation that supplied the plan.
 // No local file, test contents, stack trace, customer data or device information is sent.
 private GoalProject.Spec requestRepair(GoalProject.Spec spec,GoalJsTestClient.Result result)throws Exception{
  if(remoteRoot==null||!unlocked()||!TunnelService.ordinaryDiagnosticsEnabled()||!permitted()||!"failed".equals(result.state())||result.total()<1||result.total()>16||result.passed()<0||result.passed()>=result.total())return null;
  String id=null;
  try{
   synchronized(lock){
    if(!permitted()||!unlocked()||!TunnelService.ordinaryDiagnosticsEnabled())return null;
    var origin=remote(this);
    if(remotePath!=null){
     if(origin==null||!origin.matches(spec,remotePath)||!remoteRoot.equals(origin.root()))return null;
     origin=origin.next();repairRound=origin.round();
     if(!store(this).edit().putString(REMOTE,origin.encode()).commit())throw new IllegalStateException("repair round checkpoint");
    }else repairRound=repairRound.add(java.math.BigInteger.ONE);
    String receipt=remoteRoot+"|"+repairRound+"|"+result.passed()+"|"+result.total();
    id=JarvisQueue.publishGoalRepair(getFilesDir(),receipt,remotePath);planningRequest=id;
    status="هدف ناموفق؛ در انتظار اصلاح مدل در همان نشست مجاز. فقط تعداد آزمون‌ها ارسال می‌شود.";
   }
   while(permitted()&&unlocked()&&TunnelService.ordinaryDiagnosticsEnabled()){
    var request=JarvisQueue.current(getFilesDir());
    if(request==null||!id.equals(request.optString("id"))||!"goal_repair".equals(request.optString("kind")))return null;
    var reply=JarvisQueue.reply(getFilesDir(),request);
    if(reply!=null){
     if(!id.equals(reply.optString("id"))||!permitted()||!unlocked())return null;
     String raw=reply.optString("text");
     if("BLOCKED".equals(raw.trim())){disarmRemote(this);return null;}
     if(remotePath!=null&&!remotePath.equals(reply.optString("conversation"))){disarmRemote(this);return null;}
     GoalProject.Spec revision;
     try{
      var response=GoalProject.parse(UUID.randomUUID().toString(),raw,true);
      if(response.files().size()==1&&"main.js".equals(response.files().get(0).name())&&response.files().get(0).text().equals(GoalProject.fileText(spec,"main.js"))){
       // Repeated source is no progress, not successful repair or a security bypass.
       decision(spec,GoalRepairPolicy.Basis.DEFECT,GoalRepairPolicy.Route.REPAIR_SOURCE);return spec;
      }
      revision=GoalProject.repairedFromReply(spec,UUID.randomUUID().toString(),raw);
     }catch(IllegalArgumentException ex){disarmRemote(this);throw ex;}
     synchronized(lock){
      if(!permitted()||!unlocked()||!id.equals(planningRequest))return null;
      var current=pendingProject(this);
      if(current==null||!current.equals(spec))throw new IllegalStateException("repair checkpoint changed");
      if(!saveRevision(spec,revision))throw new IllegalStateException("repair checkpoint write failed");
     }
     return revision;
    }
    if(!unlocked()||!TunnelService.ordinaryDiagnosticsEnabled()||!JarvisQueue.renewGoal(getFilesDir(),id))return null;
    Thread.sleep(500L);
   }
  }finally{
   if(id!=null)JarvisQueue.clearGoalProject(getFilesDir(),id);
   if(id!=null&&id.equals(planningRequest))planningRequest=null;
  }
  return null;
 }
 private void executeProject(GoalProject.Spec initial){
  try{
   GoalRevisionLoop.run(initial,this::permitted,this::executeProjectStep);
  }catch(Exception e){if(!awaitingCredit()||e instanceof SecurityException)disarm(this);pause("پروژه کامل تأیید نشد؛ آخرین نسخه و فایل‌های قبلی محفوظ هستند.");}
  finally{if(awaitingCredit())status="اعتبار پروژه پایان یافته؛ آخرین نسخه محفوظ است و پس از تمدید ادامه می‌یابد.";h.post(this::stopSelf);}
 }
 private GoalProject.Spec executeProjectStep(GoalProject.Spec spec,boolean allowAlternatives)throws Exception{
   var original=mission(this);
   if(original==null){original=GoalRecovery.Mission.create(spec,null);if(!store(this).edit().putString(MISSION,original.encode()).commit())throw new IllegalStateException("mission checkpoint");}
   if(!original.accepts(spec)){disarmRemote(this);decision(spec,GoalRepairPolicy.Basis.MISSION,GoalRepairPolicy.Route.SECURITY_HOLD);throw new SecurityException("acceptance changed");}
   var receipts=GoalProject.run(new File(getFilesDir(),"goal-projects").toPath(),spec,this::permitted,r->{
    synchronized(lock){if(permitted())status="پروژه "+spec.id()+" | "+r.id()+" | "+r.state()+" | "+r.detail();}
   });
   boolean materialized=GoalProject.complete(spec,receipts);
   GoalJsTestClient.Result tests=null;
   if(materialized&&spec.testJs()&&permitted()){
    status="در حال اجرای آزمون واقعی منطق جاوااسکریپت در فرایند جداگانه";
    tests=GoalJsTestClient.run(this,GoalProject.fileText(spec,"main.js"),GoalProject.fileText(spec,"goal-tests.json"),this::permitted);
   }
   var route=GoalRepairPolicy.decide(materialized,spec.testJs(),tests==null?"blocked":tests.verified()?"passed":tests.state(),permitted());
   if(permitted())decision(spec,route.basis(),route.route());
   if(route.route()==GoalRepairPolicy.Route.RETRY_RUNTIME&&permitted()){
    status="محیط آزمون موقتاً در دسترس نیست؛ همان پروژه بدون تغییر آزمون دوباره بررسی می‌شود.";
    long wait=runtimeDelay;runtimeDelay=GoalRepairPolicy.nextDelay(runtimeDelay);
    long until=SystemClock.elapsedRealtime()+wait;
    while(permitted()&&SystemClock.elapsedRealtime()<until)Thread.sleep(100L);
    return permitted()?spec:null;
   }
   runtimeDelay=500L;
   if(route.route()==GoalRepairPolicy.Route.SECURITY_HOLD){disarmRemote(this);}
   // If the original code fails, try only candidates included in the initial
   // owner-approved plan, under exactly the same isolated acceptance tests.
   // Preserve the original and commit a new revision before executing it.
   if(allowAlternatives&&materialized&&spec.testJs()&&tests!=null&&!tests.verified()&&"failed".equals(tests.state())&&permitted()){
    for(String candidate:GoalProject.alternatives(spec)){
     if(!permitted())break;
     status="آزمون خودکار نسخه جایگزین با همان معیارها؛ بدون ارسال اطلاعات";
     var candidateTests=GoalJsTestClient.run(this,candidate,GoalProject.fileText(spec,"goal-tests.json"),this::permitted);
     if(!candidateTests.verified())continue;
     var revision=GoalProject.revisedJs(spec,UUID.randomUUID().toString(),candidate);
     synchronized(lock){
      if(!permitted())return null;
      var current=pendingProject(this);
      if(current==null||!current.equals(spec))throw new IllegalStateException("pending project changed");
      if(!saveRevision(spec,revision))throw new IllegalStateException("automatic revision checkpoint");
     }
     // Iterative execution independently verifies the new revision again.
     return revision;
    }
   }
   if(materialized&&spec.testJs()&&tests!=null&&!tests.verified()&&"failed".equals(tests.state())&&permitted()){
    var repair=requestRepair(spec,tests);
    if(repair!=null)return repair;
    if(permitted()&&remote(this)!=null)decision(spec,GoalRepairPolicy.Basis.MISSION,GoalRepairPolicy.Route.WAIT_CONNECTION);
   }
   String manifestHash=materialized?GoalProject.manifestDigest(new File(getFilesDir(),"goal-projects").toPath(),spec):"";
   synchronized(lock){if(running){
    boolean complete=permitted()&&materialized&&(!spec.testJs()||tests!=null&&tests.verified());
    if(complete){
     var finalReceipt=new GoalRepairPolicy.Receipt(GoalRecovery.pin(spec),new GoalRepairPolicy.Decision(GoalRepairPolicy.Basis.TARGET,GoalRepairPolicy.Route.COMPLETE));
     complete=store(this).edit().putString(LAST_PROJECT,spec.id()).putString(LAST_MANIFEST,spec.id()+"|"+manifestHash).putString(LAST_TEST,spec.id()+"|"+(spec.testJs()?tests.summary():"not_requested")).putString(LAST_MISSION,original.encode()).putString(REPAIR_RECEIPT,finalReceipt.encode()).remove(MISSION).remove(PROJECT).remove(RECOVERY).remove(REMOTE).commit();
    }
    if(!complete&&!awaitingCredit())disarm(this); // keep a valid recovery pin during payment interruption
    status=complete?"پروژه محلی "+spec.id()+"؛ فایل‌ها و هش‌ها تأیید شدند."+(spec.testJs()?" آزمون منطق JS: "+tests.summary()+"؛ نه ساخت یا نصب APK.":" اجرای کد درخواست نشده."):"پروژه "+spec.id()+" ناتمام؛ خروجی محلی حفظ شده."+(spec.testJs()?" آزمون JS: "+(tests==null?"انجام نشده":tests.summary()):"");
    running=false;
   }}
  return null;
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
     }else status="مرحله "+r.step()+" پس از "+r.attempts()+" تلاش "+("retry_wait".equals(r.state())?"در انتظار تلاش مجدد است.":"تأیید نشد.");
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
   boolean wasRunning=running;running=false;releaseLocalOnly();
   String request=planningRequest;planningRequest=null;if(request!=null)JarvisQueue.clearGoalProject(getFilesDir(),request);
   if(wasRunning&&saved!=null&&saved.phase()!=GoalCheckpoint.Phase.COMPLETE&&!persist(saved.phase(GoalCheckpoint.Phase.PAUSED)))status="ذخیره توقف تأیید نشد؛ آخرین رسید معتبر باقی می‌ماند.";
   else if(wasRunning||"هدف فعال نیست.".equals(status))status=why;
   if(worker!=null&&worker!=Thread.currentThread())worker.interrupt();
  }
 }
 @Override public void onDestroy(){
  boolean wasCreditInterrupted=awaitingCredit();
  pause(wasCreditInterrupted?"اعتبار پروژه پایان یافته؛ هدف محفوظ است.":"سرویس پایان یافت؛ مجوز اجرای جدید ذخیره نشده است.");
  if(receiverRegistered){unregisterReceiver(locked);receiverRegistered=false;}
  boolean retry;
  synchronized(PhoneGoalService.class){
   retry=instance==this&&wasCreditInterrupted&&renewalPending;
   if(instance==this){instance=null;active=false;renewalPending=false;}
  }
  stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
  if(retry)creditRenewed(getApplicationContext());
 }
}
