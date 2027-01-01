package com.amin.voiceassistant.owner;
import android.app.role.RoleManager;
import android.content.*;
import android.os.*;
import android.service.voice.*;
import java.util.*;

public final class AminVoiceInteraction extends VoiceInteractionService {
 private static volatile AminVoiceInteraction ready;
 private static final Handler MAIN=new Handler(Looper.getMainLooper());
 private static Pending pending;
 static final class Pending {final String token=UUID.randomUUID().toString();final Intent launch;final long deadline=SystemClock.elapsedRealtime()+5000;Pending(Intent i){launch=new Intent(i);}}
 @Override public void onReady(){super.onReady();setDisabledShowContext(VoiceInteractionSession.SHOW_WITH_ASSIST|VoiceInteractionSession.SHOW_WITH_SCREENSHOT);ready=this;}
 @Override public void onShutdown(){if(ready==this)ready=null;pending=null;super.onShutdown();}
 static boolean allowed(Context c,Intent i){
  if(!VoiceCommandService.running||!VoiceCommandService.owner(c)||i==null||!Intent.ACTION_MAIN.equals(i.getAction())||!i.hasCategory(Intent.CATEGORY_LAUNCHER)||i.getComponent()==null||i.getData()!=null)return false;
  String pkg=i.getComponent().getPackageName();Set<String> apps=c.getSharedPreferences("MainActivity",0).getStringSet("allowed_app_packages",Collections.emptySet());
  if(!apps.contains(pkg)||Command.financial(pkg))return false;
  if(Build.VERSION.SDK_INT>=29){RoleManager rm=c.getSystemService(RoleManager.class);if(rm==null||!rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)||!rm.isRoleHeld(RoleManager.ROLE_ASSISTANT))return false;}
  return VoiceInteractionService.isActiveService(c,new ComponentName(c,AminVoiceInteraction.class));
 }
 static boolean launch(Context c,Intent i){AminVoiceInteraction service=ready;if(service==null||!allowed(c,i))return false;
  if(pending!=null&&SystemClock.elapsedRealtime()<pending.deadline)return false;
  Pending p=new Pending(i);pending=p;Bundle args=new Bundle();args.putString("amin_launch_token",p.token);
  try{service.showSession(args,0);MAIN.postDelayed(()->{if(pending==p)pending=null;},5000);return true;}catch(RuntimeException e){pending=null;return false;}
 }
 static Intent claim(Context c,String nonce){Pending p=pending;pending=null;if(p==null||nonce==null||!p.token.equals(nonce)||SystemClock.elapsedRealtime()>=p.deadline||!allowed(c,p.launch))return null;return p.launch;}
 static boolean unlockRole(Context c){
  if(Build.VERSION.SDK_INT>=29){RoleManager rm=c.getSystemService(RoleManager.class);if(rm==null||!rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)||!rm.isRoleHeld(RoleManager.ROLE_ASSISTANT))return false;}
  return VoiceInteractionService.isActiveService(c,new ComponentName(c,AminVoiceInteraction.class));
 }
 static void requestSecureUnlock(Context c,String token){AminVoiceInteraction svc=ready;if(svc==null||!unlockRole(c)||!VoiceCommandService.validUnlock(c,token))return;
  Bundle args=new Bundle();args.putString("amin_secure_unlock_token",token);try{svc.showSession(args,0);}catch(RuntimeException ignored){} // notification remains if the OS declines
 }
 static Intent secureUnlockIntent(Context c,String token){return unlockRole(c)&&VoiceCommandService.validUnlock(c,token)?new Intent(c,UnlockActivity.class).putExtra("token",token):null;}
 static void cancel(){pending=null;}
}
