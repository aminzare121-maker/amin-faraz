package com.amin.voiceassistant.owner;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.BatteryManager;
import android.provider.DocumentsContract;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Uses only an owner-selected Google Drive document tree via Android SAF.
 * No storage permission, no credentials, no arbitrary remote command execution.
 * The test authorizes one battery read only, with two fresh nonces and a receipt. */
final class FolderBridge {
 static final String PREF="voice_shared_bridge_v1",FOLDER_NAME="مخزن مشترک دستیار صوتی امین";
 private static SharedPreferences p(Context c){return c.getSharedPreferences(PREF,0);}
 static Intent picker(){return new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);}
 static boolean selected(Context c){return p(c).contains("tree");}
 private static Uri tree(Context c){String s=p(c).getString("tree",null);return s==null?null:Uri.parse(s);}
 private static Uri dir(Uri tree){return DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));}
 private static boolean provider(Context c,Uri uri){
  if(uri==null||!"content".equals(uri.getScheme())||!DocumentsContract.isTreeUri(uri))return false;
  ProviderInfo info=c.getPackageManager().resolveContentProvider(uri.getAuthority(),0);
  return info!=null&&"com.google.android.apps.docs".equals(info.packageName);
 }
 private static boolean sameName(Context c,Uri tree){if(!provider(c,tree))return false;try(Cursor cur=c.getContentResolver().query(dir(tree),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
  return cur!=null&&cur.moveToFirst()&&FOLDER_NAME.equals(cur.getString(0))&&DocumentsContract.Document.MIME_TYPE_DIR.equals(cur.getString(1));}catch(Exception e){return false;}}
 static synchronized String accept(Context c,Intent data){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running||data==null)return "ابتدا اتصال دستیار و گوشی باز باشد.";
  Uri u=data.getData();int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
  if(flags!=(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION)||!sameName(c,u))return "پوشه دقیق مشترک Drive انتخاب نشده، یا Drive انتخاب پوشه را پشتیبانی نمی‌کند؛ اتصال برقرار نشد.";
  try{c.getContentResolver().takePersistableUriPermission(u,flags);clearPending(c);p(c).edit().putString("tree",u.toString()).putString("status","پوشه انتخاب شد؛ هنوز رفت‌وبرگشت آزمایش نشده.").commit();return start(c);}catch(Exception e){return "اندروید دسترسی ماندگار به همین پوشه را نپذیرفت؛ مسیر ورود رسمی Drive لازم است.";}
 }
 private static Uri exactChild(Context c,Uri tree,String name)throws Exception{Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));Uri result=null;
  try(Cursor cur=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
   if(cur==null)throw new IOException("list");while(cur.moveToNext())if(name.equals(cur.getString(1))){if(result!=null)throw new IOException("duplicate name");result=DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0));}
  }return result;
 }
 private static String read(Context c,Uri u)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buffer=new byte[512];
  try(InputStream in=c.getContentResolver().openInputStream(u)){if(in==null)throw new IOException("read");int n;while((n=in.read(buffer))>0){if(b.size()+n>4096)throw new IOException("size");b.write(buffer,0,n);}}
  return new String(b.toByteArray(),StandardCharsets.UTF_8);
 }
 private static void writeNew(Context c,Uri tree,String name,JSONObject payload)throws Exception{
  if(exactChild(c,tree,name)!=null)throw new IOException("exists");
  Uri file=DocumentsContract.createDocument(c.getContentResolver(),dir(tree),"application/json",name);if(file==null)throw new IOException("create");
  byte[] bytes=payload.toString().getBytes(StandardCharsets.UTF_8);try(OutputStream out=c.getContentResolver().openOutputStream(file,"w")){if(out==null)throw new IOException("write");out.write(bytes);out.flush();}
  if(!payload.toString().equals(read(c,file)))throw new IOException("readback");
 }
 private static void clearPending(Context c){p(c).edit().remove("id").remove("challenge").remove("created").remove("executed").remove("status").commit();}
 static String status(Context c){return p(c).getString("status",selected(c)?"پوشه انتخاب شده؛ آزمون هنوز انجام نشده.":"اتصال دوطرفه مخزن هنوز مجوز پوشه ندارد.");}
 static boolean pending(Context c){return p(c).contains("id")&&!p(c).getBoolean("executed",false)&&System.currentTimeMillis()-p(c).getLong("created",0)<BridgeProbePolicy.TTL;}
 static synchronized String start(Context c){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running)return "ابتدا اتصال دستیار روشن باشد.";
  Uri u=tree(c);if(!sameName(c,u))return "پوشه مشترک Drive را با مجوز رسمی انتخاب کن.";
  if(pending(c))return check(c);
  String id=UUID.randomUUID().toString(),challenge=UUID.randomUUID().toString();long now=System.currentTimeMillis();
  try{JSONObject request=new JSONObject();request.put("protocol",BridgeProbePolicy.PROTOCOL);request.put("kind","request");request.put("request_id",id);request.put("challenge",challenge);request.put("action",BridgeProbePolicy.ACTION);request.put("created_ms",now);request.put("expires_ms",now+BridgeProbePolicy.TTL);
   // Save a reservation before writing; no automatic duplicate upload upon failure.
   if(!p(c).edit().putString("id",id).putString("challenge",challenge).putLong("created",now).putBoolean("executed",false).putString("status","در حال ارسال آزمون").commit())throw new IOException("store");
   writeNew(c,u,BridgeProbePolicy.requestName(id),request);
   return set(c,"درخواست یکتای آزمون باتری در مخزن نوشته شد؛ منتظر پاسخ Dot. شناسه "+id.substring(0,8));
  }catch(Exception e){p(c).edit().putBoolean("executed",true).commit();return set(c,"نوشتن یا بازخوانی فایل در پوشه ناموفق بود؛ فرمانی اجرا نشد.");}
 }
 private static String set(Context c,String s){p(c).edit().putString("status",s).apply();return s;}
 static synchronized String check(Context c){
  if(!VoiceCommandService.owner(c)||!VoiceCommandService.running)return status(c);
  if(!pending(c))return status(c);Uri u=tree(c);if(!sameName(c,u))return set(c,"مجوز همان پوشه در دسترس نیست.");
  SharedPreferences prefs=p(c);String id=prefs.getString("id",""),challenge=prefs.getString("challenge","");long created=prefs.getLong("created",0),now=System.currentTimeMillis();
  if(!BridgeProbePolicy.id(id)||!BridgeProbePolicy.id(challenge)||now<created||now-created>=BridgeProbePolicy.TTL)return set(c,"درخواست آزمون منقضی شد؛ اجرای خودکار ندارد.");
  try{Uri response=exactChild(c,u,BridgeProbePolicy.responseName(id));if(response==null)return status(c);JSONObject j=new JSONObject(read(c,response));
   if(!"response".equals(j.optString("kind"))||!BridgeProbePolicy.reply(id,challenge,created,now,j.optString("request_id"),j.optString("challenge"),j.optString("protocol"),j.optString("action"),j.optLong("issued_ms",-1)))return set(c,"پاسخ نامعتبر است؛ هیچ فرمانی اجرا نشد.");
   // Mark consumed before read: retries never execute a command twice.
   if(!prefs.edit().putBoolean("executed",true).commit())return set(c,"ثبت مصرف پاسخ ناموفق؛ اجرا نشد.");
   BatteryManager b=c.getSystemService(BatteryManager.class);int percent=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
   JSONObject receipt=new JSONObject();receipt.put("protocol",BridgeProbePolicy.PROTOCOL);receipt.put("kind","receipt");receipt.put("request_id",id);receipt.put("challenge",challenge);receipt.put("action",BridgeProbePolicy.ACTION);receipt.put("observed_ms",System.currentTimeMillis());receipt.put("ok",percent>=0&&percent<=100);if(percent>=0&&percent<=100)receipt.put("battery_percent",percent);
   writeNew(c,u,BridgeProbePolicy.receiptName(id),receipt);
   return set(c,percent>=0&&percent<=100?"رفت‌وبرگشت و خواندن باتری ثبت شد: "+percent+"٪؛ رسید در مخزن.":"پاسخ دریافت شد اما باتری در دسترس نبود؛ رسید خطا نوشته شد.");
  }catch(Exception e){return set(c,"خطای خواندن یا ثبت رسید؛ تا بررسی مجدد، اجرای تکراری ندارد.");}
 }
 static synchronized void clear(Context c){Uri u=tree(c);if(u!=null)try{c.getContentResolver().releasePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}p(c).edit().clear().commit();}
}
