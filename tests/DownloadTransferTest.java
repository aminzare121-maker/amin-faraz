package com.amin.jarvis.browserreview;
import java.io.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
public final class DownloadTransferTest {
 interface Op{void run()throws Exception;}
 static void fails(Op x)throws Exception{try{x.run();throw new AssertionError("incorrect success");}catch(IOException expected){}}
 public static void main(String[] args)throws Exception{
  byte[] data={1,2,3};ByteArrayOutputStream out=new ByteArrayOutputStream();
  if(DownloadTransfer.save(new ByteArrayInputStream(data),()->out,3,3,()->true)!=3||!Arrays.equals(data,out.toByteArray()))throw new AssertionError("payload");
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data),()->new ByteArrayOutputStream(){public void close()throws IOException{throw new IOException("disk close failure");}},3,3,()->true));
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data){public void close()throws IOException{throw new IOException("source close failure");}},ByteArrayOutputStream::new,3,3,()->true));
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data),ByteArrayOutputStream::new,5,4,()->true));
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data),ByteArrayOutputStream::new,2,-1,()->true));
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data),()->null,3,3,()->true));
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data){public int read(byte[] b,int off,int len){return 0;}},ByteArrayOutputStream::new,3,3,()->true));
  AtomicBoolean alive=new AtomicBoolean(true);
  ByteArrayOutputStream cancelled=new ByteArrayOutputStream();
  fails(()->DownloadTransfer.save(new ByteArrayInputStream(data){public int read(byte[] b,int off,int len){int n=super.read(b,off,len);alive.set(false);return n;}},()->cancelled,3,3,alive::get));
  if(cancelled.size()!=0)throw new AssertionError("wrote after revocation");
  System.out.println("DOWNLOAD_TRANSFER=PASS; close errors, truncation, bounds, cancellation");
 }
}
