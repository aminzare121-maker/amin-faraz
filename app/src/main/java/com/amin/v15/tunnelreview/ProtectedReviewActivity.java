package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.os.*;

/** A private Android screen needs an in-memory permit issued by the owner gate.
 * Returning from a picker does not renew the original deadline.
 */
abstract class ProtectedReviewActivity extends Activity {
 private static final PrivateScreenGate GATE=new PrivateScreenGate();
 private volatile PrivateScreenGate.Ticket lease;
 private volatile boolean revoked;
 private boolean receiverRegistered;
 private final Handler expiryHandler=new Handler(Looper.getMainLooper());
 private final Runnable expiryCheck=new Runnable(){public void run(){
  if(!permitValid()){expire();return;}
  expiryHandler.postDelayed(this,500L);
 }};
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){
  if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){revokeAll();expire();}
 }};
 static Intent permittedIntent(Context c,Class<? extends ProtectedReviewActivity> screen,long remaining){
  var t=GATE.issue(screen.getName(),SystemClock.elapsedRealtime(),remaining);
  return new Intent(c,screen).putExtra("private_review_ticket",t.token());
 }
 static void revokeAll(){GATE.revoke();}
 final boolean permitValid(){
  return !revoked&&GATE.valid(lease,SystemClock.elapsedRealtime());
 }
 private void expire(){revoked=true;lease=null;finish();}
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  lease=GATE.consume(getClass().getName(),getIntent().getStringExtra("private_review_ticket"),SystemClock.elapsedRealtime());
  getIntent().removeExtra("private_review_ticket");
  KeyguardManager km=getSystemService(KeyguardManager.class);
  if(!permitValid()||km==null||km.isDeviceLocked()||km.isKeyguardLocked()){expire();return;}
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  receiverRegistered=true;expiryHandler.post(expiryCheck);
 }
 @Override protected void onResume(){
  super.onResume();
  KeyguardManager km=getSystemService(KeyguardManager.class);
  if(!permitValid()||km==null||km.isDeviceLocked()||km.isKeyguardLocked())expire();
 }
 @Override protected void onDestroy(){
  revoked=true;lease=null;expiryHandler.removeCallbacks(expiryCheck);
  if(receiverRegistered){unregisterReceiver(locked);receiverRegistered=false;}
  super.onDestroy();
 }
}
