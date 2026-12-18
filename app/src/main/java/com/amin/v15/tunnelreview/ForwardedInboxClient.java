package com.amin.v15.tunnelreview;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Only reads the owner's selected consented SIP message from their configured
 * HTTPS inbox. No uploads, call interception, remote deletion or auto polling. */
final class ForwardedInboxClient {
 static final String PATH="/v1/jarvis/inbox";
 static final int LIMIT=2*1024*1024;
 record Item(String id,long time,double seconds,int bytes,String sha){}
 private final String origin;
 private String token;
 private final BooleanSupplier allowed;
 private final ApiBridgeClient.ConnectionFactory factory;
 private volatile HttpsURLConnection connection;
 private volatile boolean closed;
 ForwardedInboxClient(String endpoint,String token,BooleanSupplier allowed)throws Exception{
  this(endpoint,token,allowed,u->(HttpsURLConnection)u.openConnection(Proxy.NO_PROXY));
 }
 ForwardedInboxClient(String endpoint,String token,BooleanSupplier allowed,ApiBridgeClient.ConnectionFactory factory)throws Exception{
  URL base=ApiBridgeClient.endpoint(endpoint);
  if(!ApiBridgeClient.validToken(token)||allowed==null||factory==null)throw new IOException("invalid configuration");
  origin="https://"+base.getHost();this.token=token;this.allowed=allowed;this.factory=factory;
 }
 void close(){closed=true;token=null;HttpsURLConnection c=connection;if(c!=null)c.disconnect();}
 private void check()throws IOException{if(closed||!allowed.getAsBoolean())throw new InterruptedIOException("cancelled");}
 private byte[] get(String path,String type,int max)throws Exception{
  check();String key=token;if(key==null)throw new IOException("closed");
  HttpsURLConnection c=factory.open(new URL(origin+path));connection=c;
  try{
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setUseCaches(false);
   c.setRequestMethod("GET");c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Accept",type);
   check();
   if(c.getResponseCode()!=200||c.getContentType()==null||!c.getContentType().toLowerCase(Locale.ROOT).startsWith(type))throw new IOException("inbox not confirmed");
   ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];
   try(InputStream in=c.getInputStream()){
    for(int n;(n=in.read(buffer))!=-1;){check();if(n==0||out.size()+n>max)throw new IOException("response limit");out.write(buffer,0,n);}
   }finally{Arrays.fill(buffer,(byte)0);}
   check();return out.toByteArray();
  }finally{connection=null;c.disconnect();}
 }
 static Item parse(JSONObject o)throws Exception{
  String id=o.getString("id"),sha=o.getString("audio_sha256");
  long time=o.getLong("received_at");int bytes=o.getInt("bytes");double seconds=o.getDouble("duration_seconds");
  if(!UUID.fromString(id).toString().equals(id)||!sha.matches("[0-9a-f]{64}")||time<=0||time>=4102444800L||
    bytes<8044||bytes>LIMIT||!Double.isFinite(seconds)||seconds<0.5||seconds>61||
    !"forwarded_sip".equals(o.optString("source"))||!"explicit_dtmf_1".equals(o.optString("consent"))||
    !Boolean.FALSE.equals(o.opt("caller_identity_verified")))throw new IOException("invalid consented message metadata");
  return new Item(id,time*1000L,seconds,bytes,sha);
 }
 List<Item> list()throws Exception{
  byte[] raw=get(PATH,"application/json",131072);
  try{
   JSONArray a=new JSONObject(new String(raw,StandardCharsets.UTF_8)).getJSONArray("messages");
   if(a.length()>100)throw new IOException("inbox limit");
   ArrayList<Item> items=new ArrayList<>();HashSet<String> ids=new HashSet<>();
   for(int i=0;i<a.length();i++){Item item=parse(a.getJSONObject(i));if(!ids.add(item.id()))throw new IOException("duplicate id");items.add(item);}
   check();return List.copyOf(items);
  }finally{Arrays.fill(raw,(byte)0);}
 }
 static String sha(byte[] data)throws Exception{
  StringBuilder b=new StringBuilder();for(byte v:MessageDigest.getInstance("SHA-256").digest(data))b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();
 }
 static void verifyWav(Item item,byte[] audio)throws Exception{
  if(audio.length!=item.bytes()||!sha(audio).equals(item.sha())||audio.length<44)throw new IOException("record integrity");
  ByteBuffer b=ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN);
  if(b.getInt(0)!=0x46464952||b.getInt(8)!=0x45564157||Integer.toUnsignedLong(b.getInt(4))+8!=audio.length)throw new IOException("invalid RIFF");
  boolean format=false,pcm=false;long frames=0;
  int p=12;
  for(;p<=audio.length-8;){
   int type=b.getInt(p);long size=Integer.toUnsignedLong(b.getInt(p+4));long end=p+8L+size;
   if(end>audio.length)throw new IOException("truncated WAV");
   if(type==0x20746d66){if(format||size<16||b.getShort(p+8)!=1||b.getShort(p+10)!=1||b.getInt(p+12)!=8000||b.getInt(p+16)!=16000||b.getShort(p+20)!=2||b.getShort(p+22)!=16)throw new IOException("unsupported PCM");format=true;}
   if(type==0x61746164){if(pcm||size%2!=0)throw new IOException("bad PCM");pcm=true;frames=size/2;}
   long next=end+(size&1);if(next>audio.length)throw new IOException("invalid padding");p=(int)next;
  }
  if(p!=audio.length||!format||!pcm||frames<4000||frames>488000||Math.abs(frames/8000.0-item.seconds())>0.001)throw new IOException("duration mismatch");
 }
 static void verifyExisting(Item item,File target,BooleanSupplier allowed)throws Exception{
  if(!allowed.getAsBoolean()||!Files.isDirectory(target.toPath(),LinkOption.NOFOLLOW_LINKS))throw new IOException("invalid archive directory");
  File record=new File(target,"record.json"),audio=new File(target,"audio");
  if(!Files.isRegularFile(record.toPath(),LinkOption.NOFOLLOW_LINKS)||record.length()<=0||record.length()>8192||!Files.isRegularFile(audio.toPath(),LinkOption.NOFOLLOW_LINKS))throw new IOException("incomplete archive");
  JSONObject j=new JSONObject(new String(Files.readAllBytes(record.toPath()),StandardCharsets.UTF_8));
  if(!"forwarded_sip".equals(j.optString("source"))||!"explicit_dtmf_1".equals(j.optString("consent"))||!Boolean.TRUE.equals(j.opt("consent_owner_attested"))||!item.id().equals(j.optString("source_id"))||item.time()!=j.optLong("time",-1)||item.bytes()!=j.optLong("bytes",-1)||!item.sha().equals(j.optString("audio_sha256")))throw new IOException("archive identity or consent mismatch");
  SecretaryArchiveIntegrity.verify(audio,item.bytes(),item.sha(),true,allowed);
 }
 synchronized boolean save(Item item,File root)throws Exception{
  check();
  // Metadata is obtained only by list(); revalidate identity before building the path.
  if(!UUID.fromString(item.id()).toString().equals(item.id())||!item.sha().matches("[0-9a-f]{64}"))throw new IOException("invalid id");
  File target=new File(root,"sip-"+item.id());
  if(target.exists()){verifyExisting(item,target,()->!closed&&allowed.getAsBoolean());return false;}
  byte[] audio=get(PATH+"/"+item.id()+"/audio","audio/wav",LIMIT);
  File tmp=new File(root,".sip-"+UUID.randomUUID());
  try{
   verifyWav(item,audio);check();
   File[] existing=root.listFiles(f->f.isDirectory()&&!f.getName().startsWith("."));
   if(existing==null||existing.length>=40||!tmp.mkdir())throw new IOException("archive limit");
   try(FileOutputStream out=new FileOutputStream(new File(tmp,"audio"))){out.write(audio);out.getFD().sync();}
   JSONObject record=new JSONObject().put("note","پیام منشی SIP — رضایت با کلید ۱؛ هویت تماس‌گیرنده تأیید نشده است.").put("time",item.time()).put("bytes",item.bytes()).put("consent_owner_attested",true).put("consent","explicit_dtmf_1").put("source","forwarded_sip").put("source_id",item.id()).put("audio_sha256",item.sha());
   try(FileOutputStream out=new FileOutputStream(new File(tmp,"record.json"))){out.write(record.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
   check();if(target.exists()){verifyExisting(item,target,()->!closed&&allowed.getAsBoolean());return false;}
   Files.move(tmp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE);
   return true;
  }finally{Arrays.fill(audio,(byte)0);File[] files=tmp.listFiles();if(files!=null)for(File f:files)f.delete();tmp.delete();}
 }
}
