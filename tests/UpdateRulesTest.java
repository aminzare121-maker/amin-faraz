package com.amin.v15.tunnelreview;
public final class UpdateRulesTest{
 public static void main(String[] args){
  String pkg="com.amin.v15.jarvisreview.unified",cert="a".repeat(64),wrong="b".repeat(64);
  UpdateRules.validate(pkg,19,cert,pkg,20,cert);
  for(Object[] bad:new Object[][]{{"other",20L,cert},{pkg,19L,cert},{pkg,18L,cert},{pkg,20L,wrong},{pkg,20L,null}}){
   try{UpdateRules.validate(pkg,19,cert,(String)bad[0],(Long)bad[1],(String)bad[2]);throw new AssertionError("invalid update accepted");}catch(IllegalArgumentException expected){}
  }
  System.out.println("UPDATE_IDENTITY_RULES=PASS");
 }
}
