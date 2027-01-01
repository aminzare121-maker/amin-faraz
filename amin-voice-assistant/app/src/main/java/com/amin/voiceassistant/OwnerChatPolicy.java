package com.amin.voiceassistant.owner;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;
/** Pure policy for an owner-initiated text exchange. This is not executable
 * remote code, and never grants access to a new phone capability. */
final class OwnerChatPolicy {
 static final String PROTOCOL="amin-dot-chat-v1", ACTION="chat_text";
 static final int MAX_BYTES=4096;
 static final long TTL=600000L;
 private static final Pattern UUID_PATTERN=Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
 static boolean id(String x){return x!=null&&UUID_PATTERN.matcher(x).matches();}
 static boolean bounded(String x){if(x==null||x.trim().isEmpty()||x.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)return false;for(int i=0;i<x.length();i++){char c=x.charAt(i);if(Character.isISOControl(c)&&c!='\n'&&c!='\t')return false;if(Character.isHighSurrogate(c)){if(i+1>=x.length()||!Character.isLowSurrogate(x.charAt(++i)))return false;}else if(Character.isLowSurrogate(c))return false;}return true;}
 static final class Request {
  final String mailbox,room,id,challenge,text; final long created,expires;
  Request(String mailbox,String room,String id,String challenge,String text,long created){
   if(!OwnerChatPolicy.id(mailbox)||!OwnerChatPolicy.id(room)||!OwnerChatPolicy.id(id)||!OwnerChatPolicy.id(challenge)||!bounded(text)||created<=0||created>Long.MAX_VALUE-TTL)throw new IllegalArgumentException();
   this.mailbox=mailbox;this.room=room;this.id=id;this.challenge=challenge;this.text=text;this.created=created;this.expires=created+TTL;
  }
 }
 static Request start(boolean owner,boolean unlocked,boolean visible,boolean explicitSend,boolean pending,String mailbox,String room,String text,long now){
  if(!owner||!unlocked||!visible||!explicitSend||pending||!bounded(text))return null;
  return new Request(mailbox,room,UUID.randomUUID().toString(),UUID.randomUUID().toString(),text,now);
 }
 static boolean accept(Request p,boolean owner,boolean unlocked,boolean visible,boolean consumed,
  String protocol,String kind,String action,String mailbox,String room,String id,String challenge,String text,long issued,long expires,long now){
  return p!=null&&owner&&unlocked&&visible&&!consumed&&PROTOCOL.equals(protocol)&&"response".equals(kind)&&ACTION.equals(action)&&p.mailbox.equals(mailbox)&&p.room.equals(room)&&p.id.equals(id)&&p.challenge.equals(challenge)&&bounded(text)&&p.expires==expires&&p.created<=issued&&issued<=now&&now<p.expires;
 }
 // Reply is always display-only, never passed to command parser or accessibility.
 static String renderText(Request p,boolean valid,String text){return p!=null&&valid&&bounded(text)?text:null;}
}
