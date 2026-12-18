package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.Intent;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class TunnelService extends Service {
 public static volatile boolean ready=false,active=false;
 private static volatile boolean localPeerConnected=false;
 public static boolean hasLocalPeer(){return localPeerConnected&&isReady();}
 public static volatile String state="خاموش؛ اتصال واقعی آزمایش نشده";
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Object lock=new Object();
 private java.lang.Process child; private volatile boolean stopping=false; private boolean running=false;
 private volatile String terminalFailure=null;
 private static volatile long startedElapsed=-1;
 private static volatile int allowedMinutes=10;
 public static boolean isReady(){return ready&&TunnelLifetime.unexpired(startedElapsed,SystemClock.elapsedRealtime(),allowedMinutes);}
 private final Runnable expiry=new Runnable(){public void run(){
  if(!TunnelLifetime.unexpired(startedElapsed,SystemClock.elapsedRealtime(),allowedMinutes)){ready=false;stopSelf();return;}
  runOrdinaryDiagnostics();
  h.postDelayed(this,500L);
 }};
 private boolean receiverRegistered=false;
 private int transportMinutes=10;
 private boolean localMode;
 private static volatile boolean ordinaryDiagnostics=false;
 private static volatile String localPairToken;
 // Called only by the owner-confirmed, non-exported-internal handoff in this APK.
 static String recoveryAddress(){String t=localPairToken;return ordinaryDiagnosticsEnabled()&&t!=null&&t.matches("[0-9a-f]{64}")?"ws://127.0.0.1:18765/?token="+t:null;}
 static long recoveryRemainingMs(){
  return ordinaryDiagnosticsEnabled()?Math.max(0,allowedMinutes*60000L-(SystemClock.elapsedRealtime()-startedElapsed)):0;
 }
 public static boolean ordinaryDiagnosticsEnabled(){return ordinaryDiagnostics&&isReady();}
 public static void revokeOrdinaryDiagnostics(){ordinaryDiagnostics=false;localPairToken=null;}
 private boolean unlocked(){KeyguardManager k=getSystemService(KeyguardManager.class);PowerManager p=getSystemService(PowerManager.class);return k!=null&&p!=null&&p.isInteractive()&&!k.isDeviceLocked()&&!k.isKeyguardLocked();}
 private void runOrdinaryDiagnostics(){
  if(!localMode||!hasLocalPeer()||!ordinaryDiagnosticsEnabled()||stopping||!unlocked())return;
  DeviceActionBridge.Proposal p=DeviceActionBridge.current(getFilesDir());
  if(p==null||!DeviceActionBridge.readOnly(p.action()))return;
  String result,completion="completed";
  try{switch(p.action()){
   case "status":result=PhoneActions.status(this);break;
   case "battery":result=PhoneActions.battery(this);break;
   case "storage":result=PhoneActions.storage(this);break;
   case "connection":result=PhoneActions.connection(this);break;
   case "diagnose":{var report=PhoneActions.diagnose(this,()->hasLocalPeer()&&ordinaryDiagnosticsEnabled()&&!stopping&&unlocked()&&p.equals(DeviceActionBridge.current(getFilesDir())));result=report.text();if(!report.complete())completion="failed";break;}
   default:return;
  }}catch(Exception e){completion="failed";result="عملیات محلی ناموفق بود.";}
  if(!hasLocalPeer()||!ordinaryDiagnosticsEnabled()||stopping||!unlocked())return;
  try{DeviceActionBridge.complete(getFilesDir(),p,completion,result);}catch(Exception ignored){}
 }
 private final BroadcastReceiver lockReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){revokeOrdinaryDiagnostics();JarvisQueue.clear(getFilesDir());if(localMode)stopSelf();}}};
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){super.onCreate();NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel("amin_tunnel","نشست تونل امین",NotificationManager.IMPORTANCE_LOW));
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(lockReceiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(lockReceiver,f);
  receiverRegistered=true;
 }
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null||"STOP".equals(i.getAction())){revokeOrdinaryDiagnostics();localPeerConnected=false;ready=false;JarvisQueue.clear(getFilesDir());stopSelf();return START_NOT_STICKY;}
  synchronized(lock){if(running)return START_NOT_STICKY;running=true;}active=true;terminalFailure=null;ready=false;localPeerConnected=false;JarvisQueue.clear(getFilesDir());
  String id=i.getStringExtra("id"),key=i.getStringExtra("key");
  final boolean local="local_ws".equals(i.getStringExtra("mode"));
  int minutes=TunnelLifetime.minutes(Build.VERSION.SDK_INT,i.getIntExtra("minutes",10)==1440);
  localMode=local;ordinaryDiagnostics=local&&i.getBooleanExtra("ordinary_diagnostics",false);localPairToken=ordinaryDiagnostics&&key!=null&&key.matches("[0-9a-f]{64}")?key:null;transportMinutes=minutes;allowedMinutes=minutes;startedElapsed=SystemClock.elapsedRealtime();
  i.removeExtra("key");i.removeExtra("id");i.removeExtra("minutes");i.removeExtra("mode");i.removeExtra("ordinary_diagnostics");
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,TunnelService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification n=new Notification.Builder(this,"amin_tunnel").setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("Amin MCP: نشست آزمایشی فعال").setContentText(ordinaryDiagnostics?"نشست مجاز: فرمان‌های تشخیصی فقط‌خواندنی؛ توقف از همین اعلان":"ارتباط تا "+minutes+" دقیقه؛ مجوز فرمان جداست").setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(null,"قطع تونل",stop).build()).build();
  startForeground(23,n);state="در حال شروع؛ هنوز اتصال تأیید نشده";
  h.postDelayed(expiry,1000L);
  new Thread(()->runChild(id,key,minutes,local),"amin-tunnel").start();return START_NOT_STICKY;
 }
 private void runChild(String id,String key,int minutes,boolean local){
  try{
   if(id==null||key==null)throw new IOException("missing config");
   File bin=new File(getApplicationInfo().nativeLibraryDir,"libamin_tunnel.so");
   ProcessBuilder pb=new ProcessBuilder(bin.getAbsolutePath());pb.redirectErrorStream(true);pb.directory(getFilesDir());
   pb.environment().remove("HTTP_PROXY");pb.environment().remove("HTTPS_PROXY");pb.environment().remove("ALL_PROXY");
   pb.environment().remove("http_proxy");pb.environment().remove("https_proxy");pb.environment().remove("all_proxy");
   pb.environment().remove("OPENAI_API_KEY");pb.environment().remove("CONTROL_PLANE_API_KEY");
   synchronized(lock){if(stopping)return;child=pb.start();}
   try(OutputStream out=child.getOutputStream()){out.write((new JSONObject().put("id",id).put("key",key).put("minutes",minutes).put("mode",local?"local_ws":"").toString()+"\n").getBytes(StandardCharsets.UTF_8));}
   try(BufferedReader br=new BufferedReader(new InputStreamReader(child.getInputStream(),StandardCharsets.UTF_8))){
    String line;while((line=br.readLine())!=null){
     if(line.equals("AMIN_START"))state="شروع شد؛ انتظار اتصال";
     else if(line.equals("AMIN_LOCAL_READY")&&local&&!stopping&&TunnelLifetime.unexpired(startedElapsed,SystemClock.elapsedRealtime(),allowedMinutes)){ready=true;state="پل محلی گوشی آماده است؛ اتصال افزونه و پاسخ واقعی هنوز تأیید نشده است.";}
     else if(line.equals("AMIN_LOCAL_PEER_CONNECTED")&&local&&!stopping&&isReady()){localPeerConnected=true;state="مرورگر مستقل گوشی به تونل محلی متصل شد؛ حساب ChatGPT و رفت‌وبرگشت هنوز نیازمند آزمون است.";}
     else if(line.equals("AMIN_LOCAL_PEER_DISCONNECTED")&&local){localPeerConnected=false;if(!stopping&&unlocked()&&ordinaryDiagnosticsEnabled())JarvisQueue.clearOnPeerLoss(getFilesDir());else JarvisQueue.clear(getFilesDir());if(!stopping&&isReady())state="مرورگر از پل جدا شد؛ فرمان‌های عادی لغو شدند. GOAL متنی معتبر می‌تواند در همان نشست بازیابی شود.";}
     else if(line.equals("AMIN_READY")&&!stopping&&TunnelLifetime.unexpired(startedElapsed,SystemClock.elapsedRealtime(),allowedMinutes)){ready=true;state="تونل آماده گزارش شده؛ آزمون echo و read_request از ChatGPT لازم است";}
     else if(line.equals("AMIN_RECONNECTING")&&!stopping){ready=false;JarvisQueue.clear(getFilesDir());state="اتصال قطع شد؛ در حال تلاش محدود برای اتصال مجدد؛ درخواست قبلی لغو شد";}
     else if(line.equals("AMIN_ECHO"))state="یک درخواست echo به گوشی رسید؛ پاسخ باید در چت دیده شود";
     else if(line.equals("AMIN_CLOCK_ERROR")){terminalFailure="ساعت معتبر نشست در دسترس نیست؛ اتصال متوقف شد.";state=terminalFailure;}
     else if(line.equals("AMIN_EXPIRED")){ready=false;state="مهلت مجاز اتصال پایان یافت.";}
     else if(line.equals("AMIN_CONFIG_ERROR")){terminalFailure="پیکربندی نامعتبر؛ شناسه و کلید تونل را بررسی کنید.";state=terminalFailure;}
     else if(line.equals("AMIN_CONNECT_ERROR")){terminalFailure="خطا در اتصال اینترنت یا مجوز تونل؛ نشست واقعی تأیید نشد.";state=terminalFailure;}
    }
   }
   child.waitFor();if(!stopping&&!state.contains("خطا")&&!state.contains("نامعتبر"))state="فرایند پایان یافت؛ نشست فعال نیست";
  }catch(Exception e){if(!stopping){terminalFailure="خطای اجرای نسخه بومی؛ اتصال برقرار نشد";state=terminalFailure;}}
  finally{ready=false;localPeerConnected=false;h.post(()->stopSelf());}
 }
 @Override public void onTaskRemoved(Intent rootIntent){
  // Closing the UI must revoke queued work even when the owner explicitly
  // chose to retain the transport. No authorization is granted here.
  revokeOrdinaryDiagnostics();JarvisQueue.clear(getFilesDir());
  if(localMode||!TunnelLifetime.keepAfterTaskRemoved(transportMinutes))stopSelf();
  super.onTaskRemoved(rootIntent);
 }
 @Override public void onDestroy(){revokeOrdinaryDiagnostics();localPeerConnected=false;ready=false;active=false;startedElapsed=-1;if(receiverRegistered){unregisterReceiver(lockReceiver);receiverRegistered=false;}JarvisQueue.clear(getFilesDir());h.removeCallbacks(expiry);synchronized(lock){stopping=true;if(child!=null){child.destroy();if(child.isAlive())child.destroyForcibly();}}
  stopForeground(STOP_FOREGROUND_REMOVE);state=terminalFailure!=null?terminalFailure:"خاموش؛ نشست قطع شده (آزمون رفت‌وبرگشت مستقل لازم است)";super.onDestroy();}
}
