package com.amin.v15.tunnelreview;
import java.text.Normalizer;
final class MerchantRules {
 static final int PRICE_USD=4, TERM_DAYS=30;
 static final long TERM_MS=TERM_DAYS*86400000L, QUOTE_MS=86400000L, MAX_RATE_AGE_MS=120000L;
 static final String RATE_SOURCE="abantether_ask";
 // price_buy is what the exchange charges a buyer (the exchange's sell/ask).
 record RateQuote(long askMinor,long bidMinor,long observedAt){
  RateQuote{
   if(askMinor<100||askMinor>100000000000L||bidMinor<100||bidMinor>askMinor||observedAt<=0)throw new IllegalArgumentException("rate");
  }
  boolean fresh(long now){return now>=observedAt&&now-observedAt<=MAX_RATE_AGE_MS;}
  long amount(){return (Math.multiplyExact(askMinor,PRICE_USD)+99L)/100L;}
  String toman(){return java.math.BigDecimal.valueOf(askMinor,2).stripTrailingZeros().toPlainString();}
 }
 static long rateMinor(String rate){
  String s=digits(rate).trim();
  if(!s.matches("[0-9]{1,10}(\\.[0-9]{1,12})?"))throw new IllegalArgumentException("rate");
  try{
   long value=new java.math.BigDecimal(s).movePointRight(2).longValueExact();
   if(value<100||value>100000000000L)throw new IllegalArgumentException("rate");
   return value;
  }catch(ArithmeticException e){throw new IllegalArgumentException("invalid rate precision",e);}
 }
 static RateQuote observed(String ask,String bid,long observedAt){return new RateQuote(rateMinor(ask),rateMinor(bid),observedAt);}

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
  return (Math.multiplyExact(rateMinor(rate),PRICE_USD)+99L)/100L;
 }
 static boolean compatible(int sdk,String abi,boolean chatgpt){
  return sdk>=31&&"arm64-v8a".equals(abi)&&chatgpt;
 }
 static String source(String s){
  if(!"bale".equals(s)&&!"rubika".equals(s)&&!"phone".equals(s)&&!"direct".equals(s))throw new IllegalArgumentException("source");
  return s;
 }
}
