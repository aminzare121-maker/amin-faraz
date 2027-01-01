package com.amin.voiceassistant.owner;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.BatteryManager;
import android.provider.OpenableColumns;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Only one owner-picked Drive document, not whole storage. A strictly bounded,
 * user-initiated battery probe uses alternating request/response/receipt states. */
final class FolderBridge {
 static final String PREF="voice_shared_mailbox_v2",NAME="amin-dot-mailbox.json";
 private static SharedPreferences p(Context c){return c.getSharedPreferences(PREF,0);}
 static Intent picker(){return new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);}
 static boolean selected(Context c){return p(c).contains("document");}
 private static Uri doc(Context c){String s=p(c).getString("document",null);return s==null?null:Uri.parse(s);}
 static String mailbox(Context c)throws IOException{
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("owner-shared-mailbox.txt"),StandardCharsets.UTF_8))){String s=r.readLine();if(!BridgeProbePolicy.id(s)||r.readLine()!=null)throw new IOException("config");return s;}
 }
 private static boolean sameName(Context c,Uri u){
  if(u==null||!"content".equals(u.getScheme()))return false;
  ProviderInfo info=c.getPackageManager().resolveContentProvider(u.getAuthority(),0);
  if(info==null||!"com.google.android.apps.docs".equals(info.packageName))return false;
  try(Cursor cur=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){return cur!=null&&cur.moveToFirst()&&NAME.equals(cur.getString(0));}
  catch(Exception e){return false;}
 }
 private static String read(Context c,Uri u)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buffer=new byte[512];try(InputStream in=c.getContentResolver().openInputStream(u)){if(in==null)throw new IOException("read");int n;while((n=in.read(buffer))>0){if(b.size()+n>4096)throw new IOException("size");b.write(buffer,0,n);}}return new String(b.toByteArray(),StandardCharsets.UTF_8);}
 private static JSONObject verified(Context c,Uri u)throws Exception{if(!sameName(c,u))throw new IOException("document");JSONObject j=new JSONObject(read(c,u));if(!BridgeProbePolicy.PROTOCOL.equals(j.optString("protocol"))||!mailbox(c).equals(j.optString("mailbox_id")))throw new IOException("mailbox identity");return j;}
 private static void overwrite(Context c,Uri u,JSONObject payload)throws Exception{
  if(!sameName(c,u))throw new IOException("document");byte[] bytes=payload.toString().getBytes(StandardCharsets.UTF_8);
  try(OutputStream out=c.getContentResolver().openOutputStream(u,"wt")){if(out==null)throw new IOException("write");out.write(bytes);out.flush();}
  if(!payload.toString().equals(read(c,u)))throw new IOException("readback");verified(c,u);
 }
 static synchronized String accept(Context c,Intent data){
  if(!VoiceCommandService.owner(c)||(!VoiceCommandService.running&&!RemoteArmService.running)||data==null)return "ابتدا اتصال دستیار و گوشی باز باشد.";
  Uri u=data.getData();int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
  if(flags!=(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION)||!sameName(c,u))return "فقط فایل amin-dot-mailbox.json در Drive را انتخاب کن؛ هنوز وصل نشده.";
  try{verified(c,u);c.getContentResolver().takePersistableUriPermission(u,flags);clearPending(c);p(c).edit().putString("document",u.toString()).putString("status","فایل مشترک انتخاب شد؛ هنوز رفت‌وبرگشت آزمایش نشده.").commit();return RemoteArmService.running?"فایل مجاز انتخاب شد؛ منتظر فرمان مستقیم Dot.":start(c);}
  catch(Exception e){return "Drive مجوز ماندگار خواندن و نوشتن همین فایل را نپذیرفت؛ اتصال برقرار نشده.";}
 }
 private static void clearPending(Context c){p(c).edit().remove("id").remove("challenge").remove("created").remove("executed").remove("status").commit();}
 static String status(Context c){SharedPreferences prefs=p(c);long now=System.currentTimeMillis(),created=prefs.getLong("created",0);if(prefs.contains("id")&&!prefs.getBoolean("executed",false)&&(created<=0||now<created||now-created>=BridgeProbePolicy.TTL))return "مهلت درخواست پایان یافت؛ پاسخ تأیید نشد. برای آزمون تازه دکمه را بزن.";return prefs.getString("status",selected(c)?"فایل مشترک انتخاب شده؛ آزمون هنوز انجام نشده.":"اتصال دوطرفه هنوز فایل اختصاصی را ندارد.");}
 static boolean pending(Context c){long now=System.currentTimeMillis(),created=p(c).getLong("created",0);return p(c).contains("id")&&!p(c).getBoolean("executed",false)&&now>=created&&now-created<BridgeProbePolicy.TTL;}
 static synchronized String start(Context c){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running)return "ابتدا اتصال دستیار روشن باشد.";
  Uri u=doc(c);if(pending(c))return check(c);String id=UUID.randomUUID().toString(),challenge=UUID.randomUUID().toString();long now=System.currentTimeMillis();
  try{JSONObject pre=verified(c,u);String kind=pre.optString("kind");long expires=pre.optLong("expires_ms",0);
   if(!"idle".equals(kind)&&!"receipt".equals(kind)&&!(("request".equals(kind)||"response".equals(kind))&&expires>0&&expires<now))return set(c,"صندوق رفت‌وبرگشت هنوز مشغول است؛ هیچ پیام قبلی بازنویسی نشد.");
   JSONObject request=new JSONObject();request.put("protocol",BridgeProbePolicy.PROTOCOL);request.put("mailbox_id",mailbox(c));request.put("kind","request");request.put("request_id",id);request.put("challenge",challenge);request.put("action",BridgeProbePolicy.ACTION);request.put("created_ms",now);request.put("expires_ms",now+BridgeProbePolicy.TTL);
   if(!p(c).edit().putString("id",id).putString("challenge",challenge).putLong("created",now).putBoolean("executed",false).putString("status","در حال ارسال آزمون").commit())throw new IOException("store");
   overwrite(c,u,request);return set(c,"درخواست آزمون باتری در فایل مشترک نوشته شد؛ منتظر پاسخ Dot. شناسه "+id.substring(0,8));
  }catch(Exception e){p(c).edit().putBoolean("executed",true).commit();return set(c,"نوشتن فایل مشترک یا بازخوانی آن ناموفق بود؛ هیچ فرمانی اجرا نشد.");}
 }
 private static String set(Context c,String s){p(c).edit().putString("status",s).apply();return s;}
 static synchronized String check(Context c){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running||!pending(c))return status(c);
  Uri u=doc(c);SharedPreferences prefs=p(c);String id=prefs.getString("id",""),challenge=prefs.getString("challenge","");long created=prefs.getLong("created",0),now=System.currentTimeMillis();
  if(!BridgeProbePolicy.id(id)||!BridgeProbePolicy.id(challenge))return set(c,"شناسه معتبر نیست.");
  try{JSONObject j=verified(c,u);String kind=j.optString("kind");
   if("request".equals(kind)&&id.equals(j.optString("request_id"))&&challenge.equals(j.optString("challenge")))return status(c);
   if(!"response".equals(kind)||!BridgeProbePolicy.reply(id,challenge,created,now,j.optString("request_id"),j.optString("challenge"),j.optString("protocol"),j.optString("action"),j.optLong("issued_ms",-1)))return set(c,"پاسخ نامعتبر است؛ هیچ فرمانی اجرا نشد.");
   if(!prefs.edit().putBoolean("executed",true).commit())return set(c,"ثبت مصرف پاسخ ناموفق؛ اجرا نشد.");
   BatteryManager b=c.getSystemService(BatteryManager.class);int percent=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
   JSONObject receipt=new JSONObject();receipt.put("protocol",BridgeProbePolicy.PROTOCOL);receipt.put("mailbox_id",mailbox(c));receipt.put("kind","receipt");receipt.put("request_id",id);receipt.put("challenge",challenge);receipt.put("action",BridgeProbePolicy.ACTION);receipt.put("observed_ms",System.currentTimeMillis());receipt.put("ok",percent>=0&&percent<=100);if(percent>=0&&percent<=100)receipt.put("battery_percent",percent);
   overwrite(c,u,receipt);
   return set(c,percent>=0&&percent<=100?"رفت‌وبرگشت و خواندن باتری: "+percent+"٪؛ رسید در فایل مشترک.":"پاسخ دریافت شد اما باتری در دسترس نبود؛ رسید خطا.");
  }catch(Exception e){return set(c,"خواندن فایل یا ثبت رسید ناموفق؛ اجرای تکراری ندارد.");}
 }
 /** Remote arm accepts only an exact session-bound battery command. */
 static synchronized String pollArm(Context c,String session,String challenge,long started,java.util.function.BooleanSupplier active){
  if(!active.getAsBoolean()||!RemoteArmService.owner(c))return "بازوی Dot متوقف است.";
  if(!selected(c))return "فایل اختصاصی مخزن را یک‌بار انتخاب کن.";
  Uri u=doc(c);SharedPreferences prefs=p(c);long now=System.currentTimeMillis();
  try{
   JSONObject raw=verified(c,u);JSONObject j=raw;boolean fast=false;
   String rawKind=raw.optString("kind");long rawExpiry=raw.optLong("expires_ms",0);
   if(!"dot_request".equals(rawKind)&&RemoteArmPolicy.idle(rawKind,rawExpiry,now)&&FastCommand.selected(c)){
    try{JSONObject z=FastCommand.read(c,mailbox(c));if(z!=null&&"dot_request".equals(z.optString("kind"))&&RemoteArmPolicy.fresh(session,challenge,started,prefs.getLong("arm_last_issued",0),System.currentTimeMillis(),z.optString("session_id"),z.optString("session_challenge"),z.optString("request_id"),z.optString("action"),z.optLong("issued_ms",-1),z.optLong("expires_ms",0))){j=z;fast=true;now=System.currentTimeMillis();}}catch(Exception ignored){}
   }
   String kind=j.optString("kind");long expires=j.optLong("expires_ms",0);
   String currentSession=j.optString("session_id"),currentChallenge=j.optString("session_challenge");
   if("dot_request".equals(kind)){
    if(!RemoteArmPolicy.fresh(session,challenge,started,prefs.getLong("arm_last_issued",0),now,currentSession,currentChallenge,j.optString("request_id"),j.optString("action"),j.optLong("issued_ms",-1),expires)){
     if(expires>now)return "فرمان نامعتبر، قدیمی یا متعلق به نشست دیگر؛ اجرا نشد.";
    }else{
     Set<String> keys=new HashSet<>();Iterator<String> it=j.keys();while(it.hasNext())keys.add(it.next());
     if(!keys.equals(new HashSet<>(Arrays.asList("protocol","mailbox_id","kind","session_id","session_challenge","request_id","action","issued_ms","expires_ms")))||!(j.opt("issued_ms") instanceof Long)||!(j.opt("expires_ms") instanceof Long))return "محتوای اضافی فرمان رد شد.";
     if(!active.getAsBoolean()||!RemoteArmService.owner(c)||!raw.toString().equals(verified(c,u).toString())||(fast&&!j.toString().equals(FastCommand.read(c,mailbox(c)).toString())))return "فرمان یا نشست تغییر کرد؛ اجرا نشد.";
     long issued=j.optLong("issued_ms");
     if(!RemoteArmPolicy.fresh(session,challenge,started,prefs.getLong("arm_last_issued",0),System.currentTimeMillis(),currentSession,currentChallenge,j.optString("request_id"),j.optString("action"),issued,expires))return "مهلت یا نشست تغییر کرد؛ اجرا نشد.";
     if(!prefs.edit().putLong("arm_last_issued",issued).commit())return "ثبت مصرف فرمان ناموفق؛ اجرا نشد.";
     if(!active.getAsBoolean()||!RemoteArmService.owner(c))return "بازو خاموش شد؛ اجرا نشد.";
     BatteryManager b=c.getSystemService(BatteryManager.class);int percent=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
     long observed=System.currentTimeMillis();JSONObject receipt=new JSONObject();
     receipt.put("protocol",BridgeProbePolicy.PROTOCOL);receipt.put("mailbox_id",mailbox(c));receipt.put("kind","dot_receipt");receipt.put("session_id",session);receipt.put("session_challenge",challenge);receipt.put("request_id",j.optString("request_id"));receipt.put("action",RemoteArmPolicy.ACTION);receipt.put("issued_ms",issued);receipt.put("observed_ms",observed);receipt.put("expires_ms",expires);receipt.put("ok",percent>=0&&percent<=100);if(percent>=0&&percent<=100)receipt.put("battery_percent",percent);if(fast)receipt.put("transport","fast_doc");
     if(!active.getAsBoolean()||!RemoteArmService.owner(c)||observed>=expires||!raw.toString().equals(verified(c,u).toString()))return "رسید به علت تغییر نشست یا پایان مهلت ثبت نشد.";
     overwrite(c,u,receipt);return percent>=0&&percent<=100?"فرمان مستقیم Dot انجام شد؛ باتری "+percent+"٪.":"باتری در دسترس نبود.";
    }
   }
   // Preserve a receipt for five minutes. Do not replace an unexpired request.
   boolean same=session.equals(currentSession)&&challenge.equals(currentChallenge);
   if(same&&"dot_receipt".equals(kind)&&now-j.optLong("observed_ms",0)<RemoteArmPolicy.PRESENCE)return FastCommand.selected(c)?FastCommand.status:"بازوی Dot متصل؛ آخرین رسید ثبت شد.";
   if(same&&"dot_ready".equals(kind)&&now-j.optLong("advertised_ms",0)<RemoteArmPolicy.PRESENCE)return FastCommand.selected(c)?FastCommand.status:"بازوی Dot متصل؛ منتظر فرمان مستقیم.";
   if(!RemoteArmPolicy.idle(kind,expires,now))return "مخزن درگیر آزمون قبلی است؛ فرمان جدید پذیرفته نشد.";
   if(!active.getAsBoolean()||!RemoteArmService.owner(c)||!j.toString().equals(verified(c,u).toString()))return "نشست تغییر کرد.";
   JSONObject ready=new JSONObject();ready.put("protocol",BridgeProbePolicy.PROTOCOL);ready.put("mailbox_id",mailbox(c));ready.put("kind","dot_ready");ready.put("session_id",session);ready.put("session_challenge",challenge);ready.put("advertised_ms",now);ready.put("session_started_ms",started);ready.put("expires_ms",now+RemoteArmPolicy.PRESENCE);ready.put("scope",RemoteArmPolicy.ACTION);
   overwrite(c,u,ready);return FastCommand.selected(c)?FastCommand.status:"بازوی Dot متصل؛ منتظر فرمان مستقیم.";
  }catch(Exception e){return "ارتباط فایل مشترک ناموفق؛ فرمان تکرار نمی‌شود.";}
 }
 static synchronized void clear(Context c){FastCommand.clear(c);Uri u=doc(c);if(u!=null)try{c.getContentResolver().releasePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}p(c).edit().clear().commit();}
}

