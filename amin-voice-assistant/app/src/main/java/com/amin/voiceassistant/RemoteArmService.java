package com.amin.voiceassistant.owner;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.util.UUID;
import java.util.concurrent.*;
/** No mic, no raw audio, no screen capture, no arbitrary command execution. */
public final class RemoteArmService extends Service {
 static volatile boolean running=false,requestedOff=false;static volatile String status="بازوی Dot خاموش است.";
 static final String ON="com.amin.voiceassistant.owner.ARM_ON",OFF="com.amin.voiceassistant.owner.ARM_OFF";
 private final ExecutorService worker=Executors.newSingleThreadExecutor();private final ExecutorService wakeWorker=Executors.newSingleThreadExecutor();private volatile DotWakeListener wake;private static volatile DotWakeListener currentWake;
 private volatile boolean stop=false;private String session,challenge;private long started;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final BroadcastReceiver lock=new BroadcastReceiver(){public void onReceive(Context c,Intent i){end();}};
 static boolean owner(Context c){PowerManager p=c.getSystemService(PowerManager.class);return VoiceCommandService.owner(c)&&p!=null&&p.isInteractive();}
 boolean active(){return running&&!requestedOff&&!stop&&owner(this);}
 static void stopNow(Context c){requestedOff=true;running=false;DotWakeListener w=currentWake;if(w!=null)w.stop();ScreenControlService.cancelDotHandoff();c.stopService(new Intent(c,RemoteArmService.class));}
 static String wakeStatus(){DotWakeListener w=currentWake;return w==null?"بازو روشن؛ برای بیدارباش دسترسی میکروفون و انتخاب ChatGPT لازم است.":w.status;}

 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){super.onCreate();NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel("amin_remote_arm","بازوی اجرایی امین",NotificationManager.IMPORTANCE_LOW));IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);if(Build.VERSION.SDK_INT>=33)registerReceiver(lock,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(lock,f);}
 @Override public int onStartCommand(Intent i,int flags,int id){if(i==null||OFF.equals(i.getAction())){end();return START_NOT_STICKY;}if(!ON.equals(i.getAction())||running)return START_NOT_STICKY;
  if(!owner(this)||VoiceCommandService.running||!getSystemService(NotificationManager.class).areNotificationsEnabled()||(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)){status="گوشی باز، اعلان و خاموش بودن شنیدن محلی لازم است.";end();return START_NOT_STICKY;}
  requestedOff=false;session=UUID.randomUUID().toString();challenge=UUID.randomUUID().toString();started=System.currentTimeMillis();running=true;status="بازوی Dot روشن؛ بدون میکروفون.";
  boolean listen=checkSelfPermission("android.permission.RECORD_AUDIO")==PackageManager.PERMISSION_GRANTED&&ScreenControlService.dotReady();
  try{Notification n=new Notification.Builder(this,"amin_remote_arm").setSmallIcon(android.R.drawable.ic_menu_share).setContentTitle("بازوی Dot روشن است").setContentText(listen?"آماده «بیدار شو»؛ صدای محیط ارسال نمی‌شود.":"بازوی اجرایی؛ بدون شنیدن صدا").setContentIntent(PendingIntent.getActivity(this,51,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"خاموش",PendingIntent.getService(this,52,new Intent(this,RemoteArmService.class).setAction(OFF),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build()).build();
   if(Build.VERSION.SDK_INT>=29)startForeground(312,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC|(listen?ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE:0));else startForeground(312,n);
   if(listen){wake=new DotWakeListener(this);currentWake=wake;wakeWorker.execute(wake);}
   worker.execute(()->{try{while(active()){status=FolderBridge.pollArm(this,session,challenge,started,this::active);Thread.sleep(2000);}}catch(InterruptedException ignored){Thread.currentThread().interrupt();}finally{main.post(this::end);}});
  }catch(RuntimeException e){status="شروع بازوی اجرایی ناموفق.";end();}return START_NOT_STICKY;
 }
 private void end(){if(stop)return;stop=true;requestedOff=true;running=false;if(wake!=null)wake.stop();ScreenControlService.cancelDotHandoff();status="بازوی Dot خاموش است؛ فرمان تازه پذیرفته نمی‌شود.";stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){stop=true;requestedOff=true;running=false;if(wake!=null)wake.stop();if(currentWake==wake)currentWake=null;wakeWorker.shutdownNow();ScreenControlService.cancelDotHandoff();try{unregisterReceiver(lock);}catch(Exception ignored){}worker.shutdownNow();super.onDestroy();}
}
