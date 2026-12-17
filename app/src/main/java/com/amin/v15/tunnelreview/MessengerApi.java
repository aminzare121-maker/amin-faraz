package com.amin.v15.tunnelreview;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
import java.util.*;

final class MessengerApi {
 record Inbound(String chat,String message,String text){}
 record Batch(List<Inbound> inquiries,String nextOffset){}
 private final MessengerProtocol.Provider provider;
 private final String token;
 private final MessengerRequestGate gate;
 MessengerApi(MessengerProtocol.Provider p,String t,java.util.function.BooleanSupplier allowed){MessengerProtocol.url(p,t,MessengerProtocol.Method.getMe);provider=p;token=t;gate=new MessengerRequestGate(allowed);}
 void close(){gate.close();}
 private JSONObject request(MessengerProtocol.Method method,JSONObject body)throws Exception {
  gate.check();
  HttpsURLConnection c=(HttpsURLConnection)new URL(MessengerProtocol.url(provider,token,method)).openConnection();
  Runnable abort=c::disconnect;
  try{
   gate.attach(abort);
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);
   c.setRequestMethod("POST");c.setDoOutput(true);c.setUseCaches(false);
   c.setRequestProperty("Content-Type","application/json; charset=utf-8");
   byte[] b=body.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);
   gate.check();
   try(OutputStream o=c.getOutputStream()){gate.check();o.write(b);}
   gate.check();
   if(c.getResponseCode()!=200)throw new IOException("provider HTTP failure");
   ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   try(InputStream in=c.getInputStream()){while((n=in.read(buf))!=-1){gate.check();if(n==0||out.size()+n>262144)throw new IOException("response size");out.write(buf,0,n);}}
   gate.check();
   JSONObject envelope=new JSONObject(out.toString("UTF-8"));
   if(provider==MessengerProtocol.Provider.BALE){
    if(!envelope.optBoolean("ok",false)||!envelope.has("result"))throw new IOException("provider rejected");
    if(method==MessengerProtocol.Method.getUpdates)return new JSONObject().put("updates",envelope.getJSONArray("result"));
    return envelope.getJSONObject("result");
   }
   if(!"OK".equals(envelope.optString("status")))throw new IOException("provider rejected");
   return envelope.getJSONObject("data");
  }finally{gate.detach(abort);c.disconnect();}
 }
 String identity()throws Exception{
  JSONObject o=request(MessengerProtocol.Method.getMe,new JSONObject());
  if(provider==MessengerProtocol.Provider.RUBIKA)o=o.getJSONObject("bot");
  else if(!o.optBoolean("is_bot",false))throw new IOException("not bot");
  String user=o.optString("username");
  if(!user.matches("[A-Za-z0-9_]{3,64}"))throw new IOException("unknown bot identity");
  return "@"+user;
 }
 Batch poll(String offset)throws Exception{
  JSONObject q=new JSONObject().put("limit",10);
  if(provider==MessengerProtocol.Provider.BALE){
   q.put("timeout",0);if(!offset.isEmpty())q.put("offset",Long.parseLong(offset));
  }else if(!offset.isEmpty())q.put("offset_id",offset);
  JSONObject response=request(MessengerProtocol.Method.getUpdates,q);
  JSONArray updates=response.getJSONArray("updates");
  if(updates.length()>10)throw new IOException("provider exceeded requested batch; cursor unchanged");
  List<Inbound> found=new ArrayList<>();String next=offset;
  long baleNext=offset.isEmpty()?0:Long.parseLong(offset);
  for(int i=0;i<updates.length();i++){
   JSONObject u=updates.getJSONObject(i);
   if(provider==MessengerProtocol.Provider.BALE){
    long id=u.getLong("update_id");if(id<0||id==Long.MAX_VALUE)throw new IOException("invalid update id");
    baleNext=Math.max(baleNext,id+1);
    JSONObject m=u.optJSONObject("message");if(m==null)continue;
    JSONObject chat=m.optJSONObject("chat"),sender=m.optJSONObject("from");
    if(chat==null||sender==null||!"private".equals(chat.optString("type"))||sender.optBoolean("is_bot",true))continue;
    String cid=chat.optString("id"),mid=m.optString("message_id"),text=m.optString("text");
    if(!cid.equals(sender.optString("id"))||!MessengerProtocol.validId(cid)||!MessengerProtocol.validId(mid)||!MessengerProtocol.requested(text))continue;
    found.add(new Inbound(cid,mid,text));
   }else{
    if(!"NewMessage".equals(u.optString("type")))continue;
    JSONObject m=u.optJSONObject("new_message");
    if(m==null||!"User".equals(m.optString("sender_type"))||m.optBoolean("is_edited",false))continue;
    String cid=u.optString("chat_id"),mid=m.optString("message_id"),text=m.optString("text");
    if(!MessengerProtocol.validId(cid)||!MessengerProtocol.validId(mid)||!MessengerProtocol.requested(text))continue;
    JSONObject chat=request(MessengerProtocol.Method.getChat,new JSONObject().put("chat_id",cid)).getJSONObject("chat");
    if(!"User".equals(chat.optString("chat_type"))||!cid.equals(chat.optString("chat_id"))||!m.optString("sender_id").equals(chat.optString("user_id")))continue;
    found.add(new Inbound(cid,mid,text));
   }
  }
  if(provider==MessengerProtocol.Provider.BALE)next=Long.toString(baleNext);
  else{
   next=response.optString("next_offset_id",offset);
   if(!next.isEmpty()&&!next.matches("[A-Za-z0-9_\\-]{1,256}"))throw new IOException("invalid cursor");
  }
  return new Batch(List.copyOf(found),next);
 }
 String reply(Inbound in)throws Exception{
  if(in==null||!MessengerProtocol.validId(in.chat())||!MessengerProtocol.validId(in.message())||!MessengerProtocol.requested(in.text()))throw new IOException("no valid inquiry");
  JSONObject body=new JSONObject().put("text",MessengerProtocol.replyText(in.text()));
  if(provider==MessengerProtocol.Provider.BALE)body.put("chat_id",Long.parseLong(in.chat())).put("reply_to_message_id",Long.parseLong(in.message()));
  else body.put("chat_id",in.chat()).put("reply_to_message_id",in.message());
  String id=request(MessengerProtocol.Method.sendMessage,body).optString("message_id");
  if(!MessengerProtocol.validId(id))throw new IOException("delivery unconfirmed");
  return id;
 }
}
