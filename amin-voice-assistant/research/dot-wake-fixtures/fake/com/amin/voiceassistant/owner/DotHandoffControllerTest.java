package com.amin.voiceassistant.owner;import android.graphics.*;import android.os.*;import android.view.accessibility.*;
public class DotHandoffControllerTest {
 static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 static String p=DotWakePolicy.PACKAGE;static AccessibilityNodeInfo node(String label,int l,int t,int r,int b,boolean c){return new AccessibilityNodeInfo(p,label,new Rect(l,t,r,b),c);}
 static AccessibilityNodeInfo root(AccessibilityNodeInfo...nodes){AccessibilityNodeInfo x=node("",0,0,1000,2000,false);for(AccessibilityNodeInfo i:nodes)x.children.add(i);return x;}
 static AccessibilityNodeInfo header(){return node("Dot",410,70,590,250,false);}static AccessibilityNodeInfo call(){return node("Call",40,80,150,220,true);}static AccessibilityNodeInfo nav(){return node("Dot",420,1750,580,1900,true);}static AccessibilityNodeInfo end(){return node("End call",50,1600,150,1800,true);}
 static DotHandoffController fresh(ScreenControlService s,Handler h){RemoteArmService.running=true;RemoteArmService.requestedOff=false;RemoteArmService.unlocked=true;ScreenControlService.ready=true;return new DotHandoffController(s,h);}
 public static void main(String[]args){
 ScreenControlService s=new ScreenControlService();Handler h=new Handler();DotHandoffController c=fresh(s,h);
 AccessibilityNodeInfo other=new AccessibilityNodeInfo("other","",new Rect(0,0,1000,2000),false),nav=nav(),call=call(),end=end();s.root=other;s.launchRoot=root(nav);nav.onClick=()->s.root=root(header(),call);call.onClick=()->s.root=root(end);
 ok(c.request());h.advance(1500);ok(s.launches==1);ok(nav.clicks==1);ok(call.clicks==1);ok(c.phase==DotHandoffController.Phase.ACTIVE);ok(!c.canListen());ok(!c.request());
 s.root=root(header(),call);c.event();h.advance(800);ok(c.phase==DotHandoffController.Phase.RETURNED);ok(c.canListen());ok(call.clicks==1);
 // Ambiguous controls, no click.
 h=new Handler();c=fresh(s,h);AccessibilityNodeInfo a=call(),b=call();s.root=root(header(),a,b);ok(c.request());h.advance(1000);ok(c.phase==DotHandoffController.Phase.FAILED);ok(a.clicks+b.clicks==0);
 // A call-looking label in body is not a header control.
 h=new Handler();c=fresh(s,h);AccessibilityNodeInfo fake=node("Call",40,700,150,820,true);s.root=root(header(),fake);ok(c.request());h.advance(13000);ok(c.phase==DotHandoffController.Phase.FAILED);ok(fake.clicks==0);
 // Off while queued.
 h=new Handler();c=fresh(s,h);a=call();s.root=root(header(),a);ok(c.request());RemoteArmService.requestedOff=true;h.advance(1000);ok(a.clicks==0);
 // Tap with no confirmed transition: mic must never re-arm.
 h=new Handler();c=fresh(s,h);a=call();s.root=root(header(),a);ok(c.request());h.advance(17000);ok(a.clicks==1);ok(c.phase==DotHandoffController.Phase.UNCERTAIN);ok(!c.canListen());h.advance(5000);ok(a.clicks==1);ok(!c.canListen());
 System.out.println("PASS "+n+" actual handoff controller against mock UI; NOT genuine phone call");
 }
}
