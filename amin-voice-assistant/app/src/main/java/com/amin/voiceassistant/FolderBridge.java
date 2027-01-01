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
 private static String mailbox(Context c)throws IOException{
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("owner-shared-mailbox.txt"),StandardCharsets.UTF_8))){String s=r.readLine();if(!BridgeProbePolicy.id(s)||r.readLine()!=null)throw new IOException("config");return s;}
 }
 private static boolean sameName(Context c,Uri u){
  if(u==null||!"content".equals(u.getScheme()))return false;
  ProviderInfo info=c.getPackageManager().resolveContentProvider(u.getAuthority(),0);
  if(info==null||!"com.google.android.apps.docs".equals(info.packageName))return false;
  try(Cursor cur=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){return cur!=null&&cur.moveToFirst()&&NAME.equals(cur.getString(0));}
  catch(Exception e){return false;}
 }
 private static String read(Context c,Uri u)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buffer=new byte[512];try(InputStream in=c.getContentResolver().openInputStream(u)){if(in==null)throw new IOException("read");int n;while((n=in.read(buffer))>0){if(b.size()+n>16384)throw new IOException("size");b.write(buffer,0,n);}}return new String(b.toByteArray(),StandardCharsets.UTF_8);}
 private static JSONObject verified(Context c,Uri u)throws Exception{if(!sameName(c,u))throw new IOException("document");JSONObject j=new JSONObject(read(c,u));if(!BridgeProbePolicy.PROTOCOL.equals(j.optString("protocol"))||!mailbox(c).equals(j.optString("mailbox_id")))throw new IOException("mailbox identity");return j;}
 private static void overwrite(Context c,Uri u,JSONObject payload)throws Exception{
  if(!sameName(c,u))throw new IOException("document");byte[] bytes=payload.toString().getBytes(StandardCharsets.UTF_8);
  try(OutputStream out=c.getContentResolver().openOutputStream(u,"wt")){if(out==null)throw new IOException("write");out.write(bytes);out.flush();}
  if(!payload.toString().equals(read(c,u)))throw new IOException("readback");verified(c,u);
 }
 static synchronized String accept(Context c,Intent data){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running||data==null)return "ابتدا اتصال دستیار و گوشی باز باشد.";
  Uri u=data.getData();int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
  if(flags!=(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION)||!sameName(c,u))return "فقط فایل amin-dot-mailbox.json در Drive را انتخاب کن؛ هنوز وصل نشده.";
  try{verified(c,u);c.getContentResolver().takePersistableUriPermission(u,flags);clearPending(c);p(c).edit().putString("document",u.toString()).putString("status","فایل مشترک انتخاب شد؛ هنوز رفت‌وبرگشت آزمایش نشده.").commit();return start(c);}
  catch(Exception e){return "Drive مجوز ماندگار خواندن و نوشتن همین فایل را نپذیرفت؛ اتصال برقرار نشده.";}
 }
 private static void clearPending(Context c){p(c).edit().remove("id").remove("challenge").remove("created").remove("executed").remove("status").remove("action").remove("chat_request_text").remove("chat_room").remove("chat_reply_text").commit();}
 static String status(Context c){return p(c).getString("status",selected(c)?"فایل مشترک انتخاب شده؛ آزمون هنوز انجام نشده.":"اتصال دوطرفه هنوز فایل اختصاصی را ندارد.");}
 static boolean pending(Context c){long now=System.currentTimeMillis(),created=p(c).getLong("created",0);return p(c).contains("id")&&!p(c).getBoolean("executed",false)&&now>=created&&now-created<BridgeProbePolicy.TTL;}
 static synchronized String start(Context c){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running)return "ابتدا اتصال دستیار روشن باشد.";
  Uri u=doc(c);if(pending(c))return check(c);String id=UUID.randomUUID().toString(),challenge=UUID.randomUUID().toString();long now=System.currentTimeMillis();
  try{JSONObject pre=verified(c,u);String kind=pre.optString("kind");long expires=pre.optLong("expires_ms",0);
   if(!"idle".equals(kind)&&!"receipt".equals(kind)&&!(("request".equals(kind)||"response".equals(kind))&&expires>0&&expires<now))return set(c,"صندوق رفت‌وبرگشت هنوز مشغول است؛ هیچ پیام قبلی بازنویسی نشد.");
   JSONObject request=new JSONObject();request.put("protocol",BridgeProbePolicy.PROTOCOL);request.put("mailbox_id",mailbox(c));request.put("kind","request");request.put("request_id",id);request.put("challenge",challenge);request.put("action",BridgeProbePolicy.ACTION);request.put("created_ms",now);request.put("expires_ms",now+BridgeProbePolicy.TTL);
   if(!p(c).edit().putString("action",BridgeProbePolicy.ACTION).remove("chat_request_text").remove("chat_room").putString("id",id).putString("challenge",challenge).putLong("created",now).putBoolean("executed",false).putString("status","در حال ارسال آزمون").commit())throw new IOException("store");
   overwrite(c,u,request);return set(c,"درخواست آزمون باتری در فایل مشترک نوشته شد؛ منتظر پاسخ Dot. شناسه "+id.substring(0,8));
  }catch(Exception e){p(c).edit().putBoolean("executed",true).commit();return set(c,"نوشتن فایل مشترک یا بازخوانی آن ناموفق بود؛ هیچ فرمانی اجرا نشد.");}
 }
 private static String set(Context c,String s){p(c).edit().putString("status",s).apply();return s;}
 static synchronized String check(Context c){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running||!pending(c))return status(c);
  if(OwnerChatPolicy.ACTION.equals(p(c).getString("action","")))return checkChat(c);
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
 static String chatText(Context c){return p(c).getString("chat_reply_text","");}
 static String chatRequestText(Context c){return p(c).getString("chat_request_text","");}
 static synchronized String startChat(Context c,String text){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running||!MainActivity.visible||!selected(c))return "ابتدا اتصال دستیار و مخزن را روشن کن.";
  if(pending(c))return "یک درخواست هنوز در انتظار پاسخ است؛ متن جدید ارسال نشد.";
  if(!OwnerChatPolicy.bounded(text))return "متن خالی یا بیش از اندازه است؛ چیزی ارسال نشد.";
  Uri u=doc(c);long now=System.currentTimeMillis();SharedPreferences prefs=p(c);
  try{JSONObject pre=verified(c,u);String kind=pre.optString("kind");long expires=pre.optLong("expires_ms",0);
   if(!"idle".equals(kind)&&!"receipt".equals(kind)&&!(("request".equals(kind)||"response".equals(kind))&&expires>0&&expires<now))return "صندوق مشغول است؛ درخواست جدید نوشته نشد.";
   String room=prefs.getString("chat_room_local","");if(!OwnerChatPolicy.id(room))room=UUID.randomUUID().toString();
   OwnerChatPolicy.Request req=OwnerChatPolicy.start(true,true,MainActivity.visible,true,false,mailbox(c),room,text,now);if(req==null)return "ارسال مجاز نیست.";
   JSONObject j=new JSONObject();j.put("protocol",BridgeProbePolicy.PROTOCOL);j.put("chat_protocol",OwnerChatPolicy.PROTOCOL);j.put("mailbox_id",req.mailbox);j.put("kind","request");j.put("action",OwnerChatPolicy.ACTION);j.put("chat_room",req.room);j.put("request_id",req.id);j.put("challenge",req.challenge);j.put("message_text",req.text);j.put("created_ms",req.created);j.put("expires_ms",req.expires);
   if(!prefs.edit().putString("action",OwnerChatPolicy.ACTION).putString("chat_room_local",room).putString("chat_room",room).putString("id",req.id).putString("challenge",req.challenge).putString("chat_request_text",req.text).remove("chat_reply_text").putLong("created",req.created).putBoolean("executed",false).commit())throw new IOException("store");
   overwrite(c,u,j);return set(c,"پیام در مخزن نوشته شد؛ منتظر پاسخ Dot. شناسه "+req.id.substring(0,8));
  }catch(Exception e){prefs.edit().putBoolean("executed",true).commit();return set(c,"ارسال پیام به مخزن ناموفق بود؛ هیچ فرمانی اجرا نشد.");}
 }
 private static String checkChat(Context c){
  if(!MainActivity.visible||!VoiceCommandService.owner(c)||!VoiceCommandService.running||!pending(c))return status(c);
  SharedPreferences prefs=p(c);Uri u=doc(c);long now=System.currentTimeMillis();
  try{OwnerChatPolicy.Request req=new OwnerChatPolicy.Request(mailbox(c),prefs.getString("chat_room",""),prefs.getString("id",""),prefs.getString("challenge",""),prefs.getString("chat_request_text",""),prefs.getLong("created",0));JSONObject j=verified(c,u);
   if("request".equals(j.optString("kind"))&&req.id.equals(j.optString("request_id"))&&req.challenge.equals(j.optString("challenge")))return status(c);
   if(!OwnerChatPolicy.accept(req,VoiceCommandService.owner(c),true,MainActivity.visible,prefs.getBoolean("executed",false),j.optString("chat_protocol"),j.optString("kind"),j.optString("action"),j.optString("mailbox_id"),j.optString("chat_room"),j.optString("request_id"),j.optString("challenge"),j.optString("reply_text"),j.optLong("issued_ms",-1),j.optLong("expires_ms",-1),now))return set(c,"پاسخ مربوط به این گفت‌وگو نیست یا منقضی است.");
   String reply=OwnerChatPolicy.renderText(req,true,j.optString("reply_text"));if(reply==null)return "پاسخ نامعتبر است.";
   if(!prefs.edit().putBoolean("executed",true).putString("chat_reply_text",reply).commit())return set(c,"ثبت پاسخ ناموفق؛ نمایش انجام نشد.");
   JSONObject receipt=new JSONObject();receipt.put("protocol",BridgeProbePolicy.PROTOCOL);receipt.put("chat_protocol",OwnerChatPolicy.PROTOCOL);receipt.put("kind","receipt");receipt.put("action",OwnerChatPolicy.ACTION);receipt.put("mailbox_id",req.mailbox);receipt.put("chat_room",req.room);receipt.put("request_id",req.id);receipt.put("challenge",req.challenge);receipt.put("observed_ms",System.currentTimeMillis());receipt.put("ok",true);
   try{overwrite(c,u,receipt);return set(c,"پاسخ Dot دریافت و رسید ثبت شد.");}catch(Exception e){return set(c,"پاسخ دریافت شد ولی همگام‌سازی رسید ناموفق بود؛ تکرار نمی‌شود.");}
  }catch(Exception e){return set(c,"خواندن پیام یا پاسخ ناموفق بود.");}
 }
 static synchronized void clear(Context c){Uri u=doc(c);if(u!=null)try{c.getContentResolver().releasePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}p(c).edit().clear().commit();}
}

