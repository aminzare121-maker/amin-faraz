package com.amin.voiceassistant.owner;
import android.content.*;
import android.graphics.Rect;
import android.os.*;
import android.view.accessibility.*;
import java.util.*;
/** Owner-triggered, exact official app/visible controls only. No coordinates,
 * no approval prompts, no text submission, no message reading or audio injection. */
final class DotHandoffController {
 enum Phase { IDLE,OPENING,WAIT_CALL,ACTIVE,RETURNED,FAILED,UNCERTAIN }
 private final ScreenControlService service;private final Handler h;private final Runnable step=this::advance;
 volatile Phase phase=Phase.IDLE;volatile String status="آماده‌باش هنوز شروع نشده.";
 private long deadline,clickedAt;private boolean navClicked,callClicked,sawTransition;
 DotHandoffController(ScreenControlService service,Handler h){this.service=service;this.h=h;}
 private boolean allowed(){return RemoteArmService.running&&!RemoteArmService.requestedOff&&RemoteArmService.owner(service)&&ScreenControlService.dotReady();}
 boolean canListen(){return phase==Phase.IDLE||phase==Phase.RETURNED||phase==Phase.FAILED;}
 synchronized boolean request(){if(!allowed()||!canListen())return false;phase=Phase.OPENING;navClicked=callClicked=sawTransition=false;deadline=SystemClock.elapsedRealtime()+12000;status="در حال باز کردن همین Dot؛ میکروفون آزاد شد.";h.post(()->open());return true;}
 private void open(){if(!allowed()||phase!=Phase.OPENING){cancel();return;}try{
  AccessibilityNodeInfo root=service.getRootInActiveWindow();
  if(root==null||!DotWakePolicy.PACKAGE.contentEquals(root.getPackageName())){
   Intent launch=service.getPackageManager().getLaunchIntentForPackage(DotWakePolicy.PACKAGE);
   if(launch==null){fail("برنامه ChatGPT یافت نشد.");return;}launch.setPackage(DotWakePolicy.PACKAGE);launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);service.startActivity(launch);
  }
  schedule(250);
 }catch(RuntimeException e){fail("اندروید باز کردن ChatGPT را تأیید نکرد.");}}
 private void schedule(long delay){h.removeCallbacks(step);h.postDelayed(step,delay);}
 void event(){if(phase==Phase.OPENING||phase==Phase.WAIT_CALL||phase==Phase.ACTIVE||phase==Phase.UNCERTAIN)schedule(180);}
 synchronized void cancel(){h.removeCallbacks(step);phase=Phase.IDLE;status="آماده‌باش متوقف شد.";navClicked=callClicked=sawTransition=false;}
 void interrupt(){if(callClicked||phase==Phase.ACTIVE||phase==Phase.WAIT_CALL||phase==Phase.UNCERTAIN){phase=Phase.UNCERTAIN;status="کنترل صفحه وقفه داشت؛ میکروفون آزاد می‌ماند.";schedule(750);}else fail("کنترل صفحه وقفه داشت؛ تماس شروع نشد.");}
 private void fail(String s){h.removeCallbacks(step);phase=Phase.FAILED;status=s;}
 private void uncertain(String s){phase=Phase.UNCERTAIN;status=s;schedule(750);}
 private static final class View {boolean header;int nav,call,end;AccessibilityNodeInfo navNode,callNode;}
 private static String selectedLabel(AccessibilityNodeInfo n){CharSequence d=n.getContentDescription();if(d!=null&&d.length()>0&&d.length()<100)return d.toString();CharSequence t=n.getText();return t!=null&&t.length()<100?t.toString():"";}
 private static boolean clickAllowed(AccessibilityNodeInfo n){return n!=null&&n.isVisibleToUser()&&n.isEnabled()&&n.isClickable()&&n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);}
 private static View scan(AccessibilityNodeInfo root){
  Rect b=new Rect();root.getBoundsInScreen(b);if(b.width()<=0||b.height()<=0)return null;View v=new View();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(root);int count=0;Set<AccessibilityNodeInfo> visited=new HashSet<>();
  while(!q.isEmpty()){
   AccessibilityNodeInfo n=q.removeFirst();if(!visited.add(n))continue;if(++count>350)return null;Rect r=new Rect();n.getBoundsInScreen(r);
   float cy=(r.centerY()-b.top)/(float)b.height(),cx=(r.centerX()-b.left)/(float)b.width();
   // Access labels only in the visible header/footer where the user demonstrated controls.
   if(n.isVisibleToUser()&&r.width()>0&&r.height()>0&&(cy<.22f||cy>.69f)){
    String label=selectedLabel(n);
    if(cy<.22f&&cx>.3f&&cx<.7f&&DotWakePolicy.dot(label))v.header=true;
    if(cy<.22f&&(cx<.30f||cx>.70f)&&DotWakePolicy.call(label)&&clickAllowed(n)){v.call++;v.callNode=n;}
    if(cy>.69f&&DotWakePolicy.dot(label)&&clickAllowed(n)){v.nav++;v.navNode=n;}
    if(cy>.69f&&DotWakePolicy.end(label)&&clickAllowed(n))v.end++;
   }
   for(int i=0;i<n.getChildCount();i++){if(q.size()+count>350)return null;AccessibilityNodeInfo k=n.getChild(i);if(k!=null)q.add(k);}
  }return v;
 }
 private void advance(){
  if(!allowed()){cancel();return;}Phase p=phase;if(p==Phase.IDLE||p==Phase.FAILED||p==Phase.RETURNED)return;
  long now=SystemClock.elapsedRealtime();AccessibilityNodeInfo root=service.getRootInActiveWindow();
  if(root==null||!DotWakePolicy.PACKAGE.contentEquals(root.getPackageName())){
   if(p==Phase.OPENING&&now>deadline){fail("صفحه Dot باز نشد؛ تماس شروع نشد.");return;}
   if(p==Phase.WAIT_CALL&&now>deadline){uncertain("وضعیت تماس تأیید نشد؛ میکروفون آزاد می‌ماند.");return;}
   schedule(p==Phase.OPENING?250:750);return;
  }
  View v=scan(root);if(v==null){if(p==Phase.OPENING&&now>deadline){fail("کنترل قابل‌تشخیص نبود؛ لمس دستی لازم است.");return;}if(p==Phase.WAIT_CALL&&now>deadline){uncertain("وضعیت تماس تأیید نشد.");return;}schedule(500);return;}
  if(p==Phase.ACTIVE||p==Phase.WAIT_CALL||p==Phase.UNCERTAIN){
   if(v.end==1){phase=Phase.ACTIVE;status="تماس فعال؛ میکروفون دستیار آزاد است.";schedule(750);return;}
   if(!v.header||v.call==0){if(now-clickedAt>750)sawTransition=true;}
   if(v.header&&v.call==1&&(p==Phase.ACTIVE||sawTransition&&now-clickedAt>1500)){phase=Phase.RETURNED;status="تماس پایان یافت؛ آماده «بیدار شو».";return;}
   if(p==Phase.WAIT_CALL&&now>deadline){uncertain("دکمه تماس زده شد؛ شروع تماس هنوز اثبات نشده.");return;}
   schedule(500);return;
  }
  if(now>deadline){fail("کنترل یکتای تماس پیدا نشد؛ تماس شروع نشد.");return;}
  DotWakePolicy.Decision action=DotWakePolicy.choose(true,true,false,v.header,v.nav,v.call,v.end,navClicked,callClicked);
  if(action==DotWakePolicy.Decision.AMBIGUOUS){fail("کنترل مبهم بود؛ اجرا نشد.");return;}
  if(action==DotWakePolicy.Decision.ACTIVE){phase=Phase.ACTIVE;status="تماس از قبل فعال است؛ میکروفون آزاد.";clickedAt=now;schedule(750);return;}
  if(action==DotWakePolicy.Decision.OPEN_DOT){navClicked=true;if(!allowed()||!clickAllowed(v.navNode)||!v.navNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)){fail("باز شدن Dot تأیید نشد.");return;}status="در حال ورود به Dot.";schedule(350);return;}
  if(action==DotWakePolicy.Decision.START_CALL){callClicked=true;if(!allowed()||!clickAllowed(v.callNode)||!v.callNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)){fail("کنترل تماس اجرا نشد.");return;}phase=Phase.WAIT_CALL;clickedAt=now;deadline=now+15000;status="درخواست تماس تحویل ChatGPT شد؛ میکروفون آزاد.";schedule(400);return;}
  schedule(300);
 }
}
