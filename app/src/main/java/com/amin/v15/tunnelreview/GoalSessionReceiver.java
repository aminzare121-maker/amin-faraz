package com.amin.v15.tunnelreview;
import android.content.*;
/** Same-app explicit event from the trusted visible browser after owner bind. */
public final class GoalSessionReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if("com.amin.jarvis.GOAL_SESSION_BOUND".equals(i.getAction()))PhoneGoalService.resumeRemote(c,i.getStringExtra("conversation"));
  else if("com.amin.jarvis.TASK_SESSION_BOUND".equals(i.getAction())){
   android.app.KeyguardManager k=c.getSystemService(android.app.KeyguardManager.class);
   android.os.PowerManager p=c.getSystemService(android.os.PowerManager.class);
   String path=i.getStringExtra("conversation");
   if(k==null||p==null||!p.isInteractive()||k.isDeviceLocked()||k.isKeyguardLocked()||!TunnelService.hasLocalPeer()||!TunnelService.ordinaryDiagnosticsEnabled()||!GoalRecovery.conversation(path))return;
   try{JarvisQueue.publishConnectionProbe(c.getFilesDir(),RoundTripProbe.nonce(),path);TunnelService.state="آزمون ارتباط واقعی همین گفتگو در صف ثبت شد؛ منتظر نتیجه باتری و بازگشت شناسه.";}
   catch(Exception e){TunnelService.state="آزمون تازه ثبت نشد؛ درخواست موجود حفظ شده است.";}
  }
 }
}
