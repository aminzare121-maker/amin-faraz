package com.amin.v15.tunnelreview;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.widget.Toast;
import java.util.UUID;

/** Non-exported same-app download entry. No authority to install is granted.
 * A one-use in-memory ticket carries the exact selected URI and local hash
 * to the existing owner-authenticated update screen. */
public final class DownloadUpdateEntryActivity extends Activity {
 static final String TICKET="jarvis.internal.download_update_ticket";
 static final String URI="jarvis.internal.download_update_uri",SHA="jarvis.internal.download_update_sha";
 record Request(String token,Uri uri,String sha,long until){
  boolean valid(){return SystemClock.elapsedRealtime()<until;}
 }
 private static Request pending;
 static synchronized void revoke(){pending=null;}
 static synchronized Request take(String token){
  if(pending==null||token==null||!pending.token().equals(token))return null;
  Request exact=pending;pending=null;return exact.valid()?exact:null;
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  try{
   KeyguardManager k=getSystemService(KeyguardManager.class);PowerManager p=getSystemService(PowerManager.class);
   Uri uri=getIntent().getData();String sha=getIntent().getStringExtra("download_sha256");
   if(k==null||p==null||!p.isInteractive()||k.isDeviceLocked()||k.isKeyguardLocked()||uri==null||!"content".equals(uri.getScheme())||!DocumentsContract.isDocumentUri(this,uri)||sha==null||!sha.matches("[0-9a-f]{64}"))throw new SecurityException();
   String token=UUID.randomUUID().toString();
   synchronized(DownloadUpdateEntryActivity.class){pending=new Request(token,uri,sha,SystemClock.elapsedRealtime()+120000L);}
   startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra(TICKET,token));
  }catch(RuntimeException e){revoke();Toast.makeText(this,"بررسی APK دانلودشده آغاز نشد؛ انتخاب دستی همچنان ممکن است.",Toast.LENGTH_LONG).show();}
  finally{finish();}
 }
}
