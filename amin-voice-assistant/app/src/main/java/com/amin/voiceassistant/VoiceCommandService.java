package com.amin.voiceassistant;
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
 static final String ON="com.amin.voiceassistant.ON", OFF="com.amin.voiceassistant.OFF";
 static final String CHANNEL="amin_voice_on", RESULTS="amin_voice_results";
 static volatile boolean running=false;static volatile boolean handoff=false;
 private final Object lock=new Object(); private volatile AudioRecord record;private volatile boolean stop=false;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Handler main=new Handler(Looper.getMainLooper());
 private VoiceEngine engine;private DeviceExecutor executor;
 static boolean owner(Context c){KeyguardManager k=c.getSystemService(KeyguardManager.class);return c.getSharedPreferences("MainActivity",0).getBoolean("owner_setup",false)&&c.getSharedPreferences("voice_owner",0).contains("voice_template_v1")&&k!=null&&k.isDeviceSecure()&&!k.isDeviceLocked();}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){super.onCreate();engine=new VoiceEngine(this);executor=new DeviceExecutor(this);NotificationManager n=getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel(CHANNEL,"دستیار صوتی روشن",NotificationManager.IMPORTANCE_LOW));NotificationChannel results=new NotificationChannel(RESULTS,"نتیجه فرمان صوتی",NotificationManager.IMPORTANCE_HIGH);results.setLockscreenVisibility(Notification.VISIBILITY_SECRET);n.createNotificationChannel(results);}
 @Override public int onStartCommand(Intent i,int flags,int id){if(i==null||OFF.equals(i.getAction())){MicGrant.clear();end();return START_NOT_STICKY;}
  if(!ON.equals(i.getAction())||running){return START_NOT_STICKY;}
  if(!owner(this)||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED||!getSystemService(NotificationManager.class).areNotificationsEnabled()||(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)){end();return START_NOT_STICKY;}
  try{Notification notification=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("دستیار امین روشن است").setContentText("گوش دادن محلی؛ بگو «دستیار امین ...»").setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE)
    .setContentIntent(PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE))
    .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"خاموش کردن",PendingIntent.getService(this,2,new Intent(this,VoiceCommandService.class).setAction(OFF),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build()).build();
   if(Build.VERSION.SDK_INT>=29)startForeground(301,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);else startForeground(301,notification);MicGrant.clear();handoff=false;running=true;worker.execute(this::loop);
  }catch(RuntimeException e){end();}return START_NOT_STICKY;
 }
 private void loop(){VoiceFrameGate vad=new VoiceFrameGate();short[] buf=new short[VoiceFrameGate.FRAME];ScreenControlService.Ticket ticket=null;
  try{while(running&&!handoff&&!stop&&owner(this)){
   synchronized(lock){if(record==null){record=VoiceEngine.newRecorder();record.startRecording();}}
   AudioRecord r=record;if(r==null)break;int n=0;while(n<buf.length&&running&&!stop&&owner(this)){int k=r.read(buf,n,buf.length-n,AudioRecord.READ_BLOCKING);if(k<=0)throw new IllegalStateException("audio");n+=k;}
   if(n!=buf.length)break;boolean before=vad.isActive();float[] audio=vad.consume(buf);if(!before&&vad.isActive())ticket=ScreenControlService.captureLive();
   if(audio==null)continue;
   synchronized(lock){if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();record=null;}}
   float[] vec=null,ref=null;try{if(running&&owner(this)){vec=engine.embedding(audio);ref=engine.load();if(SpeakerMath.accepts(ref,vec)){String recognized=VoiceFrameGate.wakeCommand(engine.transcribe(audio));if(recognized!=null&&running&&owner(this)){final ScreenControlService.Ticket target=ticket;CountDownLatch receipt=new CountDownLatch(1);main.post(()->{try{if(running&&owner(this))executor.dispatch(recognized,target);}finally{receipt.countDown();}});if(!receipt.await(5,TimeUnit.SECONDS)){handoff=true;break;}}}}}
   catch(Exception|LinkageError e){/* reject malformed/short samples without retaining audio */}finally{Arrays.fill(audio,0);if(vec!=null)Arrays.fill(vec,0);if(ref!=null)Arrays.fill(ref,0);ticket=null;}
  }}catch(Exception|LinkageError e){main.post(()->Toast.makeText(this,"میکروفون یا مدل متوقف شد؛ دستیار خاموش است.",Toast.LENGTH_LONG).show());}
  finally{vad.reset();Arrays.fill(buf,(short)0);main.post(this::end);}
 }
 private void end(){if(stop)return;stop=true;running=false;ScreenControlService.cancelAll();if(executor!=null)executor.clear();synchronized(lock){if(record!=null)try{record.stop();}catch(Exception ignored){}}stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){running=false;stop=true;ScreenControlService.cancelAll();if(executor!=null)executor.clear();synchronized(lock){if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();record=null;}}worker.execute(()->engine.close());worker.shutdown();super.onDestroy();}
}
