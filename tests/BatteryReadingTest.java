package com.amin.v15.tunnelreview;
public final class BatteryReadingTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  for(int n=0;n<=100;n++){check(BatteryReading.valid(BatteryReading.text(n)));check("completed".equals(BatteryReading.completion("battery","completed",BatteryReading.text(n))));}
  for(int n:new int[]{-1,Integer.MIN_VALUE,101,Integer.MAX_VALUE}){check(!BatteryReading.valid(BatteryReading.text(n)));check("failed".equals(BatteryReading.completion("battery","completed",BatteryReading.text(n))));}
  for(String s:new String[]{null,"","شارژ باتری: 01٪","شارژ باتری: 101٪","شارژ باتری: -1٪","synthetic"})check("failed".equals(BatteryReading.completion("battery","completed",s)));
  check("declined".equals(BatteryReading.completion("battery","declined","")));
  check("failed".equals(BatteryReading.completion("battery","failed",BatteryReading.text(42))));
  check("completed".equals(BatteryReading.completion("storage","completed","another valid result")));
  System.out.println("BATTERY_RESULT_POLICY=PASS; all 101 valid percentages, invalid values and states");
 }
}
