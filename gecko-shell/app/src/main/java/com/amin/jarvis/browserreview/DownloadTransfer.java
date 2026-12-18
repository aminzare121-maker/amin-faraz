package com.amin.jarvis.browserreview;
import java.io.*;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** A save succeeds only after all bytes and both streams have closed successfully. */
final class DownloadTransfer {
 interface Destination {OutputStream open() throws IOException;}
 interface SavedSource {InputStream open() throws IOException;}
 record Receipt(long bytes,String sha256){}
 static MessageDigest digest()throws IOException{
  try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IOException(e);}
 }
 static String hex(byte[] data){StringBuilder s=new StringBuilder();for(byte b:data)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
 static Receipt saveReceipt(InputStream source,Destination destination,long max,long expected,BooleanSupplier allowed)throws IOException{
  MessageDigest hash=digest();
  long count=save(source,()->{
   OutputStream output=destination.open();
   if(output==null)throw new IOException("missing destination");
   return new DigestOutputStream(output,hash);
  },max,expected,allowed);
  return new Receipt(count,hex(hash.digest()));
 }
 static boolean verifySaved(SavedSource source,Receipt receipt,long max,BooleanSupplier allowed)throws IOException{
  if(receipt==null||receipt.bytes()<0||receipt.bytes()>max)throw new IOException("invalid receipt");
  MessageDigest hash=digest();long count=0;byte[] buffer=new byte[65536];
  try(InputStream in=source.open()){
   if(in==null)throw new IOException("missing saved source");
   for(;;){
    check(allowed);int n=in.read(buffer);check(allowed);
    if(n<0)break;if(n==0)throw new IOException("invalid readback");
    if(count>receipt.bytes()-n)return false;
    hash.update(buffer,0,n);count+=n;
   }
  }
  check(allowed);
  return count==receipt.bytes()&&hex(hash.digest()).equals(receipt.sha256());
 }
 static void check(BooleanSupplier allowed)throws IOException{
  if(!allowed.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("download cancelled");
 }
 static long copy(InputStream in,OutputStream out,long max,BooleanSupplier allowed)throws IOException{
  if(in==null||out==null||max<0)throw new IOException("invalid download stream");
  byte[] buffer=new byte[65536];long count=0;
  while(true){
   check(allowed);int n=in.read(buffer);check(allowed);
   if(n<0)break;if(n==0||count>max-n)throw new IOException("invalid download size or stream");
   out.write(buffer,0,n);count+=n;
  }
  check(allowed);out.flush();return count;
 }
 static long save(InputStream source,Destination destination,long max,long expected,BooleanSupplier allowed)throws IOException{
  long count;
  try(InputStream in=source){
   check(allowed);
   if(expected< -1||expected>max)throw new IOException("invalid declared length");
   try(OutputStream out=destination.open()){
    count=copy(in,out,max,allowed);
    if(expected>=0&&count!=expected)throw new IOException("incomplete download");
   }
  }
  check(allowed);return count;
 }
}
