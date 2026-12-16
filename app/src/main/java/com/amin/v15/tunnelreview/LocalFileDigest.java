package com.amin.v15.tunnelreview;
import java.io.*;
import java.security.MessageDigest;
import java.util.function.BooleanSupplier;

/** Read-only, bounded SHA-256 for a single explicitly selected file. */
final class LocalFileDigest {
 static final long LIMIT=16L*1024*1024;
 record Result(long bytes,String sha256){}
 static Result calculate(InputStream input,long limit,BooleanSupplier cancelled)throws Exception{
  if(input==null||limit<0||limit>LIMIT)throw new IOException("invalid source or limit");
  MessageDigest hash=MessageDigest.getInstance("SHA-256");
  byte[] buffer=new byte[8192];long count=0;
  try{
   while(true){
    if(cancelled.getAsBoolean())throw new InterruptedIOException("cancelled");
    int n=input.read(buffer,0,(int)Math.min(buffer.length,limit-count+1));
    if(n<0)break;
    if(n==0)throw new IOException("empty read");
    count+=n;if(count>limit)throw new IOException("file too large");
    hash.update(buffer,0,n);
   }
   if(cancelled.getAsBoolean())throw new InterruptedIOException("cancelled");
   StringBuilder hex=new StringBuilder(64);
   for(byte b:hash.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
   return new Result(count,hex.toString());
  }finally{java.util.Arrays.fill(buffer,(byte)0);}
 }
}
