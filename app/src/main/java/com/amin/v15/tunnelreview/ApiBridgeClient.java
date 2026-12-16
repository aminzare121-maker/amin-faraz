package com.amin.v15.tunnelreview;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Explicitly configured, independent text API only. No ChatGPT session,
 * local device actions, files, voice or provider API key. */
final class ApiBridgeClient {
 static final int MAX_TEXT=2048,MAX_RESPONSE=65536,MAX_REPLY=8192;
 static final String PATH="/v1/jarvis/reply";
 record Request(String id,String text){}
 record Reply(String id,String text){}
 interface ConnectionFactory { HttpsURLConnection open(URL url)throws IOException; }

 static URL endpoint(String raw)throws Exception{
  if(raw==null||raw.length()>1024)throw new IOException("invalid endpoint");
  URI u=new URI(raw.trim());
  String host=u.getHost();
  if(!"https".equals(u.getScheme())||host==null||u.getRawUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null||
    (u.getPort()!=-1&&u.getPort()!=443)||
    !host.matches("(?i)[a-z0-9](?:[a-z0-9.-]{0,251}[a-z0-9])?")||
    !host.matches("(?i).*\\.[a-z][a-z0-9-]*")||host.contains("..")||
    !Set.of("","/",PATH).contains(u.getRawPath()))throw new IOException("invalid HTTPS endpoint");
  return new URL("https",host.toLowerCase(Locale.ROOT),PATH);
 }
 static boolean validToken(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
 static boolean textAllowed(String s){
  if(s==null||s.trim().isEmpty()||s.getBytes(StandardCharsets.UTF_8).length>MAX_TEXT)return false;
  String normalized=JarvisIntent.clean(s).toLowerCase(Locale.ROOT);
  if(JarvisIntent.classify("جارویس "+normalized).kind()==JarvisIntent.Kind.BLOCKED)return false;
  return !normalized.matches("(?s).*(password|passcode|api[ _-]?key|secret[ _-]?key|verification code|sk-[a-z0-9_-]+|شماره کارت|شماره شبا|رمز کارت|کلید خصوصی|توکن خصوصی).*");
 }
 static Request request(String text)throws IOException{
  if(!textAllowed(text))throw new IOException("invalid or excluded text");
  return new Request(UUID.randomUUID().toString(),text);
 }
 private static void validate(Request r)throws IOException{
  if(r==null||r.id()==null||!r.id().matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||!textAllowed(r.text()))throw new IOException("invalid request");
 }
 static byte[] encode(Request r)throws Exception{
  validate(r);return new JSONObject().put("id",r.id()).put("text",r.text()).toString().getBytes(StandardCharsets.UTF_8);
 }
 static Reply decode(Request r,byte[] raw)throws Exception{
  validate(r);
  if(raw==null||raw.length==0||raw.length>MAX_RESPONSE)throw new IOException("invalid response size");
  String body=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString();
  JSONObject o=new JSONObject(body);
  if(!r.id().equals(o.opt("id"))||!"completed".equals(o.opt("status"))||!"separate_openai_api".equals(o.opt("source"))||!(o.opt("text") instanceof String))throw new IOException("reply identity or completion not verified");
  String text=(String)o.opt("text");
  if(text.trim().isEmpty()||text.getBytes(StandardCharsets.UTF_8).length>MAX_REPLY)throw new IOException("invalid reply text");
  return new Reply(r.id(),text);
 }
 static final class Call {
  private final URL url;private final Request request;private final BooleanSupplier allowed;private final ConnectionFactory factory;
  private final AtomicBoolean started=new AtomicBoolean(),cancelled=new AtomicBoolean();
  private volatile HttpsURLConnection current;
  private String token;
  Call(String endpoint,String token,Request request,BooleanSupplier allowed)throws Exception{
   this(endpoint,token,request,allowed,u->(HttpsURLConnection)u.openConnection());
  }
  // Alternate connection factory is used only by isolated androidTest code.
  // Production uses the platform's default TLS and hostname verification.
  Call(String endpoint,String token,Request request,BooleanSupplier allowed,ConnectionFactory factory)throws Exception{
   this.url=endpoint(endpoint);validate(request);
   if(!validToken(token)||allowed==null||factory==null)throw new IOException("invalid authorization");
   this.token=token;this.request=request;this.allowed=allowed;this.factory=factory;
  }
  private void requireActive()throws IOException{if(cancelled.get()||!allowed.getAsBoolean())throw new InterruptedIOException("cancelled");}
  void cancel(){cancelled.set(true);HttpsURLConnection c=current;if(c!=null)c.disconnect();}
  Reply execute()throws Exception{
   if(!started.compareAndSet(false,true))throw new IOException("request already attempted");
   byte[] body=null,buffer=new byte[4096];HttpsURLConnection c=null;
   try{
    requireActive();body=encode(request);
    c=factory.open(url);current=c;
    c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(40000);
    c.setUseCaches(false);c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(body.length);
    c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("Accept","application/json");
    requireActive();
    try(OutputStream out=c.getOutputStream()){requireActive();out.write(body);}
    requireActive();
    if(c.getResponseCode()!=200)throw new IOException("backend did not confirm completion");
    String type=c.getContentType();
    if(type==null||!type.toLowerCase(Locale.ROOT).startsWith("application/json"))throw new IOException("invalid response type");
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){
     for(int n;(n=in.read(buffer))!=-1;){requireActive();if(n==0||out.size()+n>MAX_RESPONSE)throw new IOException("response exceeds bound");out.write(buffer,0,n);}
    }
    requireActive();return decode(request,out.toByteArray());
   }finally{
    token=null;Arrays.fill(buffer,(byte)0);if(body!=null)Arrays.fill(body,(byte)0);
    current=null;if(c!=null)c.disconnect();
   }
  }
 }
}
