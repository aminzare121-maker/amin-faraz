package com.amin.v15.tunnelreview;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.util.Base64;

/** Only an exact private project can be automatically resumed. No remote grant. */
final class GoalRecovery {
 record Objective(String text,boolean testJs){
  Objective{if(text==null||text.isBlank()||text.getBytes(StandardCharsets.UTF_8).length>2048||!StandardCharsets.UTF_8.newEncoder().canEncode(text))throw new IllegalArgumentException("objective");}
  String encode(){return (testJs?"JS:":"FILES:")+Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));}
  static Objective decode(String raw){
   if(raw==null||raw.length()>2800)throw new IllegalArgumentException();
   int sep=raw.indexOf(':');if(sep<0)throw new IllegalArgumentException();
   String mode=raw.substring(0,sep);if(!mode.equals("JS")&&!mode.equals("FILES"))throw new IllegalArgumentException();
   byte[] bytes=Base64.getDecoder().decode(raw.substring(sep+1));
   try{
    String exact=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
    Objective objective=new Objective(exact,mode.equals("JS"));
    if(!objective.encode().equals(raw))throw new IllegalArgumentException("noncanonical objective");
    return objective;
   }catch(CharacterCodingException e){throw new IllegalArgumentException("corrupt objective encoding",e);}
  }
 }
 record Plan(String id,String path,String digest){
  Plan{
   if(id==null||!id.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")||!conversation(path)||digest==null||!digest.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("plan origin");
  }
  static Plan create(String id,String path,Objective objective)throws Exception{return new Plan(id,path,GoalProject.digest(objective.encode().getBytes(StandardCharsets.UTF_8)));}
  boolean matches(Objective objective,String exactPath){
   try{return path.equals(exactPath)&&equals(create(id,path,objective));}catch(Exception e){return false;}
  }
  String encode(){return id+"|"+path+"|"+digest;}
  static Plan decode(String raw){
   if(raw==null||raw.length()>1024)throw new IllegalArgumentException();
   String[] fields=raw.split("\\|",-1);
   if(fields.length!=3)throw new IllegalArgumentException();
   return new Plan(fields[0],fields[1],fields[2]);
  }
 }
 /** Retain the original objective and acceptance identity separately from a revision. */
 record Mission(String root,String objective,String acceptance){
  Mission{
   if(root==null||!root.matches("[a-f0-9-]{36}")||objective==null||objective.length()>2800||acceptance==null||!acceptance.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("mission");
   if(!objective.isEmpty())Objective.decode(objective);
  }
  static String acceptance(GoalProject.Spec spec)throws Exception{
   String text=GoalProject.fileText(spec,"goal-tests.json");
   return GoalProject.digest(((spec.testJs()?"JS:":"FILES:")+(text==null?"ABSENT":"PRESENT:"+text)).getBytes(StandardCharsets.UTF_8));
  }
  static Mission create(GoalProject.Spec spec,Objective objective)throws Exception{return new Mission(spec.id(),objective==null?"":objective.encode(),acceptance(spec));}
  boolean accepts(GoalProject.Spec spec){try{return acceptance.equals(acceptance(spec));}catch(Exception e){return false;}}
  String encode(){return root+"|"+objective+"|"+acceptance;}
  static Mission decode(String raw){
   if(raw==null||raw.length()>3000)throw new IllegalArgumentException();
   String[] fields=raw.split("\\|",-1);
   if(fields.length!=3)throw new IllegalArgumentException();
   return new Mission(fields[0],fields[1],fields[2]);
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
