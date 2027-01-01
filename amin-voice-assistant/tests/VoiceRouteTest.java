package com.amin.voiceassistant.owner;
public final class VoiceRouteTest {
 public static void main(String[] a){
  int n=0;for(int mask=0;mask<128;mask++){
   boolean[] b=new boolean[7];for(int j=0;j<7;j++)b[j]=(mask&(1<<j))!=0;
   if(VoiceRoute.request(b[0],b[1],b[2],b[3],b[4],b[5],b[6])!=(mask==127))throw new AssertionError("request "+mask);n++;
  }
  for(String word:new String[]{"باتری را بخوان","تلگرام رو باز کن","ارسال را تایید کن","امین گوشی را باز نکن","گوشی رو باز کن","امین گوشی را باز کن سپس صدا را کم کن","بانک را باز کن",null,""}){
   if(VoiceRoute.route(true,word)!=VoiceRoute.Action.IGNORE||VoiceRoute.route(false,word)!=VoiceRoute.Action.NORMAL)throw new AssertionError(word);n+=2;
  }
  if(VoiceRoute.route(true,"امین گوشی را باز کن")!=VoiceRoute.Action.CHECK_UNLOCK_VOICE||VoiceRoute.route(false,"امین گوشی را باز کن")!=VoiceRoute.Action.ALREADY_UNLOCKED)throw new AssertionError();n+=2;
  for(int mask=0;mask<16;mask++){
   boolean run=(mask&1)!=0,secure=(mask&2)!=0,locked=(mask&4)!=0,token=(mask&8)!=0;
   if(VoiceRoute.claim(run,secure,locked,token?"x":"wrong","x",100,120)!=(mask==15))throw new AssertionError("claim "+mask);n++;
  }
  if(VoiceRoute.claim(true,true,true,"x","x",120,120)||VoiceRoute.claim(true,true,true,null,"x",100,120)||VoiceRoute.claim(true,true,true,"","",100,120))throw new AssertionError();n+=3;
  System.out.println("PASS "+n+" lock request and token gate checks");
 }
}
