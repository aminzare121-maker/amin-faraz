package com.amin.voiceassistant.owner;
import java.util.*;
public class AdvancedTest {
 static int n; static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 static void kind(String s,Command.Kind k){check(Command.parse(s).kind==k);}
 public static void main(String[] args){
  kind("ارسال پیامک به ۰۹۱۲۳۴۵۶۷۸۹ متن سلام",Command.Kind.SMS_DIRECT);
  kind("ارسال پیامک به ۱۲۳ متن سلام",Command.Kind.UNKNOWN);
  kind("ارسال پیامک به ۰۹۱۲۳۴۵۶۷۸۹ متن انتقال پول",Command.Kind.BLOCKED);
  kind("ارسال پیامک به ۰۹۱۲۳۴۵۶۷۸۹ متن رمز حساب",Command.Kind.UNKNOWN);
  kind("ارسال را تایید کن",Command.Kind.SMS_APPROVE);kind("ارسال را لغو کن",Command.Kind.SMS_CANCEL);
  kind("شماره مخاطب علی را بخوان",Command.Kind.CONTACT);
  kind("شماره صفحه را بخوان",Command.Kind.SCREEN_NUMBER);
  kind("صفحه را پایین ببر",Command.Kind.SCREEN_DOWN);kind("صفحه را بالا ببر",Command.Kind.SCREEN_UP);
  kind("برگرد",Command.Kind.SCREEN_BACK);kind("برو خانه",Command.Kind.SCREEN_HOME);
  kind("دکمه بعدی را بزن",Command.Kind.SCREEN_CLICK);kind("دکمه اجازه را بزن",Command.Kind.BLOCKED);
  kind("دکمه ارسال را بزن",Command.Kind.BLOCKED);kind("دکمه حذف را بزن",Command.Kind.BLOCKED);
  check(ScreenGate.safePackage("org.example.reader",new HashSet<>(Arrays.asList("org.example.reader")),"com.amin.voiceassistant.owner"));
  check(!ScreenGate.safePackage("com.android.settings",new HashSet<>(Arrays.asList("com.android.settings")),"com.amin.voiceassistant.owner"));
  check(!ScreenGate.safePackage("org.example.bank",new HashSet<>(Arrays.asList("org.example.bank")),"com.amin.voiceassistant.owner"));
  check(!ScreenGate.safePackage("org.example.other",Collections.singleton("org.example.reader"),"com.amin.voiceassistant.owner"));
  check("09123456789".equals(ScreenGate.onePhone(Arrays.asList("تماس ۰۹۱۲ ۳۴۵ ۶۷۸۹"))));
  check("09123456789".equals(ScreenGate.onePhone(Arrays.asList("+98 912 345 6789","09123456789"))));
  check(ScreenGate.onePhone(Arrays.asList("09123456789","09131112233"))==null);
  check(ScreenGate.onePhone(Arrays.asList("کد تایید 09123456789"))==null);
  check(ScreenGate.onePhone(Arrays.asList("رقم 123456"))==null);
  check(ScreenGate.onePhone(Arrays.asList("109123456789"))==null);
  check(RoutinePlan.parse("صدا را کم کن سپس باتری را بخوان").size()==2);
  check(RoutinePlan.parse("چراغ قوه را خاموش کن سپس صدا را کم کن سپس باتری را بخوان").size()==3);
  check(RoutinePlan.parse("باتری را بخوان سپس ارسال پیامک به 09123456789 متن سلام").isEmpty());
  check(RoutinePlan.parse("باتری را بخوان سپس تنظیمات گوشی را باز کن").isEmpty());
  check(RoutinePlan.parse("باتری را بخوان سپس").isEmpty());
  check(RoutinePlan.parse("باتری را بخوان سپس باتری را بخوان سپس باتری را بخوان سپس باتری را بخوان سپس باتری را بخوان").isEmpty());
  SmsGate g=new SmsGate();Command c=Command.parse("ارسال پیامک به 09123456789 متن سلام");
  check(g.stage(c,1000));check(g.take(1100,false,true)==null);check(g.take(1100,true,true)==null);
  check(g.stage(c,2000));check(g.take(47000,true,true)==null);check(g.stage(c,48000));
  SmsGate.Request p=g.take(49000,true,true);check(p!=null&&p.number.equals("09123456789")&&p.body.equals("سلام"));check(g.take(49001,true,true)==null);check(!g.stage(c,50000));
  check(g.stage(c,80000));g.clear();check(g.take(81000,true,true)==null);check(g.stage(c,82000));check(g.take(83000,true,false)==null);
  System.out.println("PASS "+n+" advanced action safety/dispatch-gate checks (no real phone actions)");
 }
}
