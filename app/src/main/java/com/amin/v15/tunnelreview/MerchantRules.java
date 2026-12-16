package com.amin.v15.tunnelreview;
import java.text.Normalizer;
final class MerchantRules {
 static final int PRICE_USD=7;
 static final long TERM_MS=365L*86400000L, QUOTE_MS=86400000L;
 static String digits(String s){
  if(s==null)return "";
  StringBuilder b=new StringBuilder();
  for(char c:Normalizer.normalize(s,Normalizer.Form.NFKC).toCharArray()){
   int d=Character.digit(c,10);b.append(d>=0?(char)('0'+d):c);
  }
  return b.toString();
 }
 static String mobile(String s){
  String p=digits(s).replaceAll("[\\s()\\-]","");
  if(p.matches("09[0-9]{9}"))p="+98"+p.substring(1);
  else if(p.matches("00989[0-9]{9}"))p="+"+p.substring(2);
  else if(p.matches("989[0-9]{9}"))p="+"+p;
  if(!p.matches("\\+989[0-9]{9}"))throw new IllegalArgumentException("mobile");
  return p;
 }
 static long amount(String rate){
  String s=digits(rate).trim();
  if(!s.matches("[0-9]{1,10}"))throw new IllegalArgumentException("rate");
  long r=Long.parseLong(s);
  if(r<1||r>1000000000L)throw new IllegalArgumentException("rate");
  return PRICE_USD*r;
 }
 static boolean compatible(int sdk,String abi,boolean chatgpt){
  return sdk>=31&&"arm64-v8a".equals(abi)&&chatgpt;
 }
 static String source(String s){
  if(!"bale".equals(s)&&!"rubika".equals(s)&&!"phone".equals(s)&&!"direct".equals(s))throw new IllegalArgumentException("source");
  return s;
 }
}
