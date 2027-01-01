package com.amin.voiceassistant.owner;
import java.text.Normalizer;
import java.util.regex.*;
import java.util.Locale;

public final class Command {
 public enum Kind { BATTERY,TORCH_ON,TORCH_OFF,VOLUME_UP,VOLUME_DOWN,MUTE,UNMUTE,SETTINGS,WIFI,BLUETOOTH,DISPLAY,SOUND,CAMERA,CLOCK,OPEN_APP,SEARCH,MAP,TIMER,ALARM,DIAL,SMS,SMS_DIRECT,SMS_APPROVE,SMS_CANCEL,CONTACT,SCREEN_UP,SCREEN_DOWN,SCREEN_BACK,SCREEN_HOME,SCREEN_CLICK,SCREEN_NUMBER,SCREEN_DICTATE,SCREEN_MIC,SHARED_REPOSITORY,HELP,BLOCKED,UNKNOWN }
 public final Kind kind; public final String value,extra; public final int number;
 private Command(Kind k,String v,String e,int n){kind=k;value=v;extra=e;number=n;}
 static Command c(Kind k){return new Command(k,"","",0);}
 static Command v(Kind k,String v){return new Command(k,v,"",0);}
 static String normalize(String input) {
  if(input==null||input.length()>300)return "";
  String s=Normalizer.normalize(input,Normalizer.Form.NFC).replace("ي","ی").replace("ى","ی").replace("ك","ک").replace('\u200c',' ').replace('\u200d',' ');
  StringBuilder b=new StringBuilder();
  for(int i=0;i<s.length();i++){char x=s.charAt(i);if(Character.isISOControl(x)||Character.getType(x)==Character.FORMAT)return "";int d=Character.digit(x,10);b.append(d>=0?(char)('0'+d):x);}
  return b.toString().trim().replaceAll("\\s+"," ").replaceAll("[؟?!،.]+$","").trim().toLowerCase(Locale.ROOT);
 }
 static boolean financial(String s){return Pattern.compile("(بانک|حساب بانکی|کارت به کارت|کارتبهکارت|انتقال پول|انتقال وجه|واریز|برداشت|پرداخت|رمز ارز|رمزارز|ارز دیجیتال|بیت کوین|بیتکوین|تتر|کیف پول|صرافی|crypto|wallet|bank|payment|binance|coinbase|trust wallet|metamask|نوبیتکس|والکس|بایننس|شاپرک|همراه کارت|آپ پرداخت|زرین پال|زرینپال|ایران کیش|ساتنا|پایا|شبا|همراه بانک|همراهبانک|موبایل بانک|موبایلبانک|مفید|کارگزاری|ترید|بورس|صراف)").matcher(s).find();}
 static int bounded(String s,int lo,int hi){try{int n=Integer.parseInt(s);return n>=lo&&n<=hi?n:-1;}catch(Exception e){return -1;}}
 public static Command parse(String raw){
  String s=normalize(raw);if(s.isEmpty())return c(Kind.UNKNOWN);
  if(financial(s))return c(Kind.BLOCKED);
  if(s.matches("(?:مخزن|پوشه|فضای|فایل های) مشترک(?: دستیار| امین)?(?: را| رو)?(?: باز کن| نشون بده| نشان بده| بیار)?"))return c(Kind.SHARED_REPOSITORY);
  if(s.equals("ارسال را تایید کن")||s.equals("ارسال را تأیید کن"))return c(Kind.SMS_APPROVE);
  if(s.equals("ارسال را لغو کن"))return c(Kind.SMS_CANCEL);
  if(s.equals("صفحه را بالا ببر")||s.equals("بالا برو"))return c(Kind.SCREEN_UP);
  if(s.equals("صفحه را پایین ببر")||s.equals("پایین برو"))return c(Kind.SCREEN_DOWN);
  if(s.equals("برگرد")||s.equals("برگشت"))return c(Kind.SCREEN_BACK);
  if(s.equals("برو خانه")||s.equals("صفحه اصلی"))return c(Kind.SCREEN_HOME);
  if(s.matches("(?:میکروفون|میکروفن)(?: برنامه| این برنامه)?(?: را)? (?:روشن|فعال|باز)(?: کن)?"))return c(Kind.SCREEN_MIC);
  if(s.startsWith("بنویس ")){String body=raw==null?"":raw.trim();Matcher dict=Pattern.compile("^بنویس\\s+(.{1,200})$",Pattern.UNICODE_CASE).matcher(body);if(!dict.matches())return c(Kind.UNKNOWN);String content=dict.group(1);return ScreenGate.safeDictation(content)?v(Kind.SCREEN_DICTATE,content):c(Kind.BLOCKED);}
  if(s.equals("شماره صفحه را بخوان")||s.equals("شماره تلفن صفحه را پیدا کن"))return c(Kind.SCREEN_NUMBER);
  if(s.startsWith("دکمه ")&&s.endsWith(" را بزن")){String label=s.substring(5,s.length()-7).trim();return ScreenGate.safeLabel(label)?v(Kind.SCREEN_CLICK,label):c(Kind.BLOCKED);}
  if(s.contains(" و بعد ")||s.contains(" سپس ")||s.contains(" بعدش ")||s.contains(";")||s.contains("؛"))return c(Kind.UNKNOWN);
  if(s.matches("(شارژ|باتری)( گوشی)?( را)?( بخوان| چنده| چند درصد است| چند درصده| بگو| چند درصد| چقدر است| چقدره)?")||s.equals("درصد باتری")||s.equals("درصد باتری را بخوان"))return c(Kind.BATTERY);
  if(s.matches("چراغ( قوه)?( را)? روشن( کن)?"))return c(Kind.TORCH_ON);
  if(s.matches("چراغ( قوه)?( را)? خاموش( کن)?"))return c(Kind.TORCH_OFF);
  if(s.matches("صدا( را)? (زیاد|بلند)( کن)?"))return c(Kind.VOLUME_UP);
  if(s.matches("صدا( را)? (کم|آرام)( کن)?"))return c(Kind.VOLUME_DOWN);
  if(s.matches("(صدا( را)? قطع( کن)?|بی صدا( کن)?)"))return c(Kind.MUTE);
  if(s.matches("(صدا( را)? وصل( کن)?|از بی صدا خارج کن)"))return c(Kind.UNMUTE);
  if(s.matches("تنظیمات( گوشی)?( را)? باز کن"))return c(Kind.SETTINGS);
  if(s.matches("تنظیمات (وای فای|وایفای|wi-fi|wifi)( را)? باز کن"))return c(Kind.WIFI);
  if(s.matches("تنظیمات (بلوتوث|bluetooth)( را)? باز کن"))return c(Kind.BLUETOOTH);
  if(s.matches("تنظیمات (صفحه|نمایشگر|نمایش)( را)? باز کن"))return c(Kind.DISPLAY);
  if(s.matches("تنظیمات صدا( را)? باز کن"))return c(Kind.SOUND);
  if(s.matches("دوربین( را)? باز کن"))return c(Kind.CAMERA);
  if(s.matches("ساعت( را)? باز کن"))return c(Kind.CLOCK);
  if(s.equals("راهنما")||s.equals("چه کارهایی بلدی"))return c(Kind.HELP);
  Matcher m=Pattern.compile("^(?:تایمر|زمان سنج) (\\d{1,3}) (دقیقه|ثانیه)(?: ای)?(?: تنظیم کن| بگذار| شروع کن)?$").matcher(s);
  if(m.matches()){int n=bounded(m.group(1),1,120);if(n<0)return c(Kind.UNKNOWN);return new Command(Kind.TIMER,"","",n*(m.group(2).equals("دقیقه")?60:1));}
  m=Pattern.compile("^(?:زنگ|آلارم)(?: ساعت)? (\\d{1,2})(?::(\\d{2}))?(?: تنظیم کن| بگذار)?$").matcher(s);
  if(m.matches()){int h=bounded(m.group(1),0,23),n=m.group(2)==null?0:bounded(m.group(2),0,59);return h<0||n<0?c(Kind.UNKNOWN):new Command(Kind.ALARM,"","",h*60+n);}
  m=Pattern.compile("^(?:شماره|تماس با) (\\+?[0-9]{7,15})(?: را بگیر| بگیر| را باز کن)?$").matcher(s);
  if(m.matches())return v(Kind.DIAL,m.group(1));
  m=Pattern.compile("^شماره (?:مخاطب )?(.{1,60}?) را (?:بخوان|پیدا کن)$").matcher(s);
  if(m.matches())return v(Kind.CONTACT,m.group(1));
  m=Pattern.compile("^ارسال پیامک به ((?:09[0-9]{9}|[+]989[0-9]{9})) متن (.{1,70})$").matcher(s);
  if(m.matches()&&!m.group(2).matches(".*(رمز|کد تایید|کد تأیید|otp|password).*"))return new Command(Kind.SMS_DIRECT,m.group(1),m.group(2),0);
  m=Pattern.compile("^پیامک به (\\+?[0-9]{7,15}) متن (.{1,160})$").matcher(s);
  if(m.matches())return new Command(Kind.SMS,m.group(1),m.group(2),0);
  m=Pattern.compile("^(?:جستجو کن|جست و جو کن|گوگل کن) (.{1,160})$").matcher(s);
  if(m.matches())return v(Kind.SEARCH,m.group(1));
  m=Pattern.compile("^(?:نقشه|مسیر) (.{1,160})$").matcher(s);
  if(m.matches())return v(Kind.MAP,m.group(1));
  m=Pattern.compile("^(?:برنامه )?(.{1,40}?)(?: را)? باز کن$").matcher(s);
  if(m.matches())return v(Kind.OPEN_APP,m.group(1).trim());
  return c(Kind.UNKNOWN);
 }
}
