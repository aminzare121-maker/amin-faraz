package com.amin.voiceassistant.owner;
public final class SharedRepositoryTest {
 public static void main(String[] args){
  int n=0;
  for(String s:new String[]{"مخزن مشترک را باز کن","مخزن مشترک رو باز کن","پوشه مشترک را باز کن","برو تو مخزن مشترک","امین مخزن مشترک را باز کن","مخزن مشترک امین","فضای مشترک رو بیار"}){
    if(Command.parse(Conversation.command(s)).kind!=Command.Kind.SHARED_REPOSITORY)throw new AssertionError(s);n++;
  }
  for(String s:new String[]{"مخزن بانکی را باز کن","مخزن مشترک رمزارز را باز کن","مخزن مشترک را باز نکن","مخزن شخص دیگر را باز کن","امین گوشی را باز کن"}){
    if(Command.parse(Conversation.command(s)).kind==Command.Kind.SHARED_REPOSITORY)throw new AssertionError(s);n++;
  }
  System.out.println("PASS "+n+" shared repository voice scope checks");
 }
}
