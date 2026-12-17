package com.amin.v15.tunnelreview;
import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;

final class UpdateIdentity {
 record Identity(String pkg,long version,String signer){}
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
 static String sha(File file)throws Exception{
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
  return hex(md.digest());
 }
 static int flags(){return Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;}
 static Identity from(PackageInfo p)throws Exception{
  if(p==null)throw new IOException("APK metadata unavailable");
  Signature[] signatures;
  if(Build.VERSION.SDK_INT>=28){if(p.signingInfo==null||p.signingInfo.hasMultipleSigners())throw new IOException("single signer required");signatures=p.signingInfo.getApkContentsSigners();}
  else signatures=p.signatures;
  if(signatures==null||signatures.length!=1)throw new IOException("single signer required");
  return new Identity(p.packageName,Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode,hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray())));
 }
 static Identity installed(Context c)throws Exception{return from(c.getPackageManager().getPackageInfo(c.getPackageName(),flags()));}
 static Identity archive(Context c,File f)throws Exception{return from(c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(),flags()));}
 static Identity validate(Context c,File candidate)throws Exception{
  Identity old=installed(c),next=archive(c,candidate);
  UpdateRules.validate(old.pkg(),old.version(),old.signer(),next.pkg(),next.version(),next.signer());return next;
 }
}
