package com.amin.v15.tunnelreview;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

/** Local signed access window for explicitly configured commercial builds.
 * Not a payment gateway, trusted server clock, or protection against rooted-device tampering. */
final class ProjectBilling {
 private static String cachedToken;
 private static ProjectAccessPass cached;
 private static long wallAtVerify,bootAtVerify;
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("jarvis_project_billing",Context.MODE_PRIVATE);}
 static boolean enabled(Context c){return c.getResources().getBoolean(R.bool.jarvis_project_billing_enabled);}
 static synchronized ProjectAccessPass current(Context c){
  String token=prefs(c).getString("signed_project_pass","");
  if(!token.equals(cachedToken)){
   long previousNow=cachedToken==null?System.currentTimeMillis():observedNow();
   cachedToken=token;cached=null;
   try{cached=ProjectAccessPass.verify(token,SubscriptionNotice.issuer(c),SubscriptionNotice.installation(c));}
   catch(Exception ignored){}
   wallAtVerify=Math.max(previousNow,System.currentTimeMillis());bootAtVerify=SystemClock.elapsedRealtime();
  }
  return cached;
 }
 static synchronized long observedNow(){
  long wall=System.currentTimeMillis();
  long elapsed=Math.max(0,SystemClock.elapsedRealtime()-bootAtVerify);
  // Within this process, rolling back wall time cannot extend a verified pass.
  return ProjectAccessPass.observedTime(wall,wallAtVerify,elapsed);
 }
 static synchronized boolean allows(Context c){
  if(!enabled(c))return true;
  var pass=current(c);return pass!=null&&pass.active(observedNow());
 }
 static synchronized boolean importSigned(Context c,String token){
  try{
   String exact=token.trim();var next=ProjectAccessPass.verify(exact,SubscriptionNotice.issuer(c),SubscriptionNotice.installation(c));
   var prior=current(c);long now=observedNow();
   if(next.expires()<=now||next.starts()>now||prior!=null&&next.expires()<=prior.expires())return false;
   if(!prefs(c).edit().putString("signed_project_pass",exact).commit())return false;
   current(c);return true;
  }catch(Exception e){return false;}
 }
 static synchronized String status(Context c){
  var pass=current(c);
  if(pass!=null&&pass.active(observedNow()))return "اعتبار پروژه تا "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(pass.expires()));
  return enabled(c)?"اعتبار پروژه فعال نیست؛ هدف و فایل‌ها حفظ می‌شوند تا تمدید معتبر.":"نسخه بررسی مالک؛ دریافت و اجرای تجاری هنوز فعال نشده است.";
 }
}
