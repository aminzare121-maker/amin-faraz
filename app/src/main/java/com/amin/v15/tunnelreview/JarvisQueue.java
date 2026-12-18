package com.amin.v15.tunnelreview;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;
import org.json.JSONObject;

/** Fixed app-private slots; only owner-approved text, no attachments or credentials. */
final class JarvisQueue {
 static final String REQUEST="jarvis-request.json", REPLY="jarvis-reply.json";
 private static final int MAX_SLOT_BYTES=32768;
 static JSONObject read(File f) {
  try {
   if(!f.isFile()||f.length()>MAX_SLOT_BYTES)return null;
   byte[] b;
   try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buffer=new byte[4096];int n;
    while((n=in.read(buffer))!=-1){if(n==0||out.size()+n>MAX_SLOT_BYTES)return null;out.write(buffer,0,n);}
    b=out.toByteArray();
   }
   return new JSONObject(new String(b,StandardCharsets.UTF_8));
  } catch(Exception e){return null;}
 }
 static synchronized void clear(File dir){new File(dir,REQUEST).delete();new File(dir,REPLY).delete();DeviceActionBridge.clear(dir);}
 static JSONObject current(File dir){
  JSONObject j=read(new File(dir,REQUEST));
  long now=System.currentTimeMillis(),boot=android.os.SystemClock.elapsedRealtime();
  return j!=null&&j.optLong("expires_at_ms")>now&&j.optLong("expires_at_ms")<=now+300000L&&validBootWindow(j,boot,300000L)?j:null;
 }
 static boolean validBootWindow(JSONObject j,long now,long limit){
  if(j==null)return false;
  long issued=j.optLong("boot_issued_ms",-1),expires=j.optLong("boot_expires_ms",-1);
  return issued>=0&&expires>issued&&expires-issued<=limit&&now>=issued&&now<expires;
 }
 static JSONObject reply(File dir,JSONObject request){
  if(request==null)return null;
  JSONObject r=read(new File(dir,REPLY));
  return r!=null&&request.optString("id").equals(r.optString("id"))?r:null;
 }
 static synchronized String publish(File dir,String message)throws Exception{
  return publishKind(dir,message,"task",300000L);
 }
 static synchronized String publishGoalProject(File dir,String message)throws Exception{
  return publishKind(dir,message,"goal_project",300000L);
 }
 static synchronized String publishBoundPlan(File dir,GoalRecovery.Plan plan,GoalRecovery.Objective objective)throws Exception{
  if(plan==null||!plan.matches(objective,plan.path()))throw new IOException("invalid goal origin");
  return publishKind(dir,objective.text(),"goal_project",300000L,plan.path(),plan.id());
 }
 static boolean goalKind(String kind){return "goal_project".equals(kind)||"goal_repair".equals(kind);}
 static synchronized String publishGoalRepair(File dir,String message)throws Exception{return publishGoalRepair(dir,message,null);}
 static synchronized String publishGoalRepair(File dir,String message,String path)throws Exception{
  if(!message.matches("[a-f0-9-]{36}\\|[1-9][0-9]*\\|[0-9]{1,2}\\|[0-9]{1,2}"))throw new IOException("invalid repair receipt");
  if(path!=null&&!GoalRecovery.conversation(path))throw new IOException("invalid conversation");
  return publishKind(dir,message,"goal_repair",300000L,path);
 }
 /** Refresh only an unexpired exact reply-only goal request. No new request
  * identity, text, action permission, or browser consent is created. */
 static synchronized boolean renewGoal(File dir,String id)throws Exception{
  JSONObject old=current(dir);
  if(old==null||!id.equals(old.optString("id"))||!goalKind(old.optString("kind")))return false;
  if(reply(dir,old)!=null||old.optLong("boot_expires_ms")-android.os.SystemClock.elapsedRealtime()>60000L)return true;
  long boot=android.os.SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
  JSONObject updated=new JSONObject(old.toString()).put("expires_at_ms",now+300000L).put("boot_issued_ms",boot).put("boot_expires_ms",boot+300000L);
  // Same ID/content only. Ordinary requests and expired/revoked slots never renew.
  JSONObject latest=current(dir);
  if(latest==null||!old.toString().equals(latest.toString()))return false;
  File temp=File.createTempFile("jarvis-renew-",".tmp",dir);
  try{
   try(FileOutputStream out=new FileOutputStream(temp)){out.write(updated.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
   Files.move(temp.toPath(),new File(dir,REQUEST).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{temp.delete();}
  return true;
 }
 static synchronized void clearOnPeerLoss(File dir){
  JSONObject current=current(dir);
  if(current==null||!goalKind(current.optString("kind")))clear(dir);
 }
 static synchronized void clearGoalProject(File dir,String id){
  JSONObject q=read(new File(dir,REQUEST));
  if(q!=null&&goalKind(q.optString("kind"))&&id!=null&&id.equals(q.optString("id")))clear(dir);
 }
 /** Fixed synthetic text only; never publish actual caller audio or transcript here. */
 static synchronized String publishSecretaryReview(File dir)throws Exception{
  return publishKind(dir,"متن فرضی تماس‌گیرنده: برای هماهنگی مراجعه تماس گرفتم. لطفاً بگویید چه اطلاعاتی لازم است.","secretary_review",60000L);
 }
 /** A new challenge scoped to one owner-approved conversation, not a local-only test. */
 static synchronized String publishConnectionProbe(File dir,String nonce,String path)throws Exception{
  if(!nonce.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||!GoalRecovery.conversation(path))throw new IOException("invalid connection challenge");
  JSONObject current=current(dir);
  if(current!=null&&reply(dir,current)==null)throw new IOException("pending request");
  return publishKind(dir,nonce,"connection_probe",180000L,path);
 }
 static synchronized String publishLocalSelfTest(File dir,String nonce)throws Exception{
  if(!nonce.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IOException("invalid nonce");
  return publishKind(dir,nonce,"local_self_test",60000L);
 }
 private static String publishKind(File dir,String message,String kind,long ttl)throws Exception{return publishKind(dir,message,kind,ttl,null);}
 private static String publishKind(File dir,String message,String kind,long ttl,String path)throws Exception{return publishKind(dir,message,kind,ttl,path,UUID.randomUUID().toString());}
 private static String publishKind(File dir,String message,String kind,long ttl,String path,String id)throws Exception{
  byte[] bytes=message.getBytes(StandardCharsets.UTF_8);
  if(bytes.length==0||bytes.length>2048)throw new IOException("invalid text");
  JSONObject old=current(dir);
  if(old!=null&&(reply(dir,old)==null||goalKind(old.optString("kind")))){
   if("goal_project".equals(kind)&&id.equals(old.optString("id"))&&message.equals(old.optString("text"))&&path!=null&&path.equals(old.optString("conversation")))return id;
   throw new IOException("pending request or unconsumed project plan");
  }
  // An old reply from a different boot/window is not proof of a new request.
  JSONObject oldReply=read(new File(dir,REPLY));
  if(oldReply!=null&&id.equals(oldReply.optString("id")))new File(dir,REPLY).delete();
  long boot=android.os.SystemClock.elapsedRealtime();
  JSONObject j=new JSONObject().put("id",id).put("text",message).put("kind",kind)
   .put("expires_at_ms",System.currentTimeMillis()+ttl)
   .put("boot_issued_ms",boot).put("boot_expires_ms",boot+ttl);
  if(path!=null)j.put("conversation",path);
  File temp=File.createTempFile("jarvis-",".tmp",dir);
  try{
   try(FileOutputStream out=new FileOutputStream(temp)){out.write(j.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
   Files.move(temp.toPath(),new File(dir,REQUEST).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{temp.delete();}
  return id;
 }
}
