package com.amin.v15.tunnelreview;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Only an exact private project can be automatically resumed. No remote grant. */
final class GoalRecovery {
 record Objective(String text,boolean testJs){
  Objective{if(text==null||text.isBlank()||text.getBytes(StandardCharsets.UTF_8).length>2048)throw new IllegalArgumentException("objective");}
  String encode(){return (testJs?"JS:":"FILES:")+Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));}
  static Objective decode(String raw){
   if(raw==null||raw.length()>2800)throw new IllegalArgumentException();
   int sep=raw.indexOf(':');if(sep<0)throw new IllegalArgumentException();
   String mode=raw.substring(0,sep);if(!mode.equals("JS")&&!mode.equals("FILES"))throw new IllegalArgumentException();
   return new Objective(new String(Base64.getDecoder().decode(raw.substring(sep+1)),StandardCharsets.UTF_8),mode.equals("JS"));
  }
 }
 static String pin(GoalProject.Spec spec)throws Exception{return spec.id()+"|"+GoalProject.digest(GoalProject.encode(spec).getBytes(StandardCharsets.UTF_8));}
 static boolean matches(GoalProject.Spec spec,String pin){
  try{return spec!=null&&pin!=null&&pin.equals(pin(spec));}catch(Exception e){return false;}
 }
}
