package com.amin.voiceassistant;
import java.util.*;
import java.util.regex.*;
final class ScreenGate {
 static boolean safePackage(String pkg,Set<String> approved,String self) {
  if(pkg==null||pkg.equals(self)||!approved.contains(pkg)||Command.financial(pkg))return false;
  String p=pkg.toLowerCase(Locale.ROOT);
  return !(p.equals("android")||p.startsWith("com.android.")||p.equals("com.google.android.permissioncontroller")||p.contains("permissioncontroller")||p.contains("packageinstaller")||p.contains("systemui")||p.contains("settings")||p.contains("authenticator")||p.contains("password")||p.contains("biometric")||p.contains("security")||p.contains("knox")||p.contains("telephony")||p.contains("incallui"));
 }
 static boolean safeLabel(String s){return Arrays.asList("منو","صفحه بعد","صفحه قبل","بعدی","قبلی","خانه","فهرست","دسته بندی ها","menu","next page","previous page","home","categories").contains(Command.normalize(s));}
 static boolean sensitive(String s){String t=Command.normalize(s);return Command.financial(t)||Pattern.compile("(رمز|گذرواژه|کد تایید|کد تأیید|تایید هویت|تأیید هویت|شماره کارت|اجازه دسترسی|احراز هویت|password|passcode|otp|verification code|permission|sign in|login|bank|payment)").matcher(t).find();}
 static boolean screenCommand(Command.Kind k){return Arrays.asList(Command.Kind.SCREEN_UP,Command.Kind.SCREEN_DOWN,Command.Kind.SCREEN_BACK,Command.Kind.SCREEN_HOME,Command.Kind.SCREEN_CLICK,Command.Kind.SCREEN_NUMBER).contains(k);}
 static String onePhone(Collection<String> visibles){
  Set<String> result=new HashSet<>();
  Pattern p=Pattern.compile("(?<![0-9])(?:[+]98|0)9[0-9]{9}(?![0-9])");
  for(String raw:visibles){String v=Command.normalize(raw);if(v.isEmpty()||sensitive(v))continue;
   String s=v.replaceAll("(?<=[0-9])[- ](?=[0-9])","");Matcher m=p.matcher(s);
   while(m.find()){String n=m.group();if(n.startsWith("+98"))n="0"+n.substring(3);result.add(n);if(result.size()>1)return null;}
  }
  return result.size()==1?result.iterator().next():null;
 }
}
