package com.amin.voiceassistant.owner;
/** A lock-screen voice match permits only a short-lived credential-screen request.
 * Nothing here grants access to an already locked device. */
final class VoiceRoute {
 enum Action { IGNORE, CHECK_UNLOCK_VOICE, ALREADY_UNLOCKED, NORMAL }
 static Action route(boolean locked, String transcript){
  boolean unlock=Conversation.unlock(transcript);
  if(locked)return unlock?Action.CHECK_UNLOCK_VOICE:Action.IGNORE;
  return unlock?Action.ALREADY_UNLOCKED:Action.NORMAL;
 }
 static boolean request(boolean running,boolean secure,boolean locked,boolean enrolled,boolean fresh,boolean screenOn,boolean speakerMatched){
  return running&&secure&&locked&&enrolled&&fresh&&screenOn&&speakerMatched;
 }
 static boolean claim(boolean running,boolean secure,boolean locked,String token,String expected,long now,long expiration){
  return running&&secure&&locked&&token!=null&&!token.isEmpty()&&token.equals(expected)&&now<expiration;
 }
}
