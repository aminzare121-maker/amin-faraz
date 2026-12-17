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
 static boolean conversation(String path){return path!=null&&path.length()<=512&&path.matches("/(?:g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?");}
 record Remote(String root,String path,java.math.BigInteger round,String projectPin){
  Remote{
   if(root==null||!root.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")||!conversation(path)||round==null||round.signum()<0||projectPin==null||!projectPin.matches("[a-f0-9-]{36}\\|[a-f0-9]{64}"))throw new IllegalArgumentException("remote recovery");
  }
  String encode(){return root+"|"+path+"|"+round+"|"+projectPin;}
  static Remote decode(String value){
   if(value==null||value.length()>3000)throw new IllegalArgumentException();
   String[] fields=value.split("\\|",-1);
   if(fields.length!=5||!fields[2].matches("0|[1-9][0-9]*"))throw new IllegalArgumentException();
   return new Remote(fields[0],fields[1],new java.math.BigInteger(fields[2]),fields[3]+"|"+fields[4]);
  }
  boolean matches(GoalProject.Spec spec,String exactPath){return path.equals(exactPath)&&GoalRecovery.matches(spec,projectPin);}
  Remote forProject(GoalProject.Spec spec)throws Exception{return new Remote(root,path,round,pin(spec));}
  Remote next(){return new Remote(root,path,round.add(java.math.BigInteger.ONE),projectPin);}
 }
 static String pin(GoalProject.Spec spec)throws Exception{return spec.id()+"|"+GoalProject.digest(GoalProject.encode(spec).getBytes(StandardCharsets.UTF_8));}
 static boolean matches(GoalProject.Spec spec,String pin){
  try{return spec!=null&&pin!=null&&pin.equals(pin(spec));}catch(Exception e){return false;}
 }
}
