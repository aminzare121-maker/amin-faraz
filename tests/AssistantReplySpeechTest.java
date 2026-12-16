package com.amin.v15.tunnelreview;
public final class AssistantReplySpeechTest {
 public static void main(String[] args){
  String a="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",b="bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
  if(!AssistantReplySpeech.valid(a,"task",a,"پاسخ واقعی")||AssistantReplySpeech.valid(a,"task",b,"wrong")||AssistantReplySpeech.valid(a,"secretary_review",a,"private")||AssistantReplySpeech.valid(a,"local_self_test",a,"nonce")||AssistantReplySpeech.valid(a,"task",a,"")||AssistantReplySpeech.valid(a,"task",a,"x".repeat(3001)))throw new AssertionError();
  System.out.println("ASSISTANT_REPLY_SPEECH_SCOPE=PASS; validation only, not Android playback");
 }
}
