package com.amin.v15.tunnelreview;
import java.text.Normalizer;
import java.util.Locale;

public final class JarvisIntent {
 public enum Kind { NO_WAKE, NEED_COMMAND, TALK, TASK, STOP, BLOCKED, AMBIGUOUS }
 public record Decision(Kind kind,String text) {}
 static String clean(String s) {
  return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC)
   .replace('ي','ی').replace('ك','ک').replace('\u200c',' ')
   .replaceAll("[\\p{M}\\p{Cf}]","").replaceAll("[،؛؟?!,.]+"," ")
   .replaceAll("\\s+"," ").trim();
 }
 public static Decision classify(String input){
  String s=clean(input);String lower=s.toLowerCase(Locale.ROOT);
  if(!lower.equals("جارویس")&&!lower.startsWith("جارویس ")&&!lower.equals("jarvis")&&!lower.startsWith("jarvis "))return new Decision(Kind.NO_WAKE,"");
  int space=s.indexOf(' ');if(space<0)return new Decision(Kind.NEED_COMMAND,"");
  String cmd=s.substring(space+1).trim();
  if(cmd.isEmpty())return new Decision(Kind.NEED_COMMAND,"");
  if(cmd.matches("(قطع شو|قطع کن|توقف|خاموش شو|خاموش کن|ارتباط را قطع کن|ارتباط رو قطع کن)"))return new Decision(Kind.STOP,"");
  if(cmd.contains("بانک")||cmd.contains("رمز عبور")||cmd.contains("رمز پویا")||cmd.contains("کد تایید")||cmd.contains("کد تأیید")||cmd.toLowerCase(Locale.ROOT).contains("otp"))return new Decision(Kind.BLOCKED,"");
  if(cmd.matches("(بیا )?(با هم )?(صحبت کنیم|حرف بزنیم|گفتگو کنیم|گفت و گو کنیم|گفت وگو کنیم)")||cmd.matches("(میخوام|می خوام|می خواهم) (با تو )?(صحبت کنم|حرف بزنم|گفتگو کنم)")||cmd.matches("(چت صوتی|گفتگوی صوتی|گفت و گوی صوتی)( (را |رو )?(شروع کن|باز کن|فعال کن))?"))return new Decision(Kind.TALK,cmd);
  if(cmd.matches("(سلام|خوبی|هستی|الو|بیا|گوش کن|کمک کن)"))return new Decision(Kind.AMBIGUOUS,cmd);
  if(cmd.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2048)return new Decision(Kind.BLOCKED,"");
  return new Decision(Kind.TASK,cmd);
 }
}
