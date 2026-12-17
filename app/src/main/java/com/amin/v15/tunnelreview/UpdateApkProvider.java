package com.amin.v15.tunnelreview;

import android.app.KeyguardManager;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.UUID;

/** Exact staged update, granted only to the selected system installer UID. */
public final class UpdateApkProvider extends ContentProvider {
 private static File file;
 private static Uri issued;
 private static int uid=-1;
 private static long deadline;
 private static final Handler TIMER=new Handler(Looper.getMainLooper());
 static synchronized Uri stage(Context c,File f,int targetUid)throws IOException{
  revoke(c);
  File root=new File(c.getCacheDir(),"verified-updates").getCanonicalFile();
  if(!f.isFile()||!root.equals(f.getCanonicalFile().getParentFile())||targetUid<0)throw new IOException("invalid staged update");
  file=f;uid=targetUid;deadline=SystemClock.elapsedRealtime()+600000L;
  issued=Uri.parse("content://"+c.getPackageName()+".verifiedupdate/"+UUID.randomUUID()+"/Jarvis.apk");
  Uri exact=issued;TIMER.postDelayed(()->{synchronized(UpdateApkProvider.class){if(exact.equals(issued))revoke(c);}},600000L);
  return issued;
 }
 static synchronized void revoke(Context c){
  if(issued!=null)c.revokeUriPermission(issued,Intent.FLAG_GRANT_READ_URI_PERMISSION);
  if(file!=null)file.delete();
  issued=null;file=null;uid=-1;deadline=0;
 }
 private boolean permitted(Uri uri){
  Context c=getContext();KeyguardManager km=c==null?null:c.getSystemService(KeyguardManager.class);
  return km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked()&&issued!=null&&issued.equals(uri)&&file!=null&&file.isFile()&&Binder.getCallingUid()==uid&&SystemClock.elapsedRealtime()<deadline;
 }
 @Override public boolean onCreate(){return true;}
 @Override public String getType(Uri uri){return "application/vnd.android.package-archive";}
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
  synchronized(UpdateApkProvider.class){
   if(!permitted(uri))throw new SecurityException("no update grant");
   String[] fields=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
   MatrixCursor result=new MatrixCursor(fields);Object[] row=new Object[fields.length];
   for(int n=0;n<fields.length;n++){if(OpenableColumns.DISPLAY_NAME.equals(fields[n]))row[n]="Jarvis.apk";else if(OpenableColumns.SIZE.equals(fields[n]))row[n]=file.length();}
   result.addRow(row);return result;
  }
 }
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  synchronized(UpdateApkProvider.class){
   if(!"r".equals(mode)||!permitted(uri))throw new FileNotFoundException("update unavailable");
   return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
  }
 }
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
