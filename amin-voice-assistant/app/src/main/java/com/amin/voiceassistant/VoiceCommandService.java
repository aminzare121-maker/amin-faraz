package com.amin.voiceassistant.owner;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.media.AudioRecord;
import android.os.*;
import android.widget.Toast;
import java.util.*;
import java.util.concurrent.*;

public final class VoiceCommandService extends Service {
 static final String ON="com.amin.voiceassistant.owner.ON", OFF="com.amin.voiceassistant.owner.OFF";
 static final String CHANNEL="amin_voice_on", RESULTS="amin_voice_results";
 static volatile boolean running=false;static volatile boolean handoff=false;
 static volatile VoiceCommandService live;
 static volatile VoiceDiagnostics.Phase phase=VoiceDiagnostics.Phase.OFF;
 private final Object lock=new Object(); private volatile AudioRecord record;private volatile boolean stop=false;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Handler main=new Handler(Looper.getMainLooper());
 private VoiceEngine engine;private DeviceExecutor executor;
 static boolean setup(Context c){KeyguardManager k=c.getSystemService(KeyguardManager.class);return c.getSharedPreferences("MainActivity",0).getBoolean("owner_setup",false)&&k!=null&&k.isDeviceSecure();}
 static boolean locked(Context c){KeyguardManager k=c.getSystemService(KeyguardManager.class);return k==null||k.isDeviceLocked()||k.isKeyguardLocked();}
 static boolean owner(Context c){return setup(c)&&!locked(c);}
 private boolean audible(){PowerManager p=getSystemService(PowerManager.class);return p!=null&&p.isInteractive()&&setup(this)&&(!locked(this)||engine.enrolled());}
 private volatile long stateEpoch=0;
 private final BroadcastReceiver lockEvents=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){stateEpoch++;clarification=null;MicGrant.clear();cancelUnlock();synchronized(lock){if(record!=null)try{record.stop();}catch(Exception ignored){}}if(executor!=null)executor.clear();ScreenControlService.cancelAll();}};
 private static volatile String clarification;private static volatile long clarificationUntil;private static volatile List<SemanticRank.Candidate> clarificationChoices=Collections.emptyList();
 private static String unlockToken;private static long unlockUntil;
 static String pendingClarification(){return running&&SystemClock.elapsedRealtime()<clarificationUntil?clarification:null;}
 static List<SemanticRank.Candidate> choices(){return clarificationChoices;}
 static void clearClarification(){clarificationChoices=Collections.emptyList();clarification=null;clarificationUntil=0;VoiceCommandService s=live;if(s!=null)s.getSystemService(NotificationManager.class).cancel(307);}
 static boolean corrected(Context c,String text){VoiceCommandService s=live;String command=Conversation.command(text);if(s==null||!running||!owner(c)||pendingClarification()==null||!Conversation.clarificationSafe(command))return false;String prior=pendingClarification();CorrectionMemory.remember(c,prior,command);clearClarification();s.executor.dispatch(command,null);s.stage(VoiceDiagnostics.Phase.DISPATCHED);return true;}
 static void clarify(String raw){VoiceCommandService s=live;if(s!=null)s.ask(raw);}
 private void ask(String raw){ask(raw,Collections.emptyList());}
 private void ask(String raw,List<SemanticRank.Candidate> options){if(!owner(this)||!running||pendingClarification()!=null)return;
  clarificationChoices=Collections.unmodifiableList(new ArrayList<>(options));clarification=ScreenGate.sensitive(raw)?"":Command.normalize(raw);clarificationUntil=SystemClock.elapsedRealtime()+120000;stage(VoiceDiagnostics.Phase.CLARIFY);
  // Even an empty transcript can be corrected; no transcript appears in notifications.
  PendingIntent pi=PendingIntent.getActivity(this,7,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  getSystemService(NotificationManager.class).notify(307,new Notification.Builder(this,RESULTS).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("منظورت را توضیح بده").setContentText("برای اصلاح فرمان نامفهوم، لمس کن.").setContentIntent(pi).setAutoCancel(true).setTimeoutAfter(120000).setVisibility(Notification.VISIBILITY_SECRET).build());
 }
 private void cancelUnlock(){synchronized(VoiceCommandService.class){unlockToken=null;unlockUntil=0;}getSystemService(NotificationManager.class).cancel(308);}
 static synchronized boolean validUnlock(Context c,String token){return VoiceRoute.claim(running,setup(c),locked(c),token,unlockToken,SystemClock.elapsedRealtime(),unlockUntil);}
 static synchronized boolean claimUnlock(Context c,String token){if(!validUnlock(c,token))return false;unlockToken=null;unlockUntil=0;NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm!=null)nm.cancel(308);return true;}
 private void requestUnlock(long epoch,boolean speakerMatched){if(!VoiceRoute.request(running,setup(this),locked(this),engine.enrolled(),stateEpoch==epoch,audible(),speakerMatched))return;
  synchronized(VoiceCommandService.class){if(unlockToken!=null&&SystemClock.elapsedRealtime()<unlockUntil)return;unlockToken=UUID.randomUUID().toString();unlockUntil=SystemClock.elapsedRealtime()+20000;
   Intent i=new Intent(this,UnlockActivity.class).putExtra("token",unlockToken);
   PendingIntent pi=PendingIntent.getActivity(this,8,i,PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_CANCEL_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   getSystemService(NotificationManager.class).notify(308,new Notification.Builder(this,"amin_voice_unlock").setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("درخواست باز کردن قفل").setContentText("لمس کن و با روش امن اندروید تأیید کن.").setContentIntent(pi).setAutoCancel(true).setTimeoutAfter(20000).setVisibility(Notification.VISIBILITY_PUBLIC).build());
   AminVoiceInteraction.requestSecureUnlock(this,unlockToken);
  }stage(VoiceDiagnostics.Phase.UNLOCK_REQUEST);
 }
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){super.onCreate();engine=new VoiceEngine(this);executor=new DeviceExecutor(this);NotificationManager n=getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel(CHANNEL,"دستیار صوتی روشن",NotificationManager.IMPORTANCE_LOW));NotificationChannel results=new NotificationChannel(RESULTS,"نتیجه فرمان صوتی",NotificationManager.IMPORTANCE_HIGH);results.setLockscreenVisibility(Notification.VISIBILITY_SECRET);n.createNotificationChannel(results);NotificationChannel unlock=new NotificationChannel("amin_voice_unlock","درخواست صوتی باز کردن قفل",NotificationManager.IMPORTANCE_HIGH);n.createNotificationChannel(unlock);
  IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_USER_PRESENT);if(Build.VERSION.SDK_INT>=33)registerReceiver(lockEvents,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(lockEvents,f);live=this;}
 @Override public int onStartCommand(Intent i,int flags,int id){if(i==null||OFF.equals(i.getAction())){MicGrant.clear();phase=VoiceDiagnostics.Phase.OFF;end();return START_NOT_STICKY;}
  if(!ON.equals(i.getAction())||running){return START_NOT_STICKY;}
  if(!owner(this)||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED||!getSystemService(NotificationManager.class).areNotificationsEnabled()||(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)){phase=VoiceDiagnostics.Phase.BLOCKED;end();return START_NOT_STICKY;}
  try{phase=VoiceDiagnostics.Phase.STARTING;Notification notification=notification();
   if(Build.VERSION.SDK_INT>=29)startForeground(301,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);else startForeground(301,notification);MicGrant.clear();handoff=false;running=true;worker.execute(this::loop);
  }catch(RuntimeException e){phase=VoiceDiagnostics.Phase.MIC_ERROR;end();}return START_NOT_STICKY;
 }
 private Notification notification(){return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("دستیار امین روشن است").setContentText(phase.label).setStyle(new Notification.BigTextStyle().bigText(phase.label)).setOnlyAlertOnce(true).setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE)
    .setContentIntent(PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE))
    .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"خاموش کردن",PendingIntent.getService(this,2,new Intent(this,VoiceCommandService.class).setAction(OFF),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build()).build();
 }
 private void stage(VoiceDiagnostics.Phase next){if(next==null||phase==next||!running||stop)return;phase=next;main.post(()->{if(running&&!stop)try{getSystemService(NotificationManager.class).notify(301,notification());}catch(RuntimeException ignored){}});}

 private void releaseMic(){synchronized(lock){if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();record=null;}}}
 private void loop(){NeuralSpeechGate vad=null;short[] buf=new short[VoiceFrameGate.FRAME];ScreenControlService.Ticket ticket=null;boolean lastLocked=locked(this);long previousEpoch=stateEpoch;
  try{vad=new NeuralSpeechGate(this);while(running&&!handoff&&!stop&&setup(this)){
   boolean nowLocked=locked(this);long epoch=stateEpoch;
   if(nowLocked!=lastLocked||epoch!=previousEpoch){vad.reset();ticket=null;releaseMic();lastLocked=nowLocked;previousEpoch=epoch;main.post(()->{if(executor!=null)executor.clear();clearClarification();ScreenControlService.cancelAll();});}
   if(!audible()||(!nowLocked&&pendingClarification()!=null)){releaseMic();vad.reset();ticket=null;if(nowLocked)stage(VoiceDiagnostics.Phase.LOCK_WAIT);Thread.sleep(250);continue;}
   synchronized(lock){if(record==null){record=VoiceEngine.newRecorder();record.startRecording();if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("mic");stage(nowLocked?VoiceDiagnostics.Phase.LOCK_WAIT:VoiceDiagnostics.Phase.LISTENING);}}
   AudioRecord r=record;if(r==null)break;int n=0;while(n<buf.length&&running&&!stop&&audible()&&locked(this)==nowLocked&&stateEpoch==epoch){int k=r.read(buf,n,buf.length-n,AudioRecord.READ_BLOCKING);if(k<=0){if(stateEpoch!=epoch||!audible()||stop||locked(this)!=nowLocked)break;throw new IllegalStateException("audio");}n+=k;}
   if(n!=buf.length||stateEpoch!=epoch||locked(this)!=nowLocked){vad.reset();ticket=null;releaseMic();continue;}
   boolean before=vad.isActive();float[] audio=vad.consume(buf);if(!before&&vad.isActive()){if(!nowLocked){stage(VoiceDiagnostics.Phase.HEARD);ticket=ScreenControlService.captureLive();}}
   if(audio==null)continue;releaseMic();
   float[] vec=null,ref=null;
   try{
    if(!running||!audible()||stateEpoch!=epoch||locked(this)!=nowLocked)continue;
    if(!nowLocked)stage(VoiceDiagnostics.Phase.DECODING);
    String spoken;
    try{spoken=engine.transcribe(audio);}catch(Exception|LinkageError e){if(!nowLocked)stage(VoiceDiagnostics.Phase.ASR_ERROR);continue;}
    if(!running||!audible()||stateEpoch!=epoch||locked(this)!=nowLocked)continue;
    if(!SpeechTextGate.plausible(spoken)){if(!nowLocked)stage(VoiceDiagnostics.Phase.LISTENING);continue;}
    if(!nowLocked&&MainActivity.visible&&OwnerChatDraft.active(SystemClock.elapsedRealtime())){
      if(!SpeechTextGate.ambientOnly(spoken))OwnerChatDraft.capture(owner(this),MainActivity.visible,true,SystemClock.elapsedRealtime(),spoken);
      stage(VoiceDiagnostics.Phase.LISTENING);continue;
    }
    VoiceRoute.Action route=VoiceRoute.route(nowLocked,spoken);
    if(route==VoiceRoute.Action.IGNORE)continue;
    if(route==VoiceRoute.Action.CHECK_UNLOCK_VOICE){
      stage(VoiceDiagnostics.Phase.CHECKING_OWNER);
      try{vec=engine.embedding(audio);ref=engine.load();}catch(Exception|LinkageError e){stage(VoiceDiagnostics.Phase.OWNER_CHECK_ERROR);continue;}
      if(!SpeakerMath.accepts(ref,vec)){stage(VoiceDiagnostics.Phase.OWNER_MISMATCH);continue;}
      main.post(()->{requestUnlock(epoch,true);});continue;
    }
    if(!owner(this))continue;
    if(route==VoiceRoute.Action.ALREADY_UNLOCKED){main.post(()->Toast.makeText(this,"گوشی هم‌اکنون باز است.",Toast.LENGTH_SHORT).show());continue;}
    String recognized=Conversation.command(spoken);
    if(!Conversation.understood(recognized)){
      if(SpeechTextGate.ambientOnly(spoken)){stage(VoiceDiagnostics.Phase.LISTENING);continue;}
      // Understand contextual meaning using the offline transformer, never guessing
      // a sensitive action. Explicit read-only battery queries may execute.
      stage(VoiceDiagnostics.Phase.SEMANTIC);
      SemanticRank.Candidate learned=CorrectionMemory.lookup(this,spoken);
      List<SemanticRank.Candidate> options=learned==null?SemanticModel.suggest(this,spoken):Collections.singletonList(learned);
      String direct=learned!=null?CorrectionPolicy.direct(learned):SemanticRank.direct(spoken,options);
      if(direct==null){if(SpeechTextGate.mayClarify(spoken,MainActivity.visible)||!options.isEmpty())main.post(()->{if(stateEpoch==epoch&&owner(this))ask(spoken,options);});continue;}
      recognized=direct;
    }
    final String commandToExecute=recognized;
    stage(VoiceDiagnostics.Phase.DISPATCHING);
    final ScreenControlService.Ticket target=ticket;CountDownLatch receipt=new CountDownLatch(1);
    java.util.concurrent.atomic.AtomicBoolean completed=new java.util.concurrent.atomic.AtomicBoolean();
    java.util.concurrent.atomic.AtomicBoolean eligible=new java.util.concurrent.atomic.AtomicBoolean(true);
    main.post(()->{try{if(eligible.compareAndSet(true,false)&&running&&!handoff&&owner(this)&&stateEpoch==epoch){executor.dispatch(commandToExecute,target);completed.set(true);}}catch(RuntimeException e){stage(VoiceDiagnostics.Phase.DISPATCH_ERROR);}finally{receipt.countDown();}});
    if(!receipt.await(5,TimeUnit.SECONDS)||!completed.get()){eligible.set(false);if(stateEpoch!=epoch||!owner(this))continue;stage(VoiceDiagnostics.Phase.DISPATCH_ERROR);handoff=true;break;}
    stage(VoiceDiagnostics.Phase.DISPATCHED);
   }finally{Arrays.fill(audio,0);if(vec!=null)Arrays.fill(vec,0);if(ref!=null)Arrays.fill(ref,0);ticket=null;}
  }}catch(Exception|LinkageError e){if(running&&!stop){stage(VoiceDiagnostics.Phase.MIC_ERROR);main.post(()->Toast.makeText(this,"میکروفون یا مدل متوقف شد؛ دستیار خاموش است.",Toast.LENGTH_LONG).show());}}
  finally{if(vad!=null)vad.close();Arrays.fill(buf,(short)0);releaseMic();main.post(this::end);}
 }
 private void end(){if(stop)return;stop=true;running=false;clearClarification();cancelUnlock();if(phase!=VoiceDiagnostics.Phase.MIC_ERROR&&phase!=VoiceDiagnostics.Phase.BLOCKED&&phase!=VoiceDiagnostics.Phase.DISPATCH_ERROR)phase=VoiceDiagnostics.Phase.OFF;ScreenControlService.cancelAll();if(executor!=null)executor.clear();synchronized(lock){if(record!=null)try{record.stop();}catch(Exception ignored){}}stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){running=false;stop=true;clearClarification();cancelUnlock();if(live==this)live=null;try{unregisterReceiver(lockEvents);}catch(Exception ignored){}if(phase!=VoiceDiagnostics.Phase.MIC_ERROR&&phase!=VoiceDiagnostics.Phase.BLOCKED&&phase!=VoiceDiagnostics.Phase.DISPATCH_ERROR)phase=VoiceDiagnostics.Phase.OFF;ScreenControlService.cancelAll();if(executor!=null)executor.clear();synchronized(lock){if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();record=null;}}worker.execute(()->{engine.close();SemanticModel.close();});worker.shutdown();super.onDestroy();}
}

