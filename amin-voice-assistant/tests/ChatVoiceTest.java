package com.amin.voiceassistant.owner;
public class ChatVoiceTest {
 static int n; static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 public static void main(String[] args){
 Command c=Command.parse("بنویس سلام امین خوبی");check(c.kind==Command.Kind.SCREEN_DICTATE);check(c.value.equals("سلام امین خوبی"));
 check(Command.parse("بنویس شماره 09123456789").kind==Command.Kind.SCREEN_DICTATE);
 check(Command.parse("بنویس رمز عبور").kind==Command.Kind.BLOCKED);
 check(Command.parse("بنویس انتقال وجه").kind==Command.Kind.BLOCKED);
 check(Command.parse("میکروفون برنامه را روشن کن").kind==Command.Kind.SCREEN_MIC);
 check(Command.parse("میکروفن را فعال کن").kind==Command.Kind.SCREEN_MIC);
 check(ScreenGate.micLabel("Turn on microphone"));check(ScreenGate.micLabel("فعال کردن میکروفون"));
 check(!ScreenGate.micLabel("Record voice message"));check(!ScreenGate.micLabel("Send voice message"));check(!ScreenGate.micLabel("Allow microphone"));check(!ScreenGate.micLabel("میکروفون"));
 check(ScreenGate.safeEditor("com.whatsapp",0x20001,""));
 check(ScreenGate.safeEditor("org.telegram.messenger",0x41,""));
 check(ScreenGate.safeEditor("org.example.chat",1,"Message"));
 check(!ScreenGate.safeEditor("org.example.other",1,"Search"));
 check(!ScreenGate.safeEditor("com.whatsapp",0x81,"Message"));
 check(!ScreenGate.safeEditor("com.whatsapp",0x91,"Message"));
 check(!ScreenGate.safeEditor("com.whatsapp",0xe1,"Message"));
 check(!ScreenGate.safeEditor("com.whatsapp",0x21,"Message"));
 check(!ScreenGate.safeEditor("com.whatsapp",2,"Message"));
 check(!ScreenGate.safeEditor("com.whatsapp",0x20001,"Password"));
 check(!ScreenGate.safeEditor("com.whatsapp",0x20001,"کد تایید"));
 check(!ScreenGate.safeEditor("com.whatsapp",1,"Search"));
 check(VoiceFrameGate.wakeCommand("دستیار امین، بنویس سلام").equals("بنویس سلام"));
 check(RoutinePlan.parse("صدا را کم کن سپس میکروفون برنامه را روشن کن").isEmpty());
 System.out.println("PASS "+n+" explicit chat dictation/mic control gate checks");
 }
}
