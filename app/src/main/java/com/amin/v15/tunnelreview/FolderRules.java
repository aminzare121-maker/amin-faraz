package com.amin.v15.tunnelreview;

/** Only the local Android external-storage document provider; no remote/cloud provider. */
final class FolderRules {
 static final int LIMIT=200;
 static boolean localProvider(String scheme,String authority,boolean tree){
  return tree&&"content".equals(scheme)&&"com.android.externalstorage.documents".equals(authority);
 }
 static String safeLabel(String name){
  if(name==null)return "نام نامشخص";
  String s=name.replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
  if(s.isEmpty())return "نام نامشخص";
  return s.length()>200?s.substring(0,200):s;
 }
}
