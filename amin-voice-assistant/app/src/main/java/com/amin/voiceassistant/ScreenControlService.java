package com.amin.voiceassistant.owner;
import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.content.*;
import android.os.*;
import android.view.accessibility.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.TextAttribute;
import android.widget.Toast;
import java.util.*;

public final class ScreenControlService extends AccessibilityService {
 static final String OPT="screen_opt_in", PREF="MainActivity", TOKEN="screen_voice_token";
 private static volatile ScreenControlService live;private static volatile String lastResult="هنوز فرمان تایپ آزموده نشده است.";
 static final class EditorTicket {final long epoch;final String pkg;final int field,type;final String hint;EditorTicket(long e,EditorInfo i){epoch=e;pkg=i.packageName;field=i.fieldId;type=i.inputType;hint=i.hintText==null?"":i.hintText.toString();}}
 private volatile EditorTicket currentEditor;private long editorEpoch=0;
 static final class Ticket {final String nonce,pkg;final int window;final long expires;final EditorTicket editor;Ticket(String p,int w,EditorTicket e){nonce=UUID.randomUUID().toString();pkg=p;window=w;editor=e;expires=SystemClock.elapsedRealtime()+90000;}}
 private volatile Job pending;
 private static final class Job {final Ticket ticket;final Command command;final long deadline;Job(Ticket t,Command c){ticket=t;command=c;deadline=SystemClock.elapsedRealtime()+6000;}}
 private final Handler h=new Handler(Looper.getMainLooper());
 private final DotHandoffController dotHandoff=new DotHandoffController(this,h);
 
 private Set<String> allowed(){return new HashSet<>(getSharedPreferences(PREF,0).getStringSet("allowed_app_packages",Collections.emptySet()));}
 private boolean authorized(){KeyguardManager k=getSystemService(KeyguardManager.class);SharedPreferences p=getSharedPreferences(PREF,0);return ScreenGate.ownerScreenAllowed(p.getBoolean("owner_setup",false),p.getBoolean(OPT,false),k!=null&&k.isDeviceSecure(),k!=null&&!k.isDeviceLocked());}
 static String status(Context c){ScreenControlService s=live;return s!=null&&s.authorized()?"کنترل صفحه: فعال • "+lastResult:"کنترل صفحه: غیرفعال یا مجوز مالک ثبت نشده؛ برای تنظیم لمس کن.";}
 static String lastStatus(){return lastResult;}
 static boolean dotReady(){ScreenControlService s=live;return s!=null&&s.authorized()&&ScreenGate.safePackage(DotWakePolicy.PACKAGE,s.allowed(),s.getPackageName());}
 static boolean dotCanListen(){ScreenControlService s=live;return dotReady()&&s!=null&&s.dotHandoff.canListen();}
 static String dotStatus(){ScreenControlService s=live;return s==null?"کنترل صفحه فعال نیست.":s.dotHandoff.status;}
 static boolean requestDotHandoff(){ScreenControlService s=live;return dotReady()&&s!=null&&s.dotHandoff.request();}
 static void cancelDotHandoff(){ScreenControlService s=live;if(s!=null)s.h.post(s.dotHandoff::cancel);}

