package com.amin.v15.tunnelreview;

import java.io.*;
import java.security.*;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Integrity of consented app-private archive data; not encryption or caller identity. */
final class SecretaryArchiveIntegrity {
 static final long LIMIT=25L*1024*1024;
 enum State { VERIFIED, LEGACY_SIZE_ONLY }
 static String hex(byte[] bytes){
  StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
 }
 static State verify(File file,long expected,String sha,boolean requireHash,BooleanSupplier allowed)throws Exception{
  if(file==null||!file.isFile()||expected<=0||expected>LIMIT||file.length()!=expected||allowed==null||!allowed.getAsBoolean())throw new IOException("invalid or cancelled audio");
  if(sha==null||sha.isEmpty()){
   if(requireHash)throw new IOException("missing digest");
   return State.LEGACY_SIZE_ONLY;
  }
  if(!sha.matches("[0-9a-f]{64}"))throw new IOException("invalid digest");
  MessageDigest md=MessageDigest.getInstance("SHA-256");long size=0;
  try(InputStream in=new FileInputStream(file)){
   byte[] buffer=new byte[32768];int n;
   while((n=in.read(buffer))!=-1){if(!allowed.getAsBoolean()||(size+=n)>expected)throw new IOException("revoked or changed audio");md.update(buffer,0,n);}
  }
  if(!allowed.getAsBoolean()||size!=expected||file.length()!=expected||!MessageDigest.isEqual(md.digest(),decode(sha)))throw new IOException("audio digest mismatch");
  return State.VERIFIED;
 }
 private static byte[] decode(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
}
