package com.amin.voiceassistant.owner;
import android.content.*;
import android.os.SystemClock;
import java.util.*;
final class MicGrant {
 private static String pkg;private static long until;
 static synchronized void stage(String p){pkg=p;until=SystemClock.elapsedRealtime()+12000;}
 static synchronized void clear(){pkg=null;until=0;}
 static synchronized String consume(Context c,int uid){if(pkg==null||SystemClock.elapsedRealtime()>=until||!VoiceCommandService.owner(c)){clear();return null;}String[] names=c.getPackageManager().getPackagesForUid(uid);if(names==null||names.length!=1||!pkg.equals(names[0]))return null;Set<String> allowed=c.getSharedPreferences("MainActivity",0).getStringSet("allowed_app_packages",Collections.emptySet());String result=ScreenGate.safePackage(pkg,allowed,c.getPackageName())&&ScreenControlService.targetActive(pkg)?pkg:null;clear();return result;}
}
