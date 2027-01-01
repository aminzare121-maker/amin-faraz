package com.amin.voiceassistant.owner;
public class ConversationTest {
 static int n;static void ok(boolean x){if(!x)throw new AssertionError("check "+n);n++;}
 static void test(String s,Command.Kind k){ok(Command.parse(Conversation.command(s)).kind==k);}
 public static void main(String[] a){
  test("شارژ گوشیم چقدره",Command.Kind.BATTERY);
  test("بهم بگو چند درصد شارژ دارم",Command.Kind.BATTERY);
  test("امین، باتری را بخوان",Command.Kind.BATTERY);
  test("دستیار امین، شارژ گوشی چنده",Command.Kind.BATTERY);
  test("فلش گوشی رو روشن کن",Command.Kind.TORCH_ON);
  test("چراغ گوشیم رو خاموش کن",Command.Kind.TORCH_OFF);
  test("صدای گوشیم رو کم کن",Command.Kind.VOLUME_DOWN);
  test("صدای گوشی رو ببر بالا",Command.Kind.VOLUME_UP);
  test("صفحه رو بالا بکش",Command.Kind.SCREEN_UP);
  test("برو خونه",Command.Kind.SCREEN_HOME);
  test("تلگرام رو باز کن",Command.Kind.OPEN_APP);
  test("برو تو ChatGPT",Command.Kind.OPEN_APP);
  test("همراه بانک رو باز کن",Command.Kind.BLOCKED);
  test("انتقال پول",Command.Kind.BLOCKED);
  test("چراغ قوه رو روشن نکن",Command.Kind.UNKNOWN);
  test("گوشی رو باز کن",Command.Kind.UNKNOWN);
  ok(Conversation.unlock("امین گوشی را باز کن"));
  ok(Conversation.unlock("امین، گوشی رو باز کن"));
  ok(Conversation.unlock("دستیار امین قفل گوشی را باز کن"));
  ok(!Conversation.unlock("گوشی را باز کن"));
  ok(!Conversation.unlock("امین گوشی را باز نکن"));
  ok(!Conversation.unlock("امین گوشی را باز کن سپس تلگرام را باز کن"));
  ok(Conversation.command("امین گوشی را باز کن").isEmpty());
  ok(Conversation.clarificationSafe("باتری را بخوان"));
  ok(!Conversation.clarificationSafe("بنویس سلام"));
  ok(!Conversation.clarificationSafe("ارسال را تایید کن"));
  ok(!Conversation.clarificationSafe("بانک را باز کن"));
  ok(!Conversation.clarificationSafe("امین گوشی را باز کن"));
  ok(!Conversation.clarificationSafe("حدس بزن"));
  ok(Conversation.understood("باتری را بخوان سپس صدا را کم کن"));
  ok(AppNames.matches("ChatGPT","com.openai.chatgpt","چت جی بی تی"));
  ok(!AppNames.matches("Not ChatGPT","com.other.app","چت جی بی تی"));
  System.out.println("PASS "+n+" conversation and lock separation checks");
 }
}
