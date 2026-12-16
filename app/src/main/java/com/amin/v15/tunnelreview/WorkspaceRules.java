package com.amin.v15.tunnelreview;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
final class WorkspaceRules {
 static final int MAX_BYTES=65536;
 static boolean validName(String s){
  return s!=null&&s.equals(s.trim())&&s.length()>=1&&s.length()<=100&&!s.equals(".")&&!s.equals("..")&&!s.startsWith(".")&&!s.matches(".*[\\p{Cc}\\p{Cf}/\\\\:].*");
 }
 static boolean textName(String s){return validName(s)&&(s.toLowerCase(Locale.ROOT).endsWith(".txt")||s.toLowerCase(Locale.ROOT).endsWith(".md")||s.toLowerCase(Locale.ROOT).endsWith(".csv"));}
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
