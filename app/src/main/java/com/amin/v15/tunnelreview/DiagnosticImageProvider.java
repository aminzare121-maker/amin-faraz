package com.amin.v15.tunnelreview;

import android.app.KeyguardManager;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.UUID;

/** Short-lived, single-read in-memory image; only the official selected target gets a URI grant.
 * No disk, network, arbitrary path, input from other apps, or persistent grant. */
public final class DiagnosticImageProvider extends ContentProvider {
 private static byte[] image;
 private static Uri issued;
 private static long deadline;
 private static final Handler TIMER=new Handler(Looper.getMainLooper());
 static synchronized Uri stage(Context c,byte[] data){
  revoke();
  if(data==null||data.length<8||data.length>2000000)throw new IllegalArgumentException();
  image=data.clone();deadline=SystemClock.elapsedRealtime()+60000L;
  issued=Uri.parse("content://"+c.getPackageName()+".diagnosticimage/"+UUID.randomUUID());
  final Uri exact=issued;
  TIMER.postDelayed(()->{synchronized(DiagnosticImageProvider.class){if(exact.equals(issued))revoke();}},60000L);
  return issued;
 }
 static synchronized void revoke(){if(image!=null)java.util.Arrays.fill(image,(byte)0);image=null;issued=null;deadline=0;}
 private boolean target(){
  try{return getContext()!=null&&Binder.getCallingUid()==getContext().getPackageManager().getPackageUid("com.openai.chatgpt",0);}
  catch(Exception e){return false;}
 }
 private boolean permitted(Uri uri){
  KeyguardManager km=getContext()==null?null:getContext().getSystemService(KeyguardManager.class);
  return target()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked()&&issued!=null&&issued.equals(uri)&&image!=null&&SystemClock.elapsedRealtime()<deadline;
 }
 @Override public boolean onCreate(){return true;}
 @Override public String getType(Uri uri){return "image/png";}
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
  synchronized(DiagnosticImageProvider.class){
   if(!permitted(uri))throw new SecurityException("no image grant");
   String[] fields=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
   MatrixCursor result=new MatrixCursor(fields);Object[] row=new Object[fields.length];
   for(int n=0;n<fields.length;n++){if(OpenableColumns.DISPLAY_NAME.equals(fields[n]))row[n]="Jarvis-diagnostics.png";else if(OpenableColumns.SIZE.equals(fields[n]))row[n]=image.length;}
   result.addRow(row);return result;
  }
 }
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  final byte[] exact;final ParcelFileDescriptor[] pipe;
  synchronized(DiagnosticImageProvider.class){
   if(!"r".equals(mode)||!permitted(uri))throw new FileNotFoundException("image unavailable");
   try{pipe=ParcelFileDescriptor.createPipe();}catch(IOException e){throw new FileNotFoundException("pipe unavailable");}
   exact=image.clone();revoke();
  }
  new Thread(()->{try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])){out.write(exact);}catch(IOException ignored){}finally{java.util.Arrays.fill(exact,(byte)0);}},"jarvis-diagnostic-image").start();
  return pipe[0];
 }
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
