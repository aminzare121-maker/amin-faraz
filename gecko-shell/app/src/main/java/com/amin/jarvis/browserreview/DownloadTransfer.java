package com.amin.jarvis.browserreview;
import java.io.*;
import java.util.function.BooleanSupplier;

/** A save succeeds only after all bytes and both streams have closed successfully. */
final class DownloadTransfer {
 interface Destination {OutputStream open() throws IOException;}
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
