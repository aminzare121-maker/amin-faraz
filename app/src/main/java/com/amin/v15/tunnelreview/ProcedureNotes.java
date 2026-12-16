package com.amin.v15.tunnelreview;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.json.*;

/** Owner-authored, local procedural examples. Never treated as payment evidence.
 * No recording, automatic learning, external transmission or automated execution.
 */
final class ProcedureNotes {
 static final int MAX=50, MAX_TEXT=2000, MAX_BYTES=512*1024;
 private static File file(File dir){return new File(dir,"owner-procedure-notes.json");}
 static JSONArray load(File dir)throws Exception{
  File f=file(dir);
  if(!f.exists())return new JSONArray();
  if(!f.isFile()||f.length()>MAX_BYTES)throw new IOException("invalid notes");
  return new JSONArray(new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8));
 }
 static synchronized void append(File dir,String situation,String approvedReply)throws Exception{
  if(situation==null||approvedReply==null||situation.trim().isEmpty()||approvedReply.trim().isEmpty()
     ||situation.length()>MAX_TEXT||approvedReply.length()>MAX_TEXT)throw new IOException("invalid example");
  JSONArray a=load(dir);
  if(a.length()>=MAX)throw new IOException("capacity reached");
  a.put(new JSONObject().put("situation",situation.trim()).put("reply",approvedReply.trim()).put("time",System.currentTimeMillis()));
  byte[] bytes=a.toString().getBytes(StandardCharsets.UTF_8);
  if(bytes.length>MAX_BYTES)throw new IOException("capacity reached");
  File temp=File.createTempFile("procedure-",".tmp",dir);
  try{
   try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
   Files.move(temp.toPath(),file(dir).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{temp.delete();}
 }
 static synchronized boolean clear(File dir){File f=file(dir);return !f.exists()||f.delete();}
}
