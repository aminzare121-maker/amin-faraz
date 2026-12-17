package com.amin.v15.tunnelreview;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

public final class SubscriptionNotice extends BroadcastReceiver {
 static final String CHANNEL="jarvis-subscription";
 static final String ACTION="com.amin.v15.jarvisreview.SUBSCRIPTION_CHECK";
 static final int NOTICE_ID=365;
 private static android.content.SharedPreferences prefs(Context c){
  return c.getSharedPreferences("jarvis_subscription_review",Context.MODE_PRIVATE);
 }
 static PublicKey issuer(Context c)throws GeneralSecurityException{
  // Empty in review builds: no fake paid subscriptions or production signing key.
  String pem=c.getString(R.string.jarvis_subscription_configured_key).trim();
  if(pem.isEmpty())pem=c.getString(R.string.jarvis_subscription_public_key).trim();
  if(pem.isEmpty())throw new GeneralSecurityException("issuer not configured");
  try{return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(pem)));}
  catch(IllegalArgumentException e){throw new GeneralSecurityException("bad key",e);}
 }
 static synchronized java.util.UUID installation(Context c)throws GeneralSecurityException{
  String raw=prefs(c).getString("installation_id",null);
  try{
   if(raw!=null){var id=java.util.UUID.fromString(raw);if(!id.toString().equals(raw))throw new IllegalArgumentException();return id;}
   var id=java.util.UUID.randomUUID();if(!prefs(c).edit().putString("installation_id",id.toString()).commit())throw new GeneralSecurityException("installation identity storage");return id;
  }catch(IllegalArgumentException e){throw new GeneralSecurityException("installation identity invalid",e);}
 }
 static SubscriptionWindow current(Context c){
  try{return SubscriptionWindow.verify(prefs(c).getString("signed_entitlement",""),issuer(c),installation(c));}
  catch(GeneralSecurityException e){return null;}
 }
 static boolean importSigned(Context c,String token){
  try{
   SubscriptionWindow next=SubscriptionWindow.verify(token.trim(),issuer(c),installation(c));
   SubscriptionWindow old=current(c);
   if(old!=null&&(!old.id.equals(next.id)||next.expires<=old.expires))return false;
   if(!prefs(c).edit().putString("signed_entitlement",token.trim()).commit())return false;
   check(c);return true;
  }catch(GeneralSecurityException e){return false;}
 }
 static void check(Context c){
  AlarmManager am=c.getSystemService(AlarmManager.class);
  PendingIntent alarm=PendingIntent.getBroadcast(c,365,new Intent(c,SubscriptionNotice.class).setAction(ACTION),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  if(am!=null)am.cancel(alarm);
  SubscriptionWindow w=current(c);
  if(w==null)return;
  long now=System.currentTimeMillis();
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(nm==null)return;
  if(!w.expired(now)){
   nm.cancel(NOTICE_ID);
   if(am!=null)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,w.expires,alarm);
   return;
  }
  if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
  if(!nm.areNotificationsEnabled())return;
  String marker=w.id.toString()+":"+w.expires;
  if(marker.equals(prefs(c).getString("last_notice","")))return;
  NotificationChannel channel=new NotificationChannel(CHANNEL,"اعتبار اشتراک جارویس",NotificationManager.IMPORTANCE_DEFAULT);
  nm.createNotificationChannel(channel);
  if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)return;
  Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  PendingIntent click=PendingIntent.getActivity(c,366,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
   .setContentTitle("اعتبار اشتراک جارویس به پایان رسید")
   .setContentText("برای تمدید، تعرفه جدید ۴ دلار برای ۳۰ روز است.")
   .setContentIntent(click).setAutoCancel(true).build();
  nm.notify(NOTICE_ID,n);prefs(c).edit().putString("last_notice",marker).apply();
 }
 @Override public void onReceive(Context c,Intent i){
  String action=i.getAction();
  if(ACTION.equals(action)||Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action))check(c);
 }
}
