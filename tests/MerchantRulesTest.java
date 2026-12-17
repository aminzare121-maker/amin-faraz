package com.amin.v15.tunnelreview;
public final class MerchantRulesTest{
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  check(MerchantRules.mobile("۰۹۱۲۳۴۵۶۷۸۹").equals("+989123456789"));
  check(MerchantRules.mobile("00989123456789").equals("+989123456789"));
  check(MerchantRules.mobile("+98 912-345-6789").equals("+989123456789"));
  check(MerchantRules.amount("۱۰۰۰۰۰")==400000);
  check(MerchantRules.amount("100000.25")==400001);
  check(MerchantRules.amount("100000.01")==400001);
  check(MerchantRules.TERM_MS==2592000000L);
  var quote=MerchantRules.observed("270536","268610",1000000L);
  check(quote.amount()==1082144&&quote.toman().equals("270536"));
  check(MerchantRules.projectUsd(1)==5&&MerchantRules.projectUsd(4)==20);
  check(quote.projectAmount(1)==1352680&&MerchantRules.observed("100000.01","99000",1000000L).projectAmount(1)==500001);
  String fixtureAddress="0x"+"1".repeat(40);check(MerchantRules.destination("usdt_bsc",fixtureAddress).equals(fixtureAddress));
  for(String invalid:new String[]{"","0x"+"0".repeat(40),"0x123","TRON"})try{MerchantRules.destination("usdt_bsc",invalid);throw new AssertionError("invalid address");}catch(IllegalArgumentException expected){n++;}
  try{MerchantRules.projectUsd(0);throw new AssertionError("invalid days");}catch(IllegalArgumentException expected){n++;}
  check(quote.fresh(1120000L)&&!quote.fresh(1120001L)&&!quote.fresh(999999L));
  try{MerchantRules.observed("268610","270536",1000000L);throw new AssertionError("wrong side");}catch(IllegalArgumentException expected){n++;}
  check(MerchantRules.compatible(33,"arm64-v8a",true));
  check(!MerchantRules.compatible(30,"arm64-v8a",true));
  check(!MerchantRules.compatible(33,"arm64-v8a",false));
  check(!MerchantRules.compatible(33,"x86",true));
  check(MerchantRules.source("bale").equals("bale")&&MerchantRules.source("rubika").equals("rubika"));
  for(String rate:new String[]{"0","-1","1.001","1000000001",""})try{MerchantRules.amount(rate);throw new AssertionError("bad rate");}catch(IllegalArgumentException expected){n++;}
  try{MerchantRules.mobile("123");throw new AssertionError("bad phone");}catch(IllegalArgumentException expected){n++;}
  System.out.println("MERCHANT_RULES_TESTS="+n+"; no live payment or device database test");
 }
}
