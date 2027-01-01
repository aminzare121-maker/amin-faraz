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
 static volatile VoiceDiagnostics.Phase phase=VoiceDiagnostics.Phase.OFF;
 private final Object lock=new Object(); private volatile AudioRecord record;private volatile boolean stop=false;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Handler main=new Handler(Looper.getMainLooper());
 private VoiceEngine engine;private DeviceExecutor executor;
 static boolean owner(Context c){KeyguardManager k=c.getSystemService(KeyguardManager.class);return c.getSharedPreferences("MainActivity",0).getBoolean("owner_setup",false)&&c.getSharedPreferences("voice_owner",0).contains("voice_template_v1")&&k!=null&&k.isDeviceSecure()&&!k.isDeviceLocked();}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){super.onCreate();engine=new VoiceEngine(this);executor=new DeviceExecutor(this);NotificationManager n=getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel(CHANNEL,"دستیار صوتی روشن",NotificationManager.IMPORTANCE_LOW));NotificationChannel results=new NotificationChannel(RESULTS,"نتیجه فرمان صوتی",NotificationManager.IMPORTANCE_HIGH);results.setLockscreenVisibility(Notification.VISIBILITY_SECRET);n.createNotificationChannel(results);}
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

 private void loop(){VoiceFrameGate vad=new VoiceFrameGate();short[] buf=new short[VoiceFrameGate.FRAME];ScreenControlService.Ticket ticket=null;
  try{while(running&&!handoff&&!stop&&owner(this)){
   synchronized(lock){if(record==null){record=VoiceEngine.newRecorder();record.startRecording();if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("mic");if(phase==VoiceDiagnostics.Phase.STARTING)stage(VoiceDiagnostics.Phase.LISTENING);}}
   AudioRecord r=record;if(r==null)break;int n=0;while(n<buf.length&&running&&!stop&&owner(this)){int k=r.read(buf,n,buf.length-n,AudioRecord.READ_BLOCKING);if(k<=0)throw new IllegalStateException("audio");n+=k;}
   if(n!=buf.length)break;boolean before=vad.isActive();float[] audio=vad.consume(buf);if(!before&&vad.isActive()){stage(VoiceDiagnostics.Phase.HEARD);ticket=ScreenControlService.captureLive();}VoiceDiagnostics.Phase rejected=VoiceDiagnostics.rejection(vad.takeRejection());if(rejected!=null){stage(rejected);ticket=null;}
   if(audio==null)continue;
   synchronized(lock){if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();record=null;}}
   float[] vec=null,ref=null;
   try{
    if(!running||!owner(this))continue;
    stage(VoiceDiagnostics.Phase.CHECKING_OWNER);
    try{vec=engine.embedding(audio);ref=engine.load();}catch(Exception|LinkageError e){stage(VoiceDiagnostics.Phase.OWNER_CHECK_ERROR);continue;}
    if(!SpeakerMath.accepts(ref,vec)){stage(VoiceDiagnostics.Phase.OWNER_MISMATCH);continue;}
    stage(VoiceDiagnostics.Phase.DECODING);
    String recognized;
    try{recognized=VoiceFrameGate.wakeCommand(engine.transcribe(audio));}catch(Exception|LinkageError e){stage(VoiceDiagnostics.Phase.ASR_ERROR);continue;}
    if(recognized==null){stage(VoiceDiagnostics.Phase.WAKE_MISMATCH);continue;}
    if(!running||!owner(this))continue;
    stage(VoiceDiagnostics.Phase.DISPATCHING);
    final ScreenControlService.Ticket target=ticket;CountDownLatch receipt=new CountDownLatch(1);
    java.util.concurrent.atomic.AtomicBoolean completed=new java.util.concurrent.atomic.AtomicBoolean();
    java.util.concurrent.atomic.AtomicBoolean eligible=new java.util.concurrent.atomic.AtomicBoolean(true);
    main.post(()->{try{if(eligible.compareAndSet(true,false)&&running&&!handoff&&owner(this)){executor.dispatch(recognized,target);completed.set(true);}}catch(RuntimeException e){stage(VoiceDiagnostics.Phase.DISPATCH_ERROR);}finally{receipt.countDown();}});
    if(!receipt.await(5,TimeUnit.SECONDS)||!completed.get()){eligible.set(false);stage(VoiceDiagnostics.Phase.DISPATCH_ERROR);handoff=true;break;}
    stage(VoiceDiagnostics.Phase.DISPATCHED);
   }finally{Arrays.fill(audio,0);if(vec!=null)Arrays.fill(vec,0);if(ref!=null)Arrays.fill(ref,0);ticket=null;}

  }}catch(Exception|LinkageError e){if(running&&!stop){stage(VoiceDiagnostics.Phase.MIC_ERROR);main.post(()->Toast.makeText(this,"میکروفون یا مدل متوقف شد؛ دستیار خاموش است.",Toast.LENGTH_LONG).show());}}
  finally{vad.reset();Arrays.fill(buf,(short)0);main.post(this::end);}
 }
 private void end(){if(stop)return;stop=true;running=false;if(phase!=VoiceDiagnostics.Phase.MIC_ERROR&&phase!=VoiceDiagnostics.Phase.BLOCKED&&phase!=VoiceDiagnostics.Phase.DISPATCH_ERROR)phase=VoiceDiagnostics.Phase.OFF;ScreenControlService.cancelAll();if(executor!=null)executor.clear();synchronized(lock){if(record!=null)try{record.stop();}catch(Exception ignored){}}stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){running=false;stop=true;if(phase!=VoiceDiagnostics.Phase.MIC_ERROR&&phase!=VoiceDiagnostics.Phase.BLOCKED&&phase!=VoiceDiagnostics.Phase.DISPATCH_ERROR)phase=VoiceDiagnostics.Phase.OFF;ScreenControlService.cancelAll();if(executor!=null)executor.clear();synchronized(lock){if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();record=null;}}worker.execute(()->engine.close());worker.shutdown();super.onDestroy();}
}
