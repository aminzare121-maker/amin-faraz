package com.amin.voiceassistant.owner;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
/** One user-selected Google Docs virtual file, read-only. No new network scope. */
final class FastCommand {
 static final String PREF="amin_fast_command_v1", NAME="Amin-Dot-Fast-Command";
 private static SharedPreferences p(Context c){return c.getSharedPreferences(PREF,0);}
 static volatile String status="مسیر سریع هنوز انتخاب نشده.";
 static boolean selected(Context c){return p(c).contains("uri");}
 static Intent picker(){return new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);}
 private static boolean sameName(Context c,Uri u){
  if(u==null||!"content".equals(u.getScheme()))return false;
  ProviderInfo info=c.getPackageManager().resolveContentProvider(u.getAuthority(),0);if(info==null||!"com.google.android.apps.docs".equals(info.packageName))return false;
  try(Cursor cur=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(cur==null||!cur.moveToFirst())return false;String n=cur.getString(0);return NAME.equals(n)||(NAME+".gdoc").equals(n);}catch(Exception e){return false;}
 }
 private static String supported(Context c,Uri u){ContentResolver r=c.getContentResolver();String[] a=r.getStreamTypes(u,FastDocParser.TEXT);if(a!=null&&Arrays.asList(a).contains(FastDocParser.TEXT))return FastDocParser.TEXT;String[] b=r.getStreamTypes(u,FastDocParser.DOCX);if(b!=null&&Arrays.asList(b).contains(FastDocParser.DOCX))return FastDocParser.DOCX;return null;}
 private static JSONObject decode(Context c,Uri u,String mime,String box)throws Exception{
  if(!sameName(c,u))throw new IOException("identity");
  try(AssetFileDescriptor fd=c.getContentResolver().openTypedAssetFileDescriptor(u,mime,null)){
   if(fd==null)throw new IOException("read");
   try(InputStream in=fd.createInputStream()){JSONObject j=new JSONObject(FastDocParser.read(in,mime));if(!BridgeProbePolicy.PROTOCOL.equals(j.optString("protocol"))||!box.equals(j.optString("mailbox_id")))throw new IOException("mailbox");return j;}
  }
 }
 static synchronized String accept(Context c,Intent data,String box){
  if(!RemoteArmService.owner(c)||!RemoteArmService.running||data==null)return "ابتدا بازوی Dot را روشن کن.";
  Uri u=data.getData();if(!sameName(c,u)||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0)return "فقط سند Amin-Dot-Fast-Command را انتخاب کن.";
  try{String mime=supported(c,u);if(mime==null)return "Drive این سند را به صورت متن یا DOCX قابل خواندن نمی‌دهد؛ مسیر قبلی برقرار است.";
   decode(c,u,mime,box);c.getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
   if(!p(c).edit().putString("uri",u.toString()).putString("mime",mime).commit())throw new IOException("store");
   status="مسیر سریع خوانده شد؛ آزمون واقعی در انتظار فرمان Dot.";return status;
  }catch(Exception e){return "انتخاب یا خواندن مسیر سریع موفق نبود؛ مسیر قبلی برقرار است.";}
 }
 static synchronized JSONObject read(Context c,String box)throws Exception{
  if(!selected(c))return null;
  try{String mime=p(c).getString("mime","");if(!FastDocParser.TEXT.equals(mime)&&!FastDocParser.DOCX.equals(mime))throw new IOException("mime");JSONObject j=decode(c,Uri.parse(p(c).getString("uri","")),mime,box);status="مسیر سریع قابل خواندن؛ رسید در مخزن قبلی.";return j;}
  catch(Exception e){status="مسیر سریع در دسترس نیست؛ مسیر قبلی فعال است.";throw e;}
 }
 static synchronized void clear(Context c){String s=p(c).getString("uri",null);if(s!=null)try{c.getContentResolver().releasePersistableUriPermission(Uri.parse(s),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}p(c).edit().clear().commit();status="مسیر سریع قطع شد.";}
}
