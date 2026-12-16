package com.amin.v15.tunnelreview;

/** Speak only an exact owner-selected, current non-secretary text response.
 * Playback is not a command, identity verification or a live call. */
final class AssistantReplySpeech {
 static boolean valid(String id,String kind,String replyId,String text){
  return id!=null&&id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")&&"task".equals(kind)&&id.equals(replyId)&&text!=null&&!text.isBlank()&&text.length()<=3000&&text.indexOf(0)<0;
 }
}
