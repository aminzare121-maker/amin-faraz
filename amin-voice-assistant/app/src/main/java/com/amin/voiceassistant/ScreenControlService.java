package com.amin.voiceassistant;
import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.content.*;
import android.os.*;
import android.view.accessibility.*;
import android.widget.Toast;
import java.util.*;

public final class ScreenControlService extends AccessibilityService {
 static final String OPT="screen_opt_in", PREF="MainActivity", TOKEN="screen_voice_token";
 private static ScreenControlService live;
 static final class Ticket {final String nonce,pkg;final int window;final long expires;Ticket(String p,int w){nonce=UUID.randomUUID().toString();pkg=p;window=w;expires=SystemClock.elapsedRealtime()+90000;}}
 private Ticket offered,claimed;private Job pending;
 private static final class Job {final Ticket ticket;final Command command;final long deadline;Job(Ticket t,Command c){ticket=t;command=c;deadline=SystemClock.elapsedRealtime()+6000;}}
 private final Handler h=new Handler(Looper.getMainLooper());
 private AccessibilityButtonController.AccessibilityButtonCallback callback;
 private Set<String> allowed(){return new HashSet<>(getSharedPreferences(PREF,0).getStringSet("allowed_app_packages",Collections.emptySet()));}
 private boolean authorized(){KeyguardManager k=getSystemService(KeyguardManager.class);SharedPreferences p=getSharedPreferences(PREF,0);return p.getBoolean("owner_setup",false)&&p.getBoolean(OPT,false)&&getSharedPreferences("voice_owner",0).contains("voice_template_v1")&&k!=null&&k.isDeviceSecure()&&!k.isDeviceLocked();}
 @Override protected void onServiceConnected(){super.onServiceConnected();live=this;refreshScope();callback=new AccessibilityButtonController.AccessibilityButtonCallback(){@Override public void onClicked(AccessibilityButtonController c){requestVoice();}};getAccessibilityButtonController().registerAccessibilityButtonCallback(callback,h);}
 static void updateScope(){if(live!=null)live.refreshScope();}
 private void refreshScope(){AccessibilityServiceInfo info=getServiceInfo();if(info==null)return;ArrayList<String> p=new ArrayList<>();for(String app:allowed())if(ScreenGate.safePackage(app,allowed(),getPackageName()))p.add(app);if(p.isEmpty())p.add(getPackageName());info.packageNames=p.toArray(new String[0]);setServiceInfo(info);if(!authorized()){offered=null;claimed=null;pending=null;}}
 private void say(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 private void requestVoice(){long now=SystemClock.elapsedRealtime();if(offered!=null&&now>=offered.expires)offered=null;if(claimed!=null&&now>=claimed.expires)claimed=null;if(!authorized()||pending!=null||offered!=null||claimed!=null){say("کنترل صفحه فعال نیست یا فرمان قبلی در جریان است.");return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null){say("صفحه قابل کنترل نیست.");return;}
  String pkg=root.getPackageName()==null?"":root.getPackageName().toString();
  if(!ScreenGate.safePackage(pkg,allowed(),getPackageName())){say("این برنامه در محدوده کنترل مجاز نیست.");return;}
  offered=new Ticket(pkg,root.getWindowId());claimed=null;
  try{Intent i=new Intent(this,MainActivity.class).putExtra(TOKEN,offered.nonce).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NEW_DOCUMENT|Intent.FLAG_ACTIVITY_MULTIPLE_TASK);startActivity(i);}
  catch(Exception e){offered=null;say("باز کردن رابط فرمان صوتی ممکن نشد.");}}
 static Ticket claim(String nonce){ScreenControlService s=live;if(s==null||!s.authorized()||s.offered==null||nonce==null||!s.offered.nonce.equals(nonce)||SystemClock.elapsedRealtime()>=s.offered.expires)return null;s.claimed=s.offered;s.offered=null;return s.claimed;}
 static boolean queue(Ticket t,Command c){ScreenControlService s=live;if(s==null||t==null||t!=s.claimed||!s.authorized()||SystemClock.elapsedRealtime()>=t.expires||!ScreenGate.screenCommand(c.kind)||s.pending!=null)return false;s.claimed=null;s.pending=new Job(t,c);s.h.postDelayed(s::attempt,400);return true;}
 static void cancel(Ticket t){ScreenControlService s=live;if(s!=null&&t!=null&&s.claimed==t)s.claimed=null;}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(pending!=null)h.postDelayed(this::attempt,250);}
 @Override public void onInterrupt(){offered=null;claimed=null;pending=null;h.removeCallbacksAndMessages(null);}
 @Override public void onDestroy(){if(callback!=null)try{getAccessibilityButtonController().unregisterAccessibilityButtonCallback(callback);}catch(Exception ignored){}onInterrupt();if(live==this)live=null;super.onDestroy();}
 private void attempt(){Job j=pending;if(j==null)return;if(!authorized()||SystemClock.elapsedRealtime()>=j.deadline){pending=null;say("فرمان صفحه لغو شد؛ نشست یا اجازه معتبر نبود.");return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||root.getPackageName()==null||!j.ticket.pkg.contentEquals(root.getPackageName())||root.getWindowId()!=j.ticket.window){h.postDelayed(this::attempt,300);return;}
  if(!ScreenGate.safePackage(j.ticket.pkg,allowed(),getPackageName())){pending=null;say("صفحه خارج از محدوده مجاز است.");return;}
  pending=null; // No automatic replay, including false return or exception.
  try{List<AccessibilityNodeInfo> nodes=new ArrayList<>();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(root);ArrayList<String> phoneTexts=new ArrayList<>();
   while(!q.isEmpty()){if(nodes.size()>=250){say("صفحه بزرگ یا مبهم؛ اجرا نشد.");return;}AccessibilityNodeInfo n=q.removeFirst();nodes.add(n);
    if(n.isVisibleToUser()){
     if(n.isPassword()){say("صفحه حساس است؛ اجرا نشد.");return;}
     CharSequence tx=n.getText(),desc=n.getContentDescription();
     for(CharSequence s:new CharSequence[]{tx,desc})if(s!=null){if(s.length()>300||ScreenGate.sensitive(s.toString())){say("صفحه حساس یا نامطمئن؛ اجرا نشد.");return;}if(j.command.kind==Command.Kind.SCREEN_NUMBER)phoneTexts.add(s.toString());}
    }
    for(int k=0;k<n.getChildCount();k++){if(q.size()+nodes.size()>=250){say("صفحه بزرگ یا مبهم؛ اجرا نشد.");return;}AccessibilityNodeInfo child=n.getChild(k);if(child!=null)q.add(child);}
   }
   // Screen identity must still match immediately before execution.
   AccessibilityNodeInfo now=getRootInActiveWindow();if(now==null||now.getPackageName()==null||!j.ticket.pkg.contentEquals(now.getPackageName())||now.getWindowId()!=j.ticket.window||!authorized()){say("صفحه تغییر کرد؛ اجرا نشد.");return;}
   if(j.command.kind==Command.Kind.SCREEN_NUMBER){String num=ScreenGate.onePhone(phoneTexts);say(num==null?"یک شماره موبایل قابل‌مشاهده و یکتا یافت نشد.":"شماره قابل‌مشاهده: "+num);return;}
   if(j.command.kind==Command.Kind.SCREEN_BACK||j.command.kind==Command.Kind.SCREEN_HOME){boolean ok=performGlobalAction(j.command.kind==Command.Kind.SCREEN_BACK?GLOBAL_ACTION_BACK:GLOBAL_ACTION_HOME);say(ok?"فرمان ناوبری به سیستم تحویل شد.":"فرمان ناوبری تأیید نشد.");return;}
   List<AccessibilityNodeInfo> matches=new ArrayList<>();
   for(AccessibilityNodeInfo n:nodes){if(!n.isEnabled()||!n.isVisibleToUser())continue;
    if(j.command.kind==Command.Kind.SCREEN_CLICK){String tx=Command.normalize(n.getText()==null?"":n.getText().toString()),desc=Command.normalize(n.getContentDescription()==null?"":n.getContentDescription().toString());if(ScreenGate.safeLabel(j.command.value)&&n.isClickable()&&(tx.equals(j.command.value)||desc.equals(j.command.value)))matches.add(n);}
    else if(n.isScrollable())matches.add(n);
   }
   if(matches.size()!=1){say("کنترل یکتا یافت نشد؛ اجرا نشد.");return;}
   int action=j.command.kind==Command.Kind.SCREEN_CLICK?AccessibilityNodeInfo.ACTION_CLICK:j.command.kind==Command.Kind.SCREEN_DOWN?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
   say(matches.get(0).performAction(action)?"فرمان صفحه به اندروید تحویل شد.":"انجام فرمان تأیید نشد.");
  }catch(RuntimeException e){say("خطای کنترل صفحه؛ فرمان تکرار نشد.");}
 }
}
