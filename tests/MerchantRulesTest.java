package com.amin.v15.tunnelreview;
public final class MerchantRulesTest{
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  check(MerchantRules.mobile("۰۹۱۲۳۴۵۶۷۸۹").equals("+989123456789"));
  check(MerchantRules.mobile("00989123456789").equals("+989123456789"));
  check(MerchantRules.mobile("+98 912-345-6789").equals("+989123456789"));
  check(MerchantRules.amount("۱۰۰۰۰۰")==700000);
  check(MerchantRules.TERM_MS==31536000000L);
  check(MerchantRules.compatible(33,"arm64-v8a",true));
  check(!MerchantRules.compatible(30,"arm64-v8a",true));
  check(!MerchantRules.compatible(33,"arm64-v8a",false));
  check(!MerchantRules.compatible(33,"x86",true));
  check(MerchantRules.source("bale").equals("bale")&&MerchantRules.source("rubika").equals("rubika"));
  for(String rate:new String[]{"0","-1","1.5","1000000001",""})try{MerchantRules.amount(rate);throw new AssertionError("bad rate");}catch(IllegalArgumentException expected){n++;}
  try{MerchantRules.mobile("123");throw new AssertionError("bad phone");}catch(IllegalArgumentException expected){n++;}
  System.out.println("MERCHANT_RULES_TESTS="+n+"; no live payment or device database test");
 }
}
