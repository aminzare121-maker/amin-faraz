package com.amin.voiceassistant.owner;

/** No inferred actions from arbitrary language: map only explicit, bounded
 * Persian phrases, and ask for clarification otherwise. Unlock is distinct. */
final class Conversation {
 static boolean unlock(String raw) {
  String s=Command.normalize(raw).replaceFirst("^دستیار ", "").replaceFirst("^امین[ ،,]+","امین ");
  return s.matches("امین (?:قفل گوشی|گوشی) (?:را |رو )?باز کن");
 }
 static String command(String raw){
  String s=Command.normalize(raw);
  if(s.isEmpty()||unlock(raw))return "";
  s=s.replaceFirst("^(?:دستیار امین|امین)[ ،,]+","").replaceFirst("^لطفا[ ،,]+","").replaceFirst("^لطفاً[ ،,]+","");
  if(s.isEmpty()||Command.financial(s))return s;
  // Preserve payload text and avoid changing meaning inside dictated/SMS text.
  if(s.startsWith("تایپ کن "))return "بنویس "+s.substring("تایپ کن ".length());
  if(s.matches("^(?:بنویس|پیامک|ارسال پیامک|جستجو کن|گوگل کن|نقشه|مسیر) .*"))return s;
  if(s.matches("(?:(?:بهم|به من) بگو )?(?:چند درصد شارژ (?:دارم|داره|مونده)|شارژ(?: گوشی| گوشیم)? (?:چقدره|چنده|چند درصده|چند درصد مونده|چقدر مونده)|باتری(?: گوشی| گوشیم)? (?:چقدره|چنده|چند درصده|چقدر شارژ داره))"))return "باتری را بخوان";
  if(s.matches("(?:بگو|ببین) (?:شارژ|باتری)(?: گوشی| گوشیم)? (?:چقدره|چنده|چند درصده|چقدر مونده)"))return "باتری را بخوان";
  if(s.matches("(?:چراغ قوه|چراغ گوشیم|فلش گوشی|فلش) (?:رو |را )?(?:روشن کن|روشنش کن)"))return "چراغ قوه را روشن کن";
  if(s.matches("(?:چراغ قوه|چراغ گوشیم|فلش گوشی|فلش) (?:رو |را )?(?:خاموش کن|خاموشش کن)"))return "چراغ قوه را خاموش کن";
  if(s.matches("(?:صدای گوشی|صدای گوشیم|صدا) (?:رو |را )?(?:کم کن|کمتر کن|بیار پایین)"))return "صدا را کم کن";
  if(s.matches("(?:صدای گوشی|صدای گوشیم|صدا) (?:رو |را )?(?:زیاد کن|بیشتر کن|ببر بالا|بلند کن)"))return "صدا را زیاد کن";
  if(s.matches("(?:صفحه|پیج) (?:رو |را )?(?:ببر بالا|بالا بکش)"))return "صفحه را بالا ببر";
  if(s.matches("(?:صفحه|پیج) (?:رو |را )?(?:بیار پایین|پایین بکش)"))return "صفحه را پایین ببر";
  if(s.matches("(?:برگرد عقب|برو عقب|برگرد به صفحه قبل)"))return "برگرد";
  if(s.matches("(?:برو صفحه اصلی|برو به صفحه اصلی|برو خونه)"))return "برو خانه";
  if(s.matches("(?:شماره|شماره تلفن) (?:روی|رو) صفحه (?:رو |را )?(?:بگو|بخوان|پیدا کن)"))return "شماره صفحه را بخوان";
  if(s.matches("(?:میکروفن|میکروفون|میکروفن برنامه|میکروفون برنامه) (?:رو |را )?(?:روشن کن|فعال کن|باز کن)"))return "میکروفون را فعال کن";
  // App names and commands with colloquial object marker.
  s=s.replaceFirst(" (?:رو|را) بازش کن$"," را باز کن").replaceFirst(" رو باز کن$"," را باز کن").replaceFirst(" (?:رو|را) (?:بیار|بازش بکن)$"," را باز کن");
  if(s.matches(".* (?:نکن|نزن|نگیر|نفرست|نرو|نخوان|نخون|نباشه)$"))return "";
  if(s.matches("^برو (?:تو|داخل|توی) .{1,40}$"))s=s.replaceFirst("^برو (?:تو|داخل|توی) ","")+" را باز کن";
  if(s.matches("^وارد .{1,40} شو$"))s=s.replaceFirst("^وارد ","").replaceFirst(" شو$"," را باز کن");
  if(s.matches("^(?:گوشی|قفل گوشی)(?: رو| را)? باز کن$"))return "";
  return s;
 }
 static boolean explicit(String raw){String s=Command.normalize(raw);return s.matches("^(?:دستیار امین|امین)[ ،,]+.+");}
 static boolean understood(String s){Command.Kind k=Command.parse(s).kind;return k!=Command.Kind.UNKNOWN||!RoutinePlan.parse(s).isEmpty();}
 static boolean clarificationSafe(String command){
  Command.Kind k=Command.parse(command).kind;
  return !ScreenGate.screenCommand(k)&&k!=Command.Kind.SMS_APPROVE&&k!=Command.Kind.BLOCKED&&k!=Command.Kind.UNKNOWN&&!unlock(command);
 }
}
