package com.amin.v15.tunnelreview;

import android.app.KeyguardManager;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.Process;

/** Provides the current, in-memory owner-authorized bridge to the internal browser. */
public final class LocalPairingProvider extends ContentProvider {
 @Override public boolean onCreate(){return true;}

 @Override public Bundle call(String method,String arg,Bundle extras){
  if(Binder.getCallingUid()!=Process.myUid()||!"current".equals(method))throw new SecurityException("Internal pairing only");
  Bundle result=new Bundle();
  var context=getContext();
  if(context==null)return result;
  KeyguardManager keyguard=context.getSystemService(KeyguardManager.class);
  PowerManager power=context.getSystemService(PowerManager.class);
  if(keyguard==null||power==null||!power.isInteractive()||keyguard.isDeviceLocked()||keyguard.isKeyguardLocked())return result;
  String address=TunnelService.recoveryAddress();
  long remaining=TunnelService.recoveryRemainingMs();
  if(address!=null&&remaining>0&&address.equals(TunnelService.recoveryAddress())){
   result.putString("address",address);
   result.putLong("remaining_ms",remaining);
  }
  return result;
 }
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){throw new UnsupportedOperationException();}
 @Override public String getType(Uri uri){return null;}
 @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
 @Override public int delete(Uri uri,String selection,String[] args){throw new UnsupportedOperationException();}
 @Override public int update(Uri uri,ContentValues values,String selection,String[] args){throw new UnsupportedOperationException();}
}
