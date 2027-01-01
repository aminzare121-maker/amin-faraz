package com.amin.voiceassistant.owner;
import java.util.*;
import java.util.regex.*;
final class ScreenGate {
 static boolean ownerScreenAllowed(boolean setup,boolean optIn,boolean secure,boolean unlocked){return setup&&optIn&&secure&&unlocked;}
 static boolean safePackage(String pkg,Set<String> approved,String self) {
  if(pkg==null||pkg.equals(self)||pkg.equals("com.amin.voiceassistant")||!approved.contains(pkg)||Command.financial(pkg))return false;
  String p=pkg.toLowerCase(Locale.ROOT);
  return !(p.equals("android")||p.startsWith("com.android.")||p.equals("com.google.android.permissioncontroller")||p.contains("permissioncontroller")||p.contains("packageinstaller")||p.contains("systemui")||p.contains("settings")||p.contains("authenticator")||p.contains("password")||p.contains("biometric")||p.contains("security")||p.contains("knox")||p.contains("telephony")||p.contains("incallui"));
 }
 static boolean safeLabel(String s){return Arrays.asList("منو","صفحه بعد","صفحه قبل","بعدی","قبلی","خانه","فهرست","دسته بندی ها","menu","next page","previous page","home","categories").contains(Command.normalize(s));}
 static boolean sensitive(String s){String t=Command.normalize(s);return Command.financial(t)||Pattern.compile("(رمز|گذرواژه|کد تایید|کد تأیید|تایید هویت|تأیید هویت|شماره کارت|اجازه دسترسی|احراز هویت|password|passcode|otp|verification code|permission|sign in|login|bank|payment)").matcher(t).find();}
 static boolean screenCommand(Command.Kind k){return Arrays.asList(Command.Kind.SCREEN_UP,Command.Kind.SCREEN_DOWN,Command.Kind.SCREEN_BACK,Command.Kind.SCREEN_HOME,Command.Kind.SCREEN_CLICK,Command.Kind.SCREEN_NUMBER,Command.Kind.SCREEN_DICTATE,Command.Kind.SCREEN_MIC).contains(k);}
 static boolean safeDictation(String text){return text!=null&&!text.isEmpty()&&text.length()<=200&&!Command.normalize(text).isEmpty()&&!sensitive(text);}
 static boolean micLabel(String s){return Arrays.asList("روشن کردن میکروفون","فعال کردن میکروفون","روشن کردن میکروفن","فعال کردن میکروفن","turn on microphone","unmute microphone","enable microphone","start voice input","voice input","voice search","شروع ورودی صوتی","ورودی صوتی","جستجوی صوتی").contains(Command.normalize(s));}
 static boolean knownChat(String p){return Arrays.asList("org.telegram.messenger","org.telegram.messenger.web","com.whatsapp","com.whatsapp.w4b","com.instagram.android","ir.resaneh1.iptv","ir.nasim","com.openai.chatgpt","com.google.android.apps.messaging","com.samsung.android.messaging").contains(p);}
 static boolean safeEditor(String pkg,int inputType,String hint){if(pkg==null||(inputType&15)!=1)return false;int variation=inputType&0xff0;boolean multiline=(inputType&0x20000)!=0;String h=Command.normalize(hint);if(sensitive(h))return false;if(variation==0x80||variation==0x90||variation==0xe0||variation==0x20||variation==0xd0||variation==0xb0)return false;boolean chatHint=h.matches(".*(پیام|چت|message|chat|write a message|type a message).*");return (variation==0||variation==0x40||variation==0x50||variation==0xa0)&&(chatHint||(knownChat(pkg)&&(multiline||variation==0x40||variation==0x50)));}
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

