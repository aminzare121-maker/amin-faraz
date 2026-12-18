package com.amin.v15.tunnelreview;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
final class WorkspaceRules {
 static final int MAX_BYTES=65536;
 /** Every preview gets a new one-use ticket. Refresh or selection revokes old dialogs. */
 static final class Confirmation {
  private long generation,pending;
  long issue(){return pending=++generation;}
  void invalidate(){generation++;pending=0;}
  boolean consume(long ticket){if(ticket==0||ticket!=pending)return false;pending=0;return true;}
 }
 static boolean validName(String s){
  return s!=null&&s.equals(s.trim())&&s.length()>=1&&s.length()<=100&&!s.equals(".")&&!s.equals("..")&&!s.startsWith(".")&&s.codePoints().noneMatch(c->Character.getType(c)==Character.CONTROL||Character.getType(c)==Character.FORMAT||c=='/'||c=='\\'||c==':');
 }
 static boolean textName(String s){
  if(!validName(s))return false;
  String lower=s.toLowerCase(Locale.ROOT);int dot=lower.lastIndexOf('.');
  return dot>0&&java.util.Set.of(".txt",".md",".csv",".java",".js",".ts",".py",".json",".xml",".yaml",".yml",".html",".css",".gradle",".mq5",".mqh").contains(lower.substring(dot));
 }
 static String decode(byte[] bytes)throws java.nio.charset.CharacterCodingException{
  if(bytes==null||bytes.length>MAX_BYTES)throw new IllegalArgumentException("text size");
  String value=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
  if(!validText(value))throw new IllegalArgumentException("invalid text");
  return value;
 }
 static byte[] confirmedCopy(byte[] preview,byte[] current){
  if(preview==null||current==null||!java.util.Arrays.equals(preview,current))throw new IllegalArgumentException("source changed after preview");
  return preview.clone();
 }
 static boolean validText(String s){return s!=null&&s.indexOf(0)<0&&s.getBytes(StandardCharsets.UTF_8).length<=MAX_BYTES;}
 static boolean allowedTree(String id){
  if(id==null||!id.startsWith("primary:"))return false;
  String tail=id.substring(8);String[] parts=tail.split("/",-1);
  if(!parts[0].equals("Documents")&&!parts[0].equals("Download"))return false;
  for(String p:parts)if(!validName(p))return false;
  return true;
 }
 static boolean directChild(String tree,String child){
  if(!allowedTree(tree)||child==null||!child.startsWith(tree+"/"))return false;
  return validName(child.substring(tree.length()+1));
 }
}
