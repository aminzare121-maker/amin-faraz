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
  ByteArrayOutputStream saved=new ByteArrayOutputStream();
  var receipt=DownloadTransfer.saveReceipt(new ByteArrayInputStream(data),()->saved,3,3,()->true);
  if(receipt.bytes()!=3||!receipt.sha256().equals("039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81"))throw new AssertionError("digest");
  if(!DownloadTransfer.verifySaved(()->new ByteArrayInputStream(saved.toByteArray()),receipt,3,()->true))throw new AssertionError("readback");
  for(byte[] altered:new byte[][]{{1,2,4},{1,2},{1,2,3,4}}){
   if(DownloadTransfer.verifySaved(()->new ByteArrayInputStream(altered),receipt,8,()->true))throw new AssertionError("wrong destination verified");
  }
  fails(()->DownloadTransfer.verifySaved(()->{throw new IOException("read denied");},receipt,3,()->true));
  fails(()->DownloadTransfer.verifySaved(()->new ByteArrayInputStream(data),receipt,3,()->false));
  System.out.println("DOWNLOAD_TRANSFER=PASS; close errors, truncation, bounds, cancellation, SHA-256 and exact readback");
 }
}
