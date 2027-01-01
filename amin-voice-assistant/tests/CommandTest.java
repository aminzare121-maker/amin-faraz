package com.amin.voiceassistant.owner;
public class CommandTest {
 static int n;
 static void check(String s,Command.Kind k){Command c=Command.parse(s);if(c.kind!=k)throw new AssertionError(s+": "+c.kind+" != "+k);n++;}
 public static void main(String[] args){
 check("باتری را بخوان",Command.Kind.BATTERY);check("شارژ گوشی را بگو",Command.Kind.BATTERY);check("درصد باتری را بخوان",Command.Kind.BATTERY);
 check("چراغ‌قوه را روشن کن",Command.Kind.TORCH_ON);check("چراغ قوه خاموش کن",Command.Kind.TORCH_OFF);
 check("صدا را زیاد کن",Command.Kind.VOLUME_UP);check("صدا کم کن",Command.Kind.VOLUME_DOWN);check("بی صدا کن",Command.Kind.MUTE);check("صدا را وصل کن",Command.Kind.UNMUTE);
 check("تنظیمات گوشی را باز کن",Command.Kind.SETTINGS);check("تنظیمات وای فای را باز کن",Command.Kind.WIFI);check("تنظیمات بلوتوث باز کن",Command.Kind.BLUETOOTH);check("تنظیمات صفحه باز کن",Command.Kind.DISPLAY);check("تنظیمات صدا باز کن",Command.Kind.SOUND);
 check("دوربین را باز کن",Command.Kind.CAMERA);check("ساعت را باز کن",Command.Kind.CLOCK);check("تایمر ۵ دقیقه تنظیم کن",Command.Kind.TIMER);
 if(Command.parse("تایمر ۵ دقیقه تنظیم کن").number!=300)throw new AssertionError();n++;
 check("زنگ ساعت ۰۷:۲۵ بگذار",Command.Kind.ALARM);if(Command.parse("زنگ ساعت ۰۷:۲۵ بگذار").number!=445)throw new AssertionError();n++;
 check("شماره ۰۹۱۲۳۴۵۶۷۸۹ را بگیر",Command.Kind.DIAL);check("پیامک به ۰۹۱۲۳۴۵۶۷۸۹ متن سلام",Command.Kind.SMS);check("گوگل کن آب و هوا",Command.Kind.SEARCH);check("مسیر شیراز",Command.Kind.MAP);check("برنامه تلگرام را باز کن",Command.Kind.OPEN_APP);
 check("همراه بانک را باز کن",Command.Kind.BLOCKED);check("انتقال پول",Command.Kind.BLOCKED);check("بایننس باز کن",Command.Kind.BLOCKED);check("رمز ارز بخر",Command.Kind.BLOCKED);check("پیامک به 09123456789 متن رمز ارز انتقال بده",Command.Kind.BLOCKED);
 check("کیف پول را باز کن",Command.Kind.BLOCKED);check("تایمر ۰ دقیقه",Command.Kind.UNKNOWN);check("زنگ ساعت ۲۴:۰۰",Command.Kind.UNKNOWN);check("تایمر 999 دقیقه",Command.Kind.UNKNOWN);
 check("شماره 123 را بگیر",Command.Kind.UNKNOWN);check("باتری را بخوان سپس پیام بفرست",Command.Kind.UNKNOWN);check("باتری را بخوان\n",Command.Kind.UNKNOWN);check("دستور نامعلوم",Command.Kind.UNKNOWN);check("برنامه بانک باز کن",Command.Kind.BLOCKED);check(null,Command.Kind.UNKNOWN);
 System.out.println("PASS "+n+" parser checks");
 }
}
