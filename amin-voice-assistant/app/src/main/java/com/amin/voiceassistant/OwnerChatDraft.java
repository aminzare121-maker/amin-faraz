package com.amin.voiceassistant.owner;
/** One local transcription; never submits audio, text, or an action itself. */
final class OwnerChatDraft {
 private static long until=-1;private static String draft;
 static synchronized void arm(long now){until=now+20000L;draft=null;}
 static synchronized boolean active(long now){return until>=0&&now<until;}
 static synchronized boolean capture(boolean owner,boolean visible,boolean unlocked,long now,String text){
  if(!owner||!visible||!unlocked||!active(now)||!OwnerChatPolicy.bounded(text))return false;
  draft=text;until=-1;return true;
 }
 static synchronized String take(){String s=draft;draft=null;return s;}
 static synchronized void cancel(){until=-1;draft=null;}
}