 private static boolean reject(String reason){lastResult=reason;return false;}
 @Override public InputMethod onCreateInputMethod(){return new InputMethod(this){
 @Override public void onStartInput(EditorInfo info,boolean restarting){super.onStartInput(info,restarting);editorEpoch++;currentEditor=info==null?null:new EditorTicket(editorEpoch,info);}
 @Override public void onFinishInput(){super.onFinishInput();editorEpoch++;currentEditor=null;}
 @Override public void onUpdateSelection(int os,int oe,int ns,int ne,int cs,int ce){super.onUpdateSelection(os,oe,ns,ne,cs,ce);if(os!=ns||oe!=ne){editorEpoch++;EditorInfo i=getCurrentInputEditorInfo();currentEditor=i==null?null:new EditorTicket(editorEpoch,i);}}
 };}
 @Override protected void onServiceConnected(){super.onServiceConnected();live=this;refreshScope();}
 static void updateScope(){if(live!=null)live.refreshScope();}
 private void refreshScope(){AccessibilityServiceInfo info=getServiceInfo();if(info==null)return;ArrayList<String> p=new ArrayList<>();for(String app:allowed())if(ScreenGate.safePackage(app,allowed(),getPackageName()))p.add(app);if(p.isEmpty())p.add(getPackageName());info.packageNames=p.toArray(new String[0]);setServiceInfo(info);if(!authorized()||!VoiceCommandService.running){pending=null;}}
 private void say(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 static Ticket captureLive(){ScreenControlService s=live;if(s==null||!s.authorized()||!VoiceCommandService.running||s.pending!=null){lastResult="سرویس یا اجازه کنترل صفحه فعال نیست.";return null;}
  try{EditorTicket ed=s.currentEditor;if(ed!=null&&(!ScreenGate.safePackage(ed.pkg,s.allowed(),s.getPackageName())||!ScreenGate.safeEditor(ed.pkg,ed.type,ed.hint)))ed=null;AccessibilityNodeInfo root=s.getRootInActiveWindow();if(root!=null&&root.getPackageName()!=null){String pkg=root.getPackageName().toString();if(ScreenGate.safePackage(pkg,s.allowed(),s.getPackageName()))return new Ticket(pkg,root.getWindowId(),ed!=null&&pkg.equals(ed.pkg)?ed:null);}return ed==null?null:new Ticket(ed.pkg,-1,ed);}catch(RuntimeException e){return null;}}
 static boolean queueLive(Ticket t,Command c){ScreenControlService s=live;if(s==null||!s.authorized()||!VoiceCommandService.running)return reject("سرویس یا اجازه کنترل صفحه فعال نیست.");if(t==null)return reject("در لحظه شنیدن فرمان، کادر یا اپ مجاز شناسایی نشد.");if(SystemClock.elapsedRealtime()>=t.expires||!ScreenGate.screenCommand(c.kind)||s.pending!=null)return reject("مهلت فرمان یا نشست صفحه معتبر نیست.");if(c.kind==Command.Kind.SCREEN_DICTATE)return s.dictate(t,c.value);if(t.window<0)return false;s.pending=new Job(t,c);if(c.kind==Command.Kind.SCREEN_MIC){s.attempt();return true;}s.h.post(s::attempt);return true;}
 private boolean dictate(Ticket t,String value){
  if(Build.VERSION.SDK_INT<33)return reject("ورودی صوتی کادر در این نسخه اندروید پشتیبانی نمی‌شود.");if(t.editor==null)return reject("کادر تایپ فعال و مجاز هنگام شنیدن فرمان شناسایی نشد.");if(currentEditor!=t.editor)return reject("تمرکز یا انتخاب متن پس از فرمان تغییر کرده است.");if(!authorized()||!VoiceCommandService.running||!ScreenGate.safeDictation(value)||!ScreenGate.safeEditor(t.editor.pkg,t.editor.type,t.editor.hint)||!ScreenGate.safePackage(t.editor.pkg,allowed(),getPackageName()))return reject("کادر، متن یا اپ خارج از محدوده مجاز است.");
  try{InputMethod m=getInputMethod();if(m==null)return false;EditorInfo i=m.getCurrentInputEditorInfo();if(i==null||!t.editor.pkg.equals(i.packageName)||t.editor.field!=i.fieldId||t.editor.type!=i.inputType||!ScreenGate.safeEditor(i.packageName,i.inputType,i.hintText==null?"":i.hintText.toString())||currentEditor!=t.editor)return false;
   InputMethod.AccessibilityInputConnection conn=m.getCurrentInputConnection();if(conn==null||currentEditor!=t.editor)return false;
   conn.commitText(value,1,new TextAttribute.Builder().build());lastResult="متن به کادر فعال تحویل شد؛ ارسال نشده.";say(lastResult);return true;
  }catch(RuntimeException e){return false;}
 }
 static boolean targetActive(String pkg){ScreenControlService s=live;if(s==null||!s.authorized()||pkg==null||!ScreenGate.safePackage(pkg,s.allowed(),s.getPackageName()))return false;try{AccessibilityNodeInfo root=s.getRootInActiveWindow();return root!=null&&root.getPackageName()!=null&&pkg.contentEquals(root.getPackageName());}catch(RuntimeException e){return false;}}
 static void cancelAll(){ScreenControlService s=live;if(s!=null){s.pending=null;s.h.removeCallbacksAndMessages(null);}}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){dotHandoff.event();if(pending!=null)h.postDelayed(this::attempt,250);}
 @Override public void onInterrupt(){dotHandoff.interrupt();pending=null;h.removeCallbacksAndMessages(null);}
 @Override public void onDestroy(){onInterrupt();if(live==this)live=null;super.onDestroy();}
 private void attempt(){Job j=pending;if(j==null)return;if(!authorized()||!VoiceCommandService.running||SystemClock.elapsedRealtime()>=j.deadline){pending=null;say("فرمان صفحه لغو شد؛ نشست یا اجازه معتبر نبود.");return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||root.getPackageName()==null||!j.ticket.pkg.contentEquals(root.getPackageName())||root.getWindowId()!=j.ticket.window){if(j.command.kind==Command.Kind.SCREEN_MIC){pending=null;say("صفحه تغییر کرده؛ میکروفون اپ فعال نشد.");return;}h.postDelayed(this::attempt,300);return;}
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
   AccessibilityNodeInfo now=getRootInActiveWindow();if(now==null||now.getPackageName()==null||!j.ticket.pkg.contentEquals(now.getPackageName())||now.getWindowId()!=j.ticket.window||!authorized()||!VoiceCommandService.running){say("صفحه تغییر کرد؛ اجرا نشد.");return;}
   if(j.command.kind==Command.Kind.SCREEN_NUMBER){String num=ScreenGate.onePhone(phoneTexts);say(num==null?"یک شماره موبایل قابل‌مشاهده و یکتا یافت نشد.":"شماره قابل‌مشاهده: "+num);return;}
   if(j.command.kind==Command.Kind.SCREEN_BACK||j.command.kind==Command.Kind.SCREEN_HOME){boolean ok=performGlobalAction(j.command.kind==Command.Kind.SCREEN_BACK?GLOBAL_ACTION_BACK:GLOBAL_ACTION_HOME);say(ok?"فرمان ناوبری به سیستم تحویل شد.":"فرمان ناوبری تأیید نشد.");return;}
   List<AccessibilityNodeInfo> matches=new ArrayList<>();
   for(AccessibilityNodeInfo n:nodes){if(!n.isEnabled()||!n.isVisibleToUser())continue;
    if(j.command.kind==Command.Kind.SCREEN_CLICK){String tx=Command.normalize(n.getText()==null?"":n.getText().toString()),desc=Command.normalize(n.getContentDescription()==null?"":n.getContentDescription().toString());if(ScreenGate.safeLabel(j.command.value)&&n.isClickable()&&(tx.equals(j.command.value)||desc.equals(j.command.value)))matches.add(n);}
    else if(j.command.kind==Command.Kind.SCREEN_MIC){String tx=n.getText()==null?"":n.getText().toString(),desc=n.getContentDescription()==null?"":n.getContentDescription().toString();if(n.isClickable()&&(ScreenGate.micLabel(tx)||ScreenGate.micLabel(desc)))matches.add(n);}
    else if(n.isScrollable())matches.add(n);
   }
   if(matches.size()!=1){say("کنترل یکتا یافت نشد؛ اجرا نشد.");return;}
   int action=(j.command.kind==Command.Kind.SCREEN_CLICK||j.command.kind==Command.Kind.SCREEN_MIC)?AccessibilityNodeInfo.ACTION_CLICK:j.command.kind==Command.Kind.SCREEN_DOWN?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
   if(j.command.kind==Command.Kind.SCREEN_MIC)MicGrant.stage(j.ticket.pkg);boolean ok=matches.get(0).performAction(action);if(!ok&&j.command.kind==Command.Kind.SCREEN_MIC)MicGrant.clear();say(ok?(j.command.kind==Command.Kind.SCREEN_MIC?"درخواست فعال‌سازی میکروفون همان اپ تحویل شد؛ وضعیت ضبط را در خود اپ ببین.":"فرمان صفحه به اندروید تحویل شد."):"انجام فرمان تأیید نشد.");
  }catch(RuntimeException e){say("خطای کنترل صفحه؛ فرمان تکرار نشد.");}
 }
}

