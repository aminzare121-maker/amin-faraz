package com.amin.v15.tunnelreview;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.json.JSONObject;

/** One narrow read-only action per exact owner task. No remote execution or arbitrary intent. */
final class DeviceActionBridge {
 static final String PROPOSAL="jarvis-action.json", RESULT="jarvis-action-result.json";
 record Proposal(String id,String action,long expires){}
 static boolean readOnly(String a){return "status".equals(a)||"battery".equals(a)||"storage".equals(a)||"connection".equals(a)||"diagnose".equals(a);}
 static boolean allowed(String a){return readOnly(a)||"open_wifi_settings".equals(a)||"open_jarvis_settings".equals(a)||"open_chatgpt".equals(a)||"open_github".equals(a)||"store_chatgpt".equals(a)||"store_github".equals(a);}
 static String label(String a){
  switch(a){
   case "status":return "مدل گوشی، نسخه اندروید، باتری و فضای آزاد";
   case "battery":return "درصد شارژ باتری";
   case "storage":return "فضای خالی پارتیشن داده";
   case "connection":return "نوع اتصال اینترنت و وضعیت عمومی اعتبارسنجی اندروید و تونل؛ بدون IP یا کلید";
   case "open_wifi_settings":return "باز کردن صفحه تنظیمات وای‌فای (بدون تغییر تنظیمات)";
   case "open_jarvis_settings":return "باز کردن صفحه تنظیمات همین برنامه (بدون تغییر تنظیمات)";
   case "diagnose":return "پنج بررسی وضعیت، باتری، حافظه، شبکه و پیش‌نیازهای نصب‌شده؛ بدون تغییر تنظیمات";
   case "open_chatgpt":return "باز کردن برنامه رسمی ChatGPT";
   case "open_github":return "باز کردن برنامه رسمی GitHub";
   case "store_chatgpt":return "باز کردن صفحه رسمی نصب یا به‌روزرسانی ChatGPT؛ نصب با تأیید اندروید";
   case "store_github":return "باز کردن صفحه رسمی نصب یا به‌روزرسانی GitHub؛ نصب با تأیید اندروید";
   default:return "نامعتبر";
  }
 }
 static Proposal current(File dir){
  JSONObject q=JarvisQueue.current(dir),p=JarvisQueue.read(new File(dir,PROPOSAL));
  if(q==null||p==null||JarvisQueue.reply(dir,q)!=null)return null;
  String kind=q.optString("kind");
  if(!"task".equals(kind)&&!(("local_self_test".equals(kind)||"connection_probe".equals(kind))&&"battery".equals(p.optString("action"))))return null;
  String id=p.optString("id"),a=p.optString("action");
  long now=System.currentTimeMillis(),expiry=p.optLong("expires_at_ms");
  long boot=android.os.SystemClock.elapsedRealtime();
  if(!id.equals(q.optString("id"))||!allowed(a)||expiry<=now||expiry>now+60000L||expiry>q.optLong("expires_at_ms")||!JarvisQueue.validBootWindow(p,boot,60000L)||p.optLong("boot_expires_ms")>q.optLong("boot_expires_ms"))return null;
  JSONObject r=JarvisQueue.read(new File(dir,RESULT));
  if(r!=null&&id.equals(r.optString("id")))return null;
  return new Proposal(id,a,expiry);
 }
 static boolean complete(File dir,Proposal p,String state,String text)throws Exception{
  if(p==null||!p.equals(current(dir))||!allowed(p.action()))return false;
  if(!"completed".equals(state)&&!"failed".equals(state)&&!"declined".equals(state))return false;
  if(text==null||text.getBytes(StandardCharsets.UTF_8).length>2048)return false;
  state=BatteryReading.completion(p.action(),state,text);
  JSONObject r=new JSONObject().put("id",p.id()).put("action",p.action()).put("state",state).put("text",text);
  File temp=File.createTempFile("jarvis-action-",".tmp",dir);
  try{
   try(FileOutputStream out=new FileOutputStream(temp)){out.write(r.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
   if(!p.equals(current(dir)))return false;
   Files.move(temp.toPath(),new File(dir,RESULT).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
   return true;
  }finally{temp.delete();}
 }
 static void clear(File dir){new File(dir,PROPOSAL).delete();new File(dir,RESULT).delete();}
}
