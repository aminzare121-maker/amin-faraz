package com.amin.voiceassistant.owner;
final class AppNames {
 static boolean matches(String label,String pkg,String requested){
  String q=Command.normalize(requested);if(q.isEmpty()||Command.financial(q)||Command.financial(label+" "+pkg))return false;
  if(Command.normalize(label).equals(q)||pkg.equals(q))return true;
  if(q.matches("چت ?جی ?پی ?تی|چت ?جی ?بی ?تی|چت ?جی ?پیتی|chat ?gpt"))return pkg.equals("com.openai.chatgpt");
  if(q.equals("تلگرام"))return pkg.equals("org.telegram.messenger")||pkg.equals("org.telegram.messenger.web");
  if(q.equals("واتساپ")||q.equals("واتس اپ"))return pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b");
  if(q.equals("اینستاگرام"))return pkg.equals("com.instagram.android");
  if(q.equals("کروم")||q.equals("گوگل کروم"))return pkg.equals("com.android.chrome");
  if(q.equals("روبیکا"))return pkg.equals("ir.resaneh1.iptv");
  if(q.equals("بله"))return pkg.equals("ir.nasim");
  return false;
 }
}
