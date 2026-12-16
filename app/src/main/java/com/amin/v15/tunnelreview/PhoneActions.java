package com.amin.v15.tunnelreview;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.*;
import android.provider.Settings;

/** Actual Android API calls, confined to explicitly recognized local operations. */
final class PhoneActions {
 static String battery(Context a){
  BatteryManager m=a.getSystemService(BatteryManager.class);
  int pct=m==null?-1:m.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
  return pct>=0&&pct<=100?"شارژ باتری: "+pct+"٪":"درصد باتری قابل خواندن نیست.";
 }
 static String storage(Context a){
  StatFs stat=new StatFs(a.getFilesDir().getAbsolutePath());
  return String.format(java.util.Locale.ROOT,"فضای آزاد پارتیشن داده: %.2f گیگابایت (GiB)",stat.getAvailableBytes()/1073741824.0);
 }
 static String status(Context a){
  return "مدل: "+Build.MODEL+"\nاندروید: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\n"+battery(a)+"\n"+storage(a);
 }
 static String connection(Context a){
  ConnectivityManager cm=a.getSystemService(ConnectivityManager.class);
  Network active=cm==null?null:cm.getActiveNetwork();
  NetworkCapabilities caps=active==null?null:cm.getNetworkCapabilities(active);
  boolean internet=caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
  boolean validated=caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
  boolean mobile=caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
  boolean wifi=caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
  String route=mobile&&wifi?"موبایل و وای‌فای":mobile?"موبایل":wifi?"وای‌فای":caps==null?"نامشخص یا قطع":"مسیر دیگر";
  // Only coarse transport state. No subscriber IDs, IPs, DNS hostnames,
  // SSIDs, location, or other private network identifiers are returned.
  boolean cellSeen=false,cellValidated=false,cellInternet=false;
  boolean wifiSeen=false,wifiValidated=false,vpn=false;
  try{
   if(cm!=null)for(Network n:cm.getAllNetworks()){
    NetworkCapabilities c=cm.getNetworkCapabilities(n);
    if(c==null)continue;
    if(c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)){
     cellSeen=true;cellInternet|=c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
     cellValidated|=c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    if(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)){
     wifiSeen=true;wifiValidated|=c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    vpn|=c.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
   }
  }catch(SecurityException ignored){}
  String sim="نامشخص";
  try{
   android.telephony.TelephonyManager t=a.getSystemService(android.telephony.TelephonyManager.class);
   if(t!=null){
    int state=t.getSimState();
    sim=state==android.telephony.TelephonyManager.SIM_STATE_READY?"آماده":state==android.telephony.TelephonyManager.SIM_STATE_ABSENT?"سیم‌کارت موجود نیست":"آماده گزارش نشده";
   }
  }catch(RuntimeException ignored){}
  String airplane="نامشخص";
  try{airplane=Settings.Global.getInt(a.getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0)==1?"روشن":"خاموش";}catch(RuntimeException ignored){}
  String dns="نامشخص";
  try{
   android.net.LinkProperties lp=active==null||cm==null?null:cm.getLinkProperties(active);
   if(Build.VERSION.SDK_INT>=28&&lp!=null)dns=lp.isPrivateDnsActive()?"فعال":"غیرفعال یا تأیید نشده";
  }catch(RuntimeException ignored){}
  String detail="\nشبکه موبایل قابل مشاهده: "+(cellSeen?"بله":"خیر؛ ممکن است غیرفعال باشد")
    +"\nقابلیت اینترنت موبایل: "+(cellInternet?"دارد":"تأیید نشده")
    +"\nاعتبارسنجی اینترنت موبایل: "+(cellValidated?"موفق":"تأیید نشده")
    +"\nشبکه وای‌فای قابل مشاهده: "+(wifiSeen?"بله":"خیر")
    +"\nاعتبارسنجی وای‌فای: "+(wifiValidated?"موفق":"تأیید نشده")
    +"\nشبکه VPN قابل مشاهده: "+(vpn?"بله":"خیر")
    +"\nحالت پرواز: "+airplane+"\nوضعیت سیم‌کارت پیش‌فرض: "+sim+"\nDNS خصوصی مسیر فعال: "+dns;
  boolean chat=a.getPackageManager().getLaunchIntentForPackage("com.openai.chatgpt")!=null;
  return "مسیر شبکه: "+route+"\nقابلیت اینترنت: "+(internet?"دارد":"ندارد")+"\nاعتبارسنجی عمومی Android: "+(validated?"موفق":"تأیید نشده")+detail+"\nبرنامه ChatGPT: "+(chat?"قابل باز کردن":"یافت نشد")+"\nوضعیت تونل: "+TunnelService.state+"\nاین بررسی محلی است؛ دسترسی واقعی به OpenAI و دریافت پاسخ را ثابت نمی‌کند.";
 }
 static DiagnosticPlan.Result diagnose(Context a,java.util.function.BooleanSupplier allowed){
  return DiagnosticPlan.run(allowed,step->switch(step){
   case DEVICE -> "مدل: "+Build.MODEL+" / API "+Build.VERSION.SDK_INT;
   case POWER -> {BatteryManager bm=a.getSystemService(BatteryManager.class);int n=bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);if(n<0||n>100)throw new IllegalStateException();yield "شارژ: "+n+"٪"+(n<15?"؛ کم":"");}
   case STORAGE -> storage(a);
   case NETWORK -> {ConnectivityManager cm=a.getSystemService(ConnectivityManager.class);Network n=cm==null?null:cm.getActiveNetwork();NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);yield c==null?"شبکه فعال گزارش نشد":(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile":"Other")+" | اینترنت اعتبارسنجی اندروید: "+(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"بله":"خیر");}
   case REQUIRED_APPS -> appState(a,SetupPlan.Dependency.CHATGPT)+" / "+appState(a,SetupPlan.Dependency.GITHUB);
  });
 }
 static String appState(Context a,SetupPlan.Dependency d){
  try{
   var pm=a.getPackageManager();var info=pm.getPackageInfo(d.pkg,0);
   return d.label+": "+(pm.getLaunchIntentForPackage(d.pkg)!=null?"قابل اجرا":"غیرقابل اجرا")+" ("+(Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode)+")";
  }catch(android.content.pm.PackageManager.NameNotFoundException e){return d.label+": نصب نیست";}
 }
 static String openOfficialApp(Activity a,SetupPlan.Dependency d,boolean store){
  Intent i;
  if(store){
   i=new Intent(Intent.ACTION_VIEW,Uri.parse(d.market())).setPackage("com.android.vending");
   try{a.startActivity(i);}catch(android.content.ActivityNotFoundException e){a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(d.store())).addCategory(Intent.CATEGORY_BROWSABLE));}
   return appState(a,d)+"؛ صفحه رسمی نصب/به‌روزرسانی باز شد. تأیید اندروید و بررسی دوباره نسخه لازم است.";
  }
  i=a.getPackageManager().getLaunchIntentForPackage(d.pkg);
  if(i==null)throw new android.content.ActivityNotFoundException();
  a.startActivity(i);return appState(a,d)+"؛ درخواست باز کردن به اندروید تحویل داده شد؛ ورود به حساب یا نتیجه صفحه تأیید نشده.";
 }
 static String openSettings(Activity a,LocalCommand.Action action){
  Intent i;
  if(action==LocalCommand.Action.WIFI_SETTINGS)i=new Intent(Settings.ACTION_WIFI_SETTINGS);
  else if(action==LocalCommand.Action.APP_SETTINGS)i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.fromParts("package",a.getPackageName(),null));
  else throw new IllegalArgumentException("unsupported");
  a.startActivity(i);
  return "درخواست باز کردن صفحه تنظیمات به اندروید تحویل داده شد؛ تغییر تنظیمات انجام نشده است.";
 }
}
