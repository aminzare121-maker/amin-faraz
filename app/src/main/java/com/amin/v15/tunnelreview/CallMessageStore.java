package com.amin.v15.tunnelreview;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;
import org.json.*;

/** Text-only owner-entered messages. No call interception, microphone, contacts or sending. */
final class CallMessageStore {
 static final int MAX=100, MAX_BYTES=768*1024;
 private static File file(File dir){return new File(dir,"secretary-text-messages.json");}
 static synchronized JSONArray load(File dir)throws Exception{
  File f=file(dir);if(!f.exists())return new JSONArray();
  if(!f.isFile()||f.length()>MAX_BYTES)throw new IOException("invalid message store");
  JSONArray a=new JSONArray(new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8));
  if(a.length()>MAX)throw new IOException("capacity");return a;
 }
 private static void save(File dir,JSONArray a)throws Exception{
  byte[] bytes=a.toString().getBytes(StandardCharsets.UTF_8);
  if(a.length()>MAX||bytes.length>MAX_BYTES)throw new IOException("capacity");
  File temp=File.createTempFile("call-message-",".tmp",dir);
  try{
   try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
   Files.move(temp.toPath(),file(dir).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{temp.delete();}
 }
 static synchronized void add(File dir,String message)throws Exception{
  if(message==null||message.trim().isEmpty()||message.getBytes(StandardCharsets.UTF_8).length>4096)throw new IOException("invalid message");
  JSONArray a=load(dir);if(a.length()>=MAX)throw new IOException("capacity");
  a.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("note",message.trim()).put("category",SecretaryPolicy.classify(message).name()).put("time",System.currentTimeMillis()).put("followed_up",false));
  save(dir,a);
 }
 static synchronized boolean change(File dir,String id,boolean remove,boolean followed)throws Exception{
  JSONArray a=load(dir),out=new JSONArray();boolean found=false;
  for(int i=0;i<a.length();i++){
   JSONObject j=a.getJSONObject(i);
   if(id.equals(j.optString("id"))){found=true;if(remove)continue;j.put("followed_up",followed);}
   out.put(j);
  }
  if(found)save(dir,out);return found;
 }
}
